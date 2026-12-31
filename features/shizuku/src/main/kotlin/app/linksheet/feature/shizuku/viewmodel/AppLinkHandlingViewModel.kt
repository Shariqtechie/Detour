package app.linksheet.feature.shizuku.viewmodel

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.DomainVerificationAppInfo
import app.linksheet.feature.app.core.LinkHandling
import app.linksheet.feature.app.usecase.DomainVerificationUseCase
import app.linksheet.feature.shizuku.R
import app.linksheet.feature.shizuku.core.AppLinkWriteError
import app.linksheet.feature.shizuku.core.AppLinkWriteResult
import app.linksheet.feature.shizuku.core.ShizukuAppLinkWriter
import app.linksheet.feature.shizuku.log.ShizukuLogger
import app.linksheet.feature.shizuku.preference.ShizukuPreferences
import app.linksheet.feature.shizuku.service.ShizukuManagementService
import app.linksheet.feature.shizuku.service.allOk
import app.linksheet.feature.shizuku.usecase.ShizukuStatusUseCase
import fe.composekit.core.AndroidVersion
import fe.composekit.preference.asFlow
import fe.std.result.isSuccess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppLinkHandlingRow(
    val packageName: String,
    val allowed: Boolean,
    val suspended: Boolean,
)

private data class WriteRequest(
    val packageName: String,
    val allowed: Boolean,
    val batch: Boolean = false,
)

class AppLinkHandlingViewModel(
    private val context: Context,
    preferenceRepository: AppPreferenceRepository,
    private val shizukuPreferences: ShizukuPreferences,
    val statusUseCase: ShizukuStatusUseCase,
    private val managementService: ShizukuManagementService,
    private val domainVerificationUseCase: DomainVerificationUseCase,
    private val writer: ShizukuAppLinkWriter,
    private val logger: ShizukuLogger,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    val autoDisableLinkHandling = preferenceRepository.asViewModelState(shizukuPreferences.autoDisableLinkHandling)
    val enabledFlow = preferenceRepository.asFlow(shizukuPreferences.enable)
    val status = statusUseCase.statusFlow

    val appListModel by lazy {
        AppListModel(
            queryApps = { queryApps() },
            scope = viewModelScope,
            dispatcher = ioDispatcher
        )
    }

    private val rowLock = Any()

    private val _rows = MutableStateFlow<Map<String, AppLinkHandlingRow>>(emptyMap())
    val rowsByPackage: StateFlow<Map<String, AppLinkHandlingRow>> = _rows.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed = _loadFailed.asStateFlow()

    private val _pending = MutableStateFlow<Set<String>>(emptySet())

    private val _batchRunning = MutableStateFlow(false)
    val batchRunning = _batchRunning.asStateFlow()

    // Only read and changed inside synchronized(rowLock).
    private var batchRemaining = 0

    private val _resetRunning = MutableStateFlow(false)
    val resetRunning = _resetRunning.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val writeQueue = Channel<WriteRequest>(Channel.UNLIMITED)

    init {
        viewModelScope.launch { processWrites() }
    }

    private fun isReadyNow(): Boolean {
        return AndroidVersion.isAtLeastApi31S() &&
            enabledFlow.value &&
            status.value.allOk &&
            writer.isReady()
    }

    private fun notifyNotReady() {
        _messages.tryEmit(context.getString(R.string.settings_shizuku__text_shizuku_not_ready))
        managementService.refreshStatus()
    }

    fun onResume() {
        managementService.refreshStatus()
        appListModel.refresh()
    }

    fun refresh() {
        appListModel.refresh()
    }

    private fun queryApps(): List<DomainVerificationAppInfo> {
        return runCatching {
            val infos = domainVerificationUseCase.getDomainVerificationAppInfoList()
                .filter { info ->
                    info.packageName != context.packageName &&
                        (info.linkHandling == LinkHandling.Allowed || info.linkHandling == LinkHandling.Disallowed)
                }
            val suspendedByPackage = infos.associate { info -> info.packageName to isSuspended(info.packageName) }
            synchronized(rowLock) { reconcile(infos, suspendedByPackage) }
            _loadFailed.value = false
            infos
        }.getOrElse { throwable ->
            logger.error("AppLinks", "App list read failed", throwable)
            _loadFailed.value = true
            emptyList()
        }
    }

    private fun reconcile(
        infos: List<DomainVerificationAppInfo>,
        suspendedByPackage: Map<String, Boolean>,
    ) {
        val pending = _pending.value
        val current = _rows.value
        val next = mutableMapOf<String, AppLinkHandlingRow>()
        val seen = mutableSetOf<String>()
        for (info in infos) {
            val packageName = info.packageName
            seen += packageName
            val suspended = suspendedByPackage[packageName] ?: false
            val existing = current[packageName]
            next[packageName] = if (packageName in pending && existing != null) {
                existing.copy(suspended = suspended)
            } else {
                AppLinkHandlingRow(
                    packageName = packageName,
                    allowed = info.linkHandling == LinkHandling.Allowed,
                    suspended = suspended
                )
            }
        }
        for (packageName in pending) {
            if (packageName !in seen) {
                current[packageName]?.let { row -> next[packageName] = row }
            }
        }
        _rows.value = next
    }

    private fun isSuspended(packageName: String): Boolean {
        val applicationInfo = runCatching {
            context.packageManager.getApplicationInfo(packageName, 0)
        }.getOrNull()
        val flags = applicationInfo?.flags ?: 0
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            (flags and ApplicationInfo.FLAG_SUSPENDED) != 0
    }

    private fun updateAllowedLocked(packageName: String, allowed: Boolean) {
        val current = _rows.value
        val existing = current[packageName] ?: return
        if (existing.allowed == allowed) return
        _rows.value = current + (packageName to existing.copy(allowed = allowed))
    }

    fun toggle(packageName: String, allowed: Boolean) {
        if (_resetRunning.value || _batchRunning.value) return
        if (packageName in _pending.value) return
        if (!isReadyNow()) {
            notifyNotReady()
            return
        }
        synchronized(rowLock) {
            val existing = _rows.value[packageName] ?: return
            _rows.value = _rows.value + (packageName to existing.copy(allowed = allowed))
            _pending.value = _pending.value + packageName
        }
        writeQueue.trySend(WriteRequest(packageName, allowed, batch = false))
    }

    fun setAll(allowed: Boolean) {
        if (_resetRunning.value || _batchRunning.value) return
        if (!isReadyNow()) {
            notifyNotReady()
            return
        }
        val shown = appListModel.appsFiltered.value?.apps.orEmpty()
        val targets = synchronized(rowLock) {
            val rows = _rows.value
            val pending = _pending.value
            val targetList = shown.filter { info ->
                val packageName = info.packageName
                packageName !in pending &&
                    (rows[packageName]?.allowed ?: (info.linkHandling == LinkHandling.Allowed)) != allowed
            }
            if (targetList.isEmpty()) return@synchronized emptyList()
            val nextRows = rows.toMutableMap()
            val nextPending = pending.toMutableSet()
            for (info in targetList) {
                val packageName = info.packageName
                val existing = nextRows[packageName]
                if (existing != null) {
                    nextRows[packageName] = existing.copy(allowed = allowed)
                }
                nextPending += packageName
            }
            _rows.value = nextRows
            _pending.value = nextPending
            batchRemaining = targetList.size
            _batchRunning.value = true
            targetList
        }
        if (targets.isEmpty()) return
        for (info in targets) {
            writeQueue.trySend(WriteRequest(info.packageName, allowed, batch = true))
        }
    }

    private suspend fun processWrites() {
        for (request in writeQueue) {
            var needsRefresh = false
            var refreshStatus = false
            var message: String? = null
            try {
                val result = withContext(ioDispatcher) {
                    runCatching { writer.setAllowed(request.packageName, request.allowed) }
                        .getOrElse { throwable ->
                            logger.error("AppLinks", "Unexpected error while changing link handling", throwable)
                            AppLinkWriteResult(
                                success = false,
                                message = context.getString(R.string.settings_shizuku__text_could_not_change_setting),
                                error = AppLinkWriteError.UNEXPECTED,
                            )
                        }
                }

                if (result.success) {
                    val actual = result.actualAllowed
                    if (actual != null) {
                        synchronized(rowLock) {
                            updateAllowedLocked(request.packageName, actual)
                        }
                    } else {
                        needsRefresh = true
                    }
                } else {
                    when (result.error) {
                        AppLinkWriteError.NOT_READY -> {
                            refreshStatus = true
                            needsRefresh = true
                        }
                        AppLinkWriteError.NOT_FOUND -> {
                            refreshStatus = true
                            needsRefresh = true
                        }
                        else -> {
                            val actual = result.actualAllowed
                            if (actual != null) {
                                synchronized(rowLock) {
                                    updateAllowedLocked(request.packageName, actual)
                                }
                            } else {
                                needsRefresh = true
                            }
                        }
                    }
                    message = result.message
                        ?: context.getString(R.string.settings_shizuku__text_could_not_change_setting)
                }
            } catch (throwable: Throwable) {
                logger.error("AppLinks", "Unexpected error while changing link handling", throwable)
                needsRefresh = true
                message = context.getString(R.string.settings_shizuku__text_could_not_change_setting)
            } finally {
                synchronized(rowLock) {
                    _pending.value = _pending.value - request.packageName
                    if (request.batch) {
                        batchRemaining = (batchRemaining - 1).coerceAtLeast(0)
                        if (batchRemaining == 0) {
                            _batchRunning.value = false
                        }
                    }
                }
            }
            if (refreshStatus) {
                managementService.refreshStatus()
            }
            if (message != null) {
                _messages.tryEmit(message)
            }
            if (needsRefresh) {
                refreshRow(request.packageName)
            }
        }
    }

    private suspend fun refreshRow(packageName: String) {
        val updated = withContext(ioDispatcher) {
            runCatching { domainVerificationUseCase.createDomainVerificationAppInfo(packageName) }.getOrNull()
        }
        val suspended = withContext(ioDispatcher) {
            if (updated != null) isSuspended(packageName) else false
        }
        synchronized(rowLock) {
            val current = _rows.value
            val existing = current[packageName]
            if (updated != null && existing != null) {
                _rows.value = current + (
                    packageName to existing.copy(
                        allowed = updated.linkHandling == LinkHandling.Allowed,
                        suspended = suspended
                    )
                )
            } else if (updated == null) {
                _rows.value = current - packageName
            }
        }
    }

    fun resetAppLinks() {
        if (_resetRunning.value || _batchRunning.value) return
        if (!isReadyNow()) {
            notifyNotReady()
            return
        }
        viewModelScope.launch {
            _resetRunning.value = true
            try {
                val result = withContext(ioDispatcher) {
                    runCatching { managementService.resetAppLinks() }.getOrNull()
                }
                if (result != null && result.isSuccess()) {
                    _messages.tryEmit(context.getString(R.string.settings_shizuku__toast_reset_app_link_verification))
                    appListModel.refresh()
                } else {
                    managementService.refreshStatus()
                    _messages.tryEmit(context.getString(R.string.settings_shizuku__text_could_not_reset_app_links))
                }
            } finally {
                _resetRunning.value = false
            }
        }
    }
}
