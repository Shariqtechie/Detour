package fe.linksheet.module.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import app.linksheet.api.preference.AppPreferenceRepository
import fe.linksheet.BuildConfig
import fe.linksheet.R
import fe.linksheet.module.preference.app.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

const val DETOUR_PACKAGE_NAME = "io.github.shariqtechie.detour"

const val UPDATE_INSTALL_ACTION = "fe.linksheet.module.update.INSTALL_STATUS"
const val UPDATE_CANCEL_ACTION = "fe.linksheet.module.update.CANCEL_DOWNLOAD"
const val OPEN_UPDATE_SHEET_EXTRA = "open_update_sheet"

const val UPDATE_NOTIFICATION_CHANNEL = "app_updates"

fun isUpdaterActive(): Boolean {
    return BuildConfig.SELF_UPDATE && BuildConfig.APPLICATION_ID == DETOUR_PACKAGE_NAME
}

class UpdateManager(
    private val context: Context,
    private val preferenceRepository: AppPreferenceRepository,
) {
    private val client = UpdateClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val packageManager: PackageManager = context.packageManager
    private val updatesDir = File(context.cacheDir, "updates")

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _pendingOpenSheet = MutableStateFlow(false)
    val pendingOpenSheet: StateFlow<Boolean> = _pendingOpenSheet.asStateFlow()

    private val _lastChecked = MutableStateFlow(preferenceRepository.get(AppPreferences.updateLastCheck))
    val lastChecked: StateFlow<Long> = _lastChecked.asStateFlow()

    val isActive: Boolean = isUpdaterActive()

    private val installedInfo: PackageInfo? by lazy {
        runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            packageManager.getPackageInfo(context.packageName, flags)
        }.getOrNull()
    }

    val installedVersionCode: Long by lazy {
        installedInfo?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 0L
    }

    val installedVersionName: String by lazy {
        installedInfo?.versionName ?: BuildConfig.VERSION_NAME
    }

    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var pendingInstallFile: File? = null
    private var verifiedDownload: VerifiedDownload? = null
    private var installSessionId: Int = -1

    @Volatile
    var sheetVisible: Boolean = false
        private set

    init {
        if (isActive) {
            scope.launch {
                runCatching {
                    UpdateWorkScheduler.sync(context, preferenceRepository)
                    maybeAutoCheck()
                }.onFailure { error ->
                    Log.w("UpdateManager", "startup update work failed: ${error.javaClass.name}: ${error.message}")
                }
            }
        }
    }

    fun setSheetVisible(visible: Boolean) {
        sheetVisible = visible
    }

    fun requestOpenSheet() {
        _pendingOpenSheet.value = true
    }

    fun consumeOpenSheet() {
        _pendingOpenSheet.value = false
    }

    fun syncWork() {
        if (!isActive) return
        scope.launch { UpdateWorkScheduler.sync(context, preferenceRepository) }
    }

    fun check(manual: Boolean) {
        if (!isActive) return
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return

        checkJob = scope.launch {
            runCheck(manual)
        }
    }

    suspend fun performBackgroundCheck() {
        if (!isActive) return
        if (!preferenceRepository.get(AppPreferences.updateAutoCheck)) return
        if (checkJob?.isActive == true) return
        if (_state.value is UpdateState.Checking) return
        if (downloadJob?.isActive == true) return
        runCheck(manual = false)
    }

    private suspend fun runCheck(manual: Boolean) {
        if (downloadJob?.isActive == true) return

        _state.value = UpdateState.Checking
        try {
            val candidate = findCandidate(manual)
            val now = System.currentTimeMillis()
            preferenceRepository.put(AppPreferences.updateLastCheck, now)
            _lastChecked.value = now

            if (candidate == null) {
                UpdateNotifications.cancelAll(context)
                _state.value = UpdateState.UpToDate
            } else {
                val cached = candidate.assetFor(Build.SUPPORTED_ABIS.toList())
                    ?.let { cachedApk(it, candidate) }
                if (cached != null) {
                    pendingInstallFile = cached
                    markVerified(cached, candidate)
                    _state.value = UpdateState.ReadyToInstall(candidate, cached)
                    if (!manual) {
                        UpdateNotifications.notifyReady(context, candidate)
                    }
                } else {
                    _state.value = UpdateState.Available(candidate)
                    if (!manual) {
                        maybeNotify(candidate)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UpdateRateLimitException) {
            _state.value = if (manual) {
                UpdateState.Failed(rateLimitMessage(e.retryAtMillis))
            } else {
                UpdateState.Idle
            }
        } catch (e: UpdateNetworkException) {
            _state.value = if (manual) {
                UpdateState.Failed(context.getString(R.string.update_error_network))
            } else {
                UpdateState.Idle
            }
        } catch (e: UpdateResponseException) {
            _state.value = if (manual) {
                UpdateState.Failed(context.getString(R.string.update_error_invalid_release))
            } else {
                UpdateState.Idle
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            _state.value = if (manual) {
                UpdateState.Failed(context.getString(R.string.update_error_network))
            } else {
                UpdateState.Idle
            }
        }
    }

    private suspend fun maybeAutoCheck() {
        if (!preferenceRepository.get(AppPreferences.updateAutoCheck)) return
        val last = preferenceRepository.get(AppPreferences.updateLastCheck)
        val sixHours = TimeUnit.HOURS.toMillis(6)
        if (last > 0 && System.currentTimeMillis() - last < sixHours) return
        if (sheetVisible) return
        if (downloadJob?.isActive == true) return
        check(manual = false)
    }

    private suspend fun findCandidate(manual: Boolean): UpdateCandidate? {
        val betaEnabled = effectiveBeta(
            autoCheckOn = preferenceRepository.get(AppPreferences.updateAutoCheck),
            betaPref = preferenceRepository.get(AppPreferences.updateBetaChannel),
        )
        val candidates = ArrayList<UpdateCandidate>()
        var lastError: Exception? = null

        try {
            val etag = preferenceRepository.get(AppPreferences.updateStableEtag)
            val response = client.fetchStable(installedVersionName, etag)
            if (response.notModified) {
                val stored = UpdateCandidateJson.decode(preferenceRepository.get(AppPreferences.updateStableCandidate))
                if (stored != null) {
                    candidates.add(stored)
                } else {
                    preferenceRepository.put(AppPreferences.updateStableCandidate, null)
                    preferenceRepository.put(AppPreferences.updateStableEtag, null)
                }
            } else {
                val release = response.releases.firstOrNull()
                val candidate = release?.toCandidate()
                if (candidate != null) {
                    candidates.add(candidate)
                    preferenceRepository.put(AppPreferences.updateStableCandidate, UpdateCandidateJson.encode(candidate))
                } else {
                    preferenceRepository.put(AppPreferences.updateStableCandidate, null)
                }
                preferenceRepository.put(AppPreferences.updateStableEtag, response.etag)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
        }

        if (betaEnabled) {
            try {
                val etag = preferenceRepository.get(AppPreferences.updateBetaEtag)
                val response = client.fetchBeta(installedVersionName, etag)
                if (response.notModified) {
                    val stored = UpdateCandidateJson.decode(preferenceRepository.get(AppPreferences.updateBetaCandidate))
                    if (stored != null) {
                        candidates.add(stored)
                    } else {
                        preferenceRepository.put(AppPreferences.updateBetaCandidate, null)
                        preferenceRepository.put(AppPreferences.updateBetaEtag, null)
                    }
                } else {
                    val candidate = response.releases
                        .mapNotNull { it.toCandidate() }
                        .maxByOrNull { it.expectedVersionCode }
                    if (candidate != null) {
                        candidates.add(candidate)
                        preferenceRepository.put(AppPreferences.updateBetaCandidate, UpdateCandidateJson.encode(candidate))
                    } else {
                        preferenceRepository.put(AppPreferences.updateBetaCandidate, null)
                    }
                    preferenceRepository.put(AppPreferences.updateBetaEtag, response.etag)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (lastError == null) lastError = e
            }
        }

        if (candidates.isEmpty() && lastError != null) throw lastError

        val best = pickBestCandidate(candidates, installedVersionCode) ?: return null
        val ignored = preferenceRepository.get(AppPreferences.updateIgnoredVersionCode)
        if (best.expectedVersionCode == ignored) return null

        return best
    }

    private fun maybeNotify(candidate: UpdateCandidate) {
        val lastNotified = preferenceRepository.get(AppPreferences.updateLastNotifiedVersionCode)
        val ignored = preferenceRepository.get(AppPreferences.updateIgnoredVersionCode)
        if (!shouldPostUpdateAvailable(
                expectedVersionCode = candidate.expectedVersionCode,
                installedVersionCode = installedVersionCode,
                ignoredVersionCode = ignored,
                lastNotifiedVersionCode = lastNotified,
                stage = notificationStage(),
                notificationsAllowed = UpdateNotifications.canNotify(context),
                sheetVisible = sheetVisible,
            )
        ) {
            return
        }

        if (UpdateNotifications.notifyAvailable(context, candidate)) {
            preferenceRepository.put(AppPreferences.updateLastNotifiedVersionCode, candidate.expectedVersionCode)
        }
    }

    private fun notificationStage(): UpdateNotificationStage {
        return when (_state.value) {
            is UpdateState.Downloading,
            is UpdateState.Verifying -> UpdateNotificationStage.Downloading

            is UpdateState.ReadyToInstall -> UpdateNotificationStage.Ready
            is UpdateState.Installing -> UpdateNotificationStage.Installing
            is UpdateState.Available -> UpdateNotificationStage.Available
            else -> UpdateNotificationStage.None
        }
    }

    private fun notifyDownloadFailed(candidate: UpdateCandidate) {
        UpdateNotifications.notifyError(context, candidate)
        // A later automatic check may offer the same version again.
        preferenceRepository.put(AppPreferences.updateLastNotifiedVersionCode, 0L)
    }

    private fun rateLimitMessage(retryAtMillis: Long?): String {
        val reset = retryAtMillis?.let {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))
        }
        return if (reset != null) {
            context.getString(R.string.update_error_rate_limit, reset)
        } else {
            context.getString(R.string.update_error_rate_limit_unknown)
        }
    }

    fun ignoreVersion() {
        val candidate = currentCandidate() ?: return
        preferenceRepository.put(AppPreferences.updateIgnoredVersionCode, candidate.expectedVersionCode)
        _state.value = UpdateState.UpToDate
        UpdateNotifications.cancelAll(context)
    }

    fun retryFailed() {
        val failed = _state.value as? UpdateState.Failed ?: return
        val candidate = failed.candidate
        when {
            candidate == null -> check(manual = true)
            pendingInstallFile?.exists() == true -> install()
            else -> download()
        }
    }

    fun cancelDownload() {
        val current = _state.value
        if (current !is UpdateState.Downloading) return
        downloadJob?.cancel()
        _state.value = UpdateState.Available(current.candidate)
        UpdateNotifications.cancelProgress(context)
        if (UpdateNotifications.notifyAvailable(context, current.candidate)) {
            preferenceRepository.put(
                AppPreferences.updateLastNotifiedVersionCode,
                current.candidate.expectedVersionCode,
            )
        }
    }

    fun download() {
        val candidate = currentCandidate() ?: return
        if (downloadJob?.isActive == true) return

        val asset = candidate.assetFor(Build.SUPPORTED_ABIS.toList())
        if (asset == null) {
            _state.value = UpdateState.Failed(context.getString(R.string.update_error_no_apk), candidate)
            return
        }

        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            _state.value = UpdateState.Failed(context.getString(R.string.update_error_storage), candidate)
            return
        }

        val target = File(updatesDir, asset.name)
        val part = File(updatesDir, asset.name + ".part")
        val cachedExists = target.exists()
        cleanUpdatesDir(keep = setOf(target.name, part.name))

        _state.value = if (cachedExists) {
            UpdateState.Verifying(candidate)
        } else {
            UpdateState.Downloading(candidate, 0f, 0L, asset.size.coerceAtLeast(0L))
        }
        UpdateNotifications.notifyProgress(context, candidate, 0f)

        downloadJob = scope.launch {
            try {
                val cached = if (cachedExists) cachedApk(asset, candidate) else null
                if (cached != null) {
                    markVerified(cached, candidate)
                    pendingInstallFile = cached
                    _state.value = UpdateState.ReadyToInstall(candidate, cached)
                    UpdateNotifications.cancelProgress(context)
                    UpdateNotifications.notifyReady(context, candidate)
                    return@launch
                }

                if (cachedExists && !target.delete()) {
                    Log.w("UpdateManager", "could not delete stale cached apk")
                }
                clearVerified()
                _state.value = UpdateState.Downloading(candidate, 0f, 0L, asset.size.coerceAtLeast(0L))

                val file = downloadFile(asset, candidate)
                currentCoroutineContext().ensureActive()
                _state.value = UpdateState.Verifying(candidate)
                val error = validateArchive(file, candidate)
                if (error != null) {
                    file.delete()
                    clearVerified()
                    UpdateNotifications.cancelProgress(context)
                    _state.value = UpdateState.Failed(error, candidate)
                    notifyDownloadFailed(candidate)
                    return@launch
                }

                markVerified(file, candidate)
                pendingInstallFile = file
                _state.value = UpdateState.ReadyToInstall(candidate, file)
                UpdateNotifications.cancelProgress(context)
                UpdateNotifications.notifyReady(context, candidate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                UpdateNotifications.cancelProgress(context)
                _state.value = UpdateState.Failed(e.message ?: context.getString(R.string.update_error_download), candidate)
                notifyDownloadFailed(candidate)
            } catch (e: Exception) {
                UpdateNotifications.cancelProgress(context)
                _state.value = UpdateState.Failed(context.getString(R.string.update_error_download), candidate)
                notifyDownloadFailed(candidate)
            }
        }
    }

    private suspend fun downloadFile(asset: UpdateAsset, candidate: UpdateCandidate): File {
        val url = try {
            URL(asset.downloadUrl)
        } catch (e: Exception) {
            throw UpdateException(context.getString(R.string.update_error_download))
        }

        if (!url.protocol.equals("https", ignoreCase = true) ||
            !url.host.equals("github.com", ignoreCase = true)
        ) {
            throw UpdateException(context.getString(R.string.update_error_download))
        }

        val file = File(updatesDir, asset.name)
        val part = File(updatesDir, asset.name + ".part")
        file.delete()

        var restart = true
        var attempts = 0
        while (restart && attempts < 2) {
            attempts++
            restart = false

            var offset = if (part.exists()) part.length() else 0L
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                connection.instanceFollowRedirects = true
                connection.setRequestProperty("Accept", "application/octet-stream")
                connection.setRequestProperty("User-Agent", "Detour/$installedVersionName")
                if (offset > 0) {
                    connection.setRequestProperty("Range", "bytes=$offset-")
                }

                val code = connection.responseCode
                when {
                    code == HttpURLConnection.HTTP_PARTIAL -> Unit
                    code == HttpURLConnection.HTTP_OK -> offset = 0L
                    code == 416 -> {
                        part.delete()
                        restart = true
                        continue
                    }
                    code in 200..299 -> Unit
                    else -> throw UpdateException(context.getString(R.string.update_error_download))
                }

                val total = when {
                    asset.size > 0 -> asset.size
                    connection.contentLengthLong > 0 -> offset + connection.contentLengthLong
                    else -> 0L
                }
                var downloaded = offset
                var lastUpdate = 0L

                connection.inputStream.use { input ->
                    if (offset == 0L) {
                        part.outputStream().use { output -> output.channel.truncate(0) }
                    }
                    java.io.FileOutputStream(part, offset > 0L).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastUpdate > 250) {
                                lastUpdate = now
                                val progress = if (total > 0) {
                                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                _state.value = UpdateState.Downloading(candidate, progress, downloaded, total)
                                UpdateNotifications.notifyProgress(context, candidate, progress)
                            }
                        }
                    }
                }

                if (asset.size > 0 && part.length() != asset.size) {
                    part.delete()
                    throw UpdateException(context.getString(R.string.update_error_size))
                }

                val digest = parseSha256Digest(asset.digest)
                if (digest != null) {
                    if (!sha256(part).equals(digest, ignoreCase = true)) {
                        part.delete()
                        throw UpdateException(context.getString(R.string.update_error_digest))
                    }
                } else {
                    Log.w("UpdateManager", "release asset has no sha256 digest; only the size was checked")
                }

                if (!part.renameTo(file)) {
                    part.copyTo(file, overwrite = true)
                    if (!part.delete()) Log.w("UpdateManager", "could not delete part file")
                }
                return file
            } catch (e: IOException) {
                throw UpdateException(context.getString(R.string.update_error_download))
            } finally {
                connection.disconnect()
            }
        }

        throw UpdateException(context.getString(R.string.update_error_download))
    }

    fun validateDownloaded(file: File): String? {
        val candidate = currentCandidate() ?: return context.getString(R.string.update_error_invalid_release)
        return validateArchive(file, candidate)
    }

    private fun validateArchive(file: File, candidate: UpdateCandidate): String? {
        if (!file.exists() || file.length() == 0L) {
            return context.getString(R.string.update_error_download)
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        val archive = packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return context.getString(R.string.update_error_package)

        if (archive.packageName != context.packageName) {
            return context.getString(R.string.update_error_package)
        }

        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archive.versionCode.toLong()
        }
        if (archiveCode <= installedVersionCode) {
            return context.getString(R.string.update_error_version)
        }

        val installed = installedInfo ?: return context.getString(R.string.update_error_package)
        val verdict = UpdateSignerCheck.evaluate(
            installedCertificates = signerCertificates(installed),
            updateCertificates = signerCertificates(archive),
        )
        if (verdict.unknown) {
            Log.d(
                "UpdateManager",
                "update signer check skipped: installed=${verdict.installedFingerprint} update=${verdict.updateFingerprint} sdk=${Build.VERSION.SDK_INT}",
            )
        }
        if (!verdict.allowed) {
            val message = context.getString(R.string.update_error_signature) + "\n" + context.getString(
                R.string.update_signature_diagnostic,
                verdict.installedFingerprint ?: "unknown",
                verdict.updateFingerprint ?: "unknown",
            )
            return message
        }

        if (candidate.expectedVersionCode <= installedVersionCode) {
            return context.getString(R.string.update_error_version)
        }

        return null
    }

    @Suppress("DEPRECATION")
    private fun signerCertificates(info: PackageInfo): List<ByteArray> {
        val certificates = ArrayList<ByteArray>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            signingInfo?.apkContentsSigners?.forEach { certificates.add(it.toByteArray()) }
            signingInfo?.signingCertificateHistory?.forEach { certificates.add(it.toByteArray()) }
        }
        info.signatures?.forEach { certificates.add(it.toByteArray()) }
        return certificates
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }

        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    fun canInstallPackages(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun install() {
        val ready = _state.value as? UpdateState.ReadyToInstall
            ?: pendingInstallFile?.let { file ->
                currentCandidate()?.let { UpdateState.ReadyToInstall(it, file) }
            }
            ?: return

        if (!canInstallPackages()) {
            _state.value = UpdateState.NeedsPermission(ready.candidate)
            return
        }

        val candidate = ready.candidate
        val file = ready.file
        pendingInstallFile = file
        _state.value = UpdateState.Installing(candidate, InstallPhase.Preparing)
        UpdateNotifications.notifyInstalling(context, candidate)

        scope.launch {
            try {
                if (!isVerified(file)) {
                    val error = validateArchive(file, candidate)
                    if (error != null) {
                        file.delete()
                        clearVerified()
                        _state.value = UpdateState.Failed(error, candidate)
                        return@launch
                    }
                    markVerified(file, candidate)
                }

                installWithSession(file, candidate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                unregisterInstallCallback()
                if (installWithFileProvider(file)) {
                    _state.value = UpdateState.Installing(candidate, InstallPhase.WaitingForConfirmation)
                } else {
                    _state.value = UpdateState.Failed(context.getString(R.string.update_error_installer), candidate)
                }
            }
        }
    }

    /** Called when the app comes back to the foreground after the permission settings screen. */
    fun retryInstallAfterPermission() {
        if (_state.value !is UpdateState.NeedsPermission) return
        if (canInstallPackages()) install()
    }

    private fun installWithSession(file: File, candidate: UpdateCandidate) {
        val installer = packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())

        val sessionId = installer.createSession(params)
        installSessionId = sessionId
        runCatching {
            installer.registerSessionCallback(
                installSessionCallback,
                Handler(Looper.getMainLooper()),
            )
        }
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("detour-update.apk", 0, file.length()).use { output ->
                    file.inputStream().use { input -> input.copyTo(output) }
                    session.fsync(output)
                }

                val statusIntent = Intent(context, UpdateInstallReceiver::class.java)
                    .setAction(UPDATE_INSTALL_ACTION)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    statusIntent,
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                _state.value = UpdateState.Installing(candidate, InstallPhase.WaitingForConfirmation)
                session.commit(pendingIntent.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
    }

    private val installSessionCallback = object : PackageInstaller.SessionCallback() {
        override fun onCreated(sessionId: Int) = Unit

        override fun onBadgingChanged(sessionId: Int) = Unit

        override fun onActiveChanged(sessionId: Int, active: Boolean) {
            if (sessionId != installSessionId || !active) return
            val current = _state.value as? UpdateState.Installing ?: return
            _state.value = current.copy(phase = InstallPhase.Updating)
        }

        override fun onProgressChanged(sessionId: Int, progress: Float) {
            if (sessionId != installSessionId) return
            val current = _state.value as? UpdateState.Installing ?: return
            _state.value = current.copy(phase = InstallPhase.Updating, progress = progress.coerceIn(0f, 1f))
        }

        override fun onFinished(sessionId: Int, success: Boolean) {
            if (sessionId == installSessionId) {
                unregisterInstallCallback()
            }
        }
    }

    private fun unregisterInstallCallback() {
        if (installSessionId < 0) return
        runCatching {
            packageManager.packageInstaller.unregisterSessionCallback(installSessionCallback)
        }
        installSessionId = -1
    }

    private fun installWithFileProvider(file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun onInstallStatus(status: Int, intent: Intent?) {
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                currentCandidate()?.let { candidate ->
                    _state.value = UpdateState.Installing(candidate, InstallPhase.WaitingForConfirmation)
                }
                @Suppress("DEPRECATION")
                val confirm = intent?.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                _state.value = UpdateState.Done
                pendingInstallFile?.delete()
                pendingInstallFile = null
                clearVerified()
                cleanUpdatesDir(keep = emptySet())
                UpdateNotifications.cancelAll(context)
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                val file = pendingInstallFile
                val candidate = currentCandidate()
                _state.value = if (file != null && file.exists() && candidate != null) {
                    UpdateState.ReadyToInstall(candidate, file)
                } else {
                    UpdateState.Idle
                }
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                _state.value = UpdateState.Failed(context.getString(R.string.update_error_blocked), currentCandidate())
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                _state.value = UpdateState.Failed(context.getString(R.string.update_error_signature), currentCandidate())
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                _state.value = UpdateState.Failed(context.getString(R.string.update_error_signature), currentCandidate())
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                _state.value = UpdateState.Failed(context.getString(R.string.update_error_storage), currentCandidate())
            }

            else -> {
                _state.value = UpdateState.Failed(context.getString(R.string.update_error_installer), currentCandidate())
            }
        }

        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            unregisterInstallCallback()
        }
    }

    fun onPackageReplaced() {
        UpdateNotifications.cancelAll(context)
        cleanUpdatesDir(keep = emptySet())
        pendingInstallFile?.delete()
        pendingInstallFile = null
        clearVerified()
        unregisterInstallCallback()
    }

    private fun currentCandidate(): UpdateCandidate? {
        return when (val current = _state.value) {
            is UpdateState.Available -> current.candidate
            is UpdateState.Downloading -> current.candidate
            is UpdateState.Verifying -> current.candidate
            is UpdateState.ReadyToInstall -> current.candidate
            is UpdateState.NeedsPermission -> current.candidate
            is UpdateState.Installing -> current.candidate
            is UpdateState.Failed -> current.candidate
            else -> null
        }
    }

    private fun cachedApk(asset: UpdateAsset, candidate: UpdateCandidate): File? {
        val file = File(updatesDir, asset.name)
        if (!file.exists() || file.length() == 0L) return null
        if (asset.size > 0 && file.length() != asset.size) return null

        val digest = parseSha256Digest(asset.digest)
        if (digest != null) {
            if (!sha256(file).equals(digest, ignoreCase = true)) return null
        } else if (!isVerified(file)) {
            return null
        }

        if (validateArchive(file, candidate) != null) return null
        return file
    }

    private fun markVerified(file: File, candidate: UpdateCandidate) {
        verifiedDownload = VerifiedDownload(
            path = file.absolutePath,
            size = file.length(),
            lastModified = file.lastModified(),
            tagName = candidate.tagName,
            versionCode = candidate.expectedVersionCode,
        )
    }

    private fun clearVerified() {
        verifiedDownload = null
    }

    private fun isVerified(file: File): Boolean {
        return verifiedDownload?.matches(file) == true
    }

    private fun cleanUpdatesDir(keep: Set<String>) {
        if (!updatesDir.exists()) return

        updatesDir.listFiles()?.forEach { file ->
            if (file.name !in keep) {
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }
        }
    }

    class UpdateException(message: String) : Exception(message)
}
