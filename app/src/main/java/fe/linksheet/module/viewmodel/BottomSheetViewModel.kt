package fe.linksheet.module.viewmodel


import android.app.Activity
import android.app.Application
import android.app.DownloadManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.MetaDataHandler
import app.linksheet.feature.browser.core.Browser
import app.linksheet.feature.browser.usecase.PrivateBrowserUseCase
import app.linksheet.feature.downloader.core.DownloadCheckResult
import app.linksheet.feature.downloader.core.DownloadManagerActivity
import app.linksheet.feature.downloader.core.DownloadManagerDiscovery
import app.linksheet.feature.downloader.core.decodePackageSet
import app.linksheet.feature.downloader.core.downloadMimeTypeForFileName
import app.linksheet.feature.downloader.core.pickDownloadActivity
import app.linksheet.feature.profile.core.ProfileSwitcher
import app.linksheet.mozilla.components.support.utils.SafeIntent
import coil3.ImageLoader
import fe.composekit.extension.getSystemServiceOrThrow
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.composekit.preference.asFunction
import fe.linksheet.R
import fe.linksheet.activity.BottomSheetActivity
import fe.linksheet.activity.bottomsheet.AppClickInteraction
import fe.linksheet.activity.bottomsheet.AppInteraction
import fe.linksheet.activity.bottomsheet.ChoiceButtonInteraction
import fe.linksheet.activity.bottomsheet.ClickModifier
import fe.linksheet.activity.bottomsheet.ClickType
import fe.linksheet.activity.bottomsheet.PreferredAppChoiceButtonInteraction
import fe.linksheet.activity.bottomsheet.TapConfig
import fe.linksheet.extension.android.tryStartActivity
import fe.linksheet.module.database.entity.AppSelectionHistory
import fe.linksheet.module.database.entity.PreferredApp
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.preference.experiment.ExperimentRepository
import fe.linksheet.module.preference.experiment.Experiments
import fe.linksheet.module.repository.AppSelectionHistoryRepository
import fe.linksheet.module.repository.PreferredAppRepository
import fe.linksheet.module.resolver.IntentResolveResult
import fe.linksheet.module.resolver.IntentResolver
import fe.linksheet.module.resolver.ResolveOptions
import fe.linksheet.module.resolver.SelfIntentUseCase
import fe.linksheet.module.resolver.util.*
import fe.linksheet.module.resolver.workaround.GithubWorkaround
import fe.linksheet.module.viewmodel.base.BaseViewModel
import fe.linksheet.util.intent.StandardIntents
import fe.std.result.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import java.util.Locale
import android.widget.Toast
import java.io.File

class BottomSheetViewModel(
    val context: Application,
    val preferenceRepository: AppPreferenceRepository,
    experimentRepository: ExperimentRepository,
    private val preferredAppRepository: PreferredAppRepository,
    private val appSelectionHistoryRepository: AppSelectionHistoryRepository,
    val profileSwitcher: ProfileSwitcher,
    private val intentResolver: IntentResolver,
    val imageLoader: ImageLoader,
    private val intentLauncher: IntentLauncher,
    private val metaDataHandler: MetaDataHandler,
    private val privateBrowserUseCase: PrivateBrowserUseCase,
    private val downloadManagerDiscovery: DownloadManagerDiscovery,
    val selfIntentUseCase: SelfIntentUseCase
) : BaseViewModel(preferenceRepository), KoinComponent {
    private val logger = Logger("BottomSheetViewModel")
    val clipboardManager = context.getSystemServiceOrThrow<ClipboardManager>()
    val downloadManager = context.getSystemServiceOrThrow<DownloadManager>()

    val themeAmoled = preferenceRepository.asViewModelState(AppPreferences.themeV2.amoled)
    val hideAfterCopying = preferenceRepository.asFunction(AppPreferences.bottomSheet.actionBar.hideAfterCopying)
    val hideAfterDownloading = preferenceRepository.asFunction(AppPreferences.downloader.hideAfterDownloading)
    val urlCopiedToast = preferenceRepository.asFunction(AppPreferences.notifications.urlCopiedToast)
    val downloadStartedToast = preferenceRepository.asFunction(AppPreferences.notifications.downloadStartedToast)
    val gridLayout = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.gridLayout)
    val showOpenWithHeader = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.showOpenWithHeader)
    val closeOnBackPress = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.closeOnBackPress)
    val resolveViaToast = preferenceRepository.asViewModelState(AppPreferences.notifications.resolveViaToast)
    val resolveViaFailedToast = preferenceRepository.asViewModelState(AppPreferences.notifications.resolveViaFailedToast)
    val enableActionBar = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.enable)
    val enableRequestPrivateBrowsingButton = preferenceRepository.asViewModelState(AppPreferences.browser.enable)
    val showAsReferrer = preferenceRepository.asViewModelState(AppPreferences.privacy.showLinkSheetAsReferrer)
    val hideBottomSheetChoiceButtons = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.hideBottomSheetChoiceButtons)
    val enableIgnoreLibRedirectButton = preferenceRepository.asViewModelState(AppPreferences.libRedirect.enableIgnoreLibRedirectButton)
    val enableOpenExternallyButton = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.enableOpenExternallyButton)
    val bottomSheetProfileSwitcher = preferenceRepository.asViewModelState(AppPreferences.profileSwitcher.enable)
    val tapConfigSingle = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.tapConfig.single)
    val tapConfigDouble = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.tapConfig.double)
    val tapConfigLong = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.tapConfig.long)
    val expandOnAppSelect = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.expandOnAppSelect)
    val bottomSheetNativeLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.bottomSheetNativeLabel)
    val expandFully = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.expandFully)
    val doubleTapUrl = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.doubleTapUrl)
    val showCopyLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showCopyLabel)
    val showShareLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showShareLabel)
    val showDownloadLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showDownloadLabel)
    val showUndoLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showUndoLabel)
    val showIgnoreLibRedirectLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showIgnoreLibRedirectLabel)
    val showManualRedirectLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showManualRedirectLabel)
    val showOpenExternallyLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showOpenExternallyLabel)
    val showProfileLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showProfileLabel)
    val interceptAccidentalTaps = experimentRepository.asViewModelState(Experiments.interceptAccidentalTaps)
    val parseTextUrlsToHttps = experimentRepository.asFunction(Experiments.parseTextUrlsToHttps)
    val downloaderEnabled = preferenceRepository.asViewModelState(AppPreferences.downloader.enable)
    val preferredDownloadManager = preferenceRepository.asViewModelState(AppPreferences.downloader.preferredManager)
    val downloaderMode = preferenceRepository.asViewModelState(AppPreferences.downloader.mode)
    val twoStageDownloaderPicker = preferenceRepository.asViewModelState(AppPreferences.downloader.twoStagePicker)
    val chosenDownloaders = preferenceRepository.asViewModelState(AppPreferences.downloader.chosenDownloaders)
    val followRedirectsEnabled = preferenceRepository.asViewModelState(AppPreferences.followRedirects.enable)
    val useClearUrls = preferenceRepository.asViewModelState(AppPreferences.useClearUrls)
    val showUndoButton = preferenceRepository.asViewModelState(AppPreferences.showUndoButton)
    val undoClearUrls = preferenceRepository.asViewModelState(AppPreferences.undo.undoClearUrls)
    val undoInstagramShareLinkCleaner =
        preferenceRepository.asViewModelState(AppPreferences.undo.undoInstagramShareLinkCleaner)
    val undoFastForward = preferenceRepository.asViewModelState(AppPreferences.undo.undoFastForward)
    val undoFollowRedirects = preferenceRepository.asViewModelState(AppPreferences.undo.undoFollowRedirects)
    val undoAmp2Html = preferenceRepository.asViewModelState(AppPreferences.undo.undoAmp2Html)
    val undoResolveEmbeds = preferenceRepository.asViewModelState(AppPreferences.undo.undoResolveEmbeds)
    val undoLibRedirect = preferenceRepository.asViewModelState(AppPreferences.undo.undoLibRedirect)
    val followRedirectsMode = preferenceRepository.asViewModelState(AppPreferences.followRedirects.mode)
    val noBottomSheetStateSave = experimentRepository.asViewModelState(Experiments.noBottomSheetStateSave)
    val appListSelectedIdx = mutableIntStateOf(-1)
    val events = intentResolver.events
    val interactions = intentResolver.interactions

    private val _resolveResultFlow = MutableStateFlow<BottomSheetState>(BottomSheetState.Pending)
    val resolveResultFlow = _resolveResultFlow.asStateFlow()

    // Metadata updates which arrived before the sheet showed their link.
    private val metadataMerger = MetadataUpdateMerger()

    // The app of a result is launched at most once: a metadata update carries the same app, so it
    // must not start it a second time.
    private val autoLaunchGate = AutoLaunchGate()

    private val _urlTools = MutableStateFlow(UrlTools())
    val urlTools = _urlTools.asStateFlow()

    init {
        // Downloadability and previews resolve after the sheet has already shown
        // the app choices; merge them into the current sheet state.
        viewModelScope.launch {
            intentResolver.metadataUpdates.collect { update ->
                try {
                    applyMetadataUpdate(update)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // A failed merge must not kill the collector, otherwise no
                    // download button or preview ever shows up again.
                    logger.error("Failed to merge metadata update", e)
                }
            }
        }
    }

    /**
     * A metadata update can arrive before the first resolve result is emitted,
     * for example when the download check is answered from the cache right
     * away. Such an update is kept until the sheet shows the link it belongs
     * to, otherwise the download button would never appear.
     */
    private suspend fun applyMetadataUpdate(update: IntentResolveResult.Default) {
        val current = (_resolveResultFlow.value as? BottomSheetState.Default)?.result
        val apply = metadataMerger.onUpdate(update, current)
        if (apply != null) {
            emitMetadataState(apply)
        }
    }

    /**
     * The update which arrived before the result is applied now, otherwise the
     * download button would never appear.
     */
    private suspend fun applyPendingMetadataUpdate(resolveResult: IntentResolveResult) {
        if (resolveResult !is IntentResolveResult.Default) return

        val update = metadataMerger.onResult(resolveResult) ?: return
        emitMetadataState(update)
    }

    private suspend fun emitMetadataState(update: IntentResolveResult.Default) {
        withContext(Dispatchers.IO) {
            _resolveResultFlow.emit(buildBottomSheetState(update))
        }
    }

    fun setUrlTools(tools: UrlTools) {
        _urlTools.value = tools
    }

    fun warmupAsync() = viewModelScope.launch {
        intentResolver.warmup()
    }

    private val _initialIntent = MutableStateFlow<Intent?>(null)
    val intentFlow = _initialIntent.asStateFlow()

    private val _latestNewIntent = MutableStateFlow<Intent?>(null)
    val latestNewIntentFlow = _latestNewIntent.asStateFlow()

    fun tryEmitIntent(initialIntent: Intent?, latestNewIntent: Intent?) {
        if (initialIntent != null) {
            _initialIntent.tryEmit(initialIntent)
        }

        _latestNewIntent.tryEmit(latestNewIntent)
    }

    fun resolveAsync(intent: SafeIntent, options: ResolveOptions, reset: Boolean = true): Job {
        return viewModelScope.launch(Dispatchers.IO) {
            if (reset) {
                metadataMerger.clear()
                autoLaunchGate.reset()
                _resolveResultFlow.emit(BottomSheetState.Pending)
            }
            val resolveResult = intentResolver.resolve(intent, options)
            val state = buildBottomSheetState(resolveResult)
            _resolveResultFlow.emit(state)
            // The metadata update can arrive before the result above, so it is
            // applied now.
            applyPendingMetadataUpdate(resolveResult)
        }
    }

    private suspend fun buildBottomSheetState(resolveResult: IntentResolveResult): BottomSheetState {
        return when(resolveResult) {
            is IntentResolveResult.Default -> {
                val infoState = buildPrivateBrowsingInfoState(resolveResult)
                val downloadable = resolveResult.downloadable as? DownloadCheckResult.Downloadable
                val url = resolveResult.uri?.toString()
                val downloadManagers = if (
                    downloadable != null &&
                    url != null &&
                    twoStageDownloaderPicker.value
                ) {
                    downloadManagerDiscovery.findDownloadManagers(
                        url = url,
                        contentType = downloadable.contentType,
                    )
                } else emptyList()

                BottomSheetState.Default(resolveResult, infoState, downloadManagers)
            }
            is IntentResolveResult.IntentParseFailed -> BottomSheetState.IntentParseFailed(resolveResult)
            is IntentResolveResult.IntentResult -> BottomSheetState.IntentResult(resolveResult)
            IntentResolveResult.NoScenarioFound -> BottomSheetState.NoScenarioFound
            is IntentResolveResult.OtherProfile -> BottomSheetState.OtherProfile(resolveResult)
            IntentResolveResult.Pending -> BottomSheetState.Pending
            IntentResolveResult.ResolveUrlFailed -> BottomSheetState.ResolveUrlFailed
            IntentResolveResult.UrlModificationFailed -> BottomSheetState.UrlModificationFailed
            is IntentResolveResult.WebSearch -> BottomSheetState.WebSearch(resolveResult)
        }
    }

    fun startPackageInfoActivity(context: Activity, info: ActivityAppInfo): Boolean {
        val intent = StandardIntents.createAppSettingsIntent(info.packageName)
        return context.tryStartActivity(intent).isSuccess()
    }

    private val Intent.pkgCmp: Pair<String?, ComponentName?>
        get() = component?.let { it.packageName to it } ?: (`package` to null)

    private suspend fun persistSelectedIntent(intent: Intent, always: Boolean) {
        val [packageName, component] = intent.pkgCmp

        if (packageName == null && component == null) {
            logger.error("Passed intent does neither have a package, nor a component, can't persist")
            return
        }

        val host = intent.data!!.host!!.lowercase(Locale.getDefault())
        val app = PreferredApp.new(
            host = host,
            pkg = packageName!!,
            cmp = component,
            always = always
        )

        logger.debug { "Inserting $app" }

        runCatching {
            withContext(Dispatchers.IO) {
                preferredAppRepository.insert(app)
            }
        }.onFailure {
            logger.error("Failed insert", it)
        }

        val historyEntry = AppSelectionHistory(
            host = host,
            packageName = packageName,
            lastUsed = System.currentTimeMillis()
        )

        logger.debug { "Inserting $historyEntry" }

        withContext(Dispatchers.IO) {
            appSelectionHistoryRepository.insert(historyEntry)
        }
    }

    fun startDownload(
        resources: Resources,
        uri: String,
        downloadable: DownloadCheckResult.Downloadable,
        manager: ActivityAppInfo? = null,
    ) {
        if (manager != null && tryStartDownloadManager(uri, manager, downloadable.fileName)) {
            if (downloadStartedToast()) Toast.makeText(context, R.string.download_started_toast, Toast.LENGTH_LONG).show()
            return
        }

        val preferredManager = preferredDownloadManager.value
        if (preferredManager != null && tryStartInPreferredManager(uri, preferredManager, downloadable.fileName)) {
            if (downloadStartedToast()) Toast.makeText(context, R.string.download_started_toast, Toast.LENGTH_LONG).show()
            return
        }

        val path = "${resources.getString(R.string.app_name)}${File.separator}${downloadable.fileName}"

        val request = DownloadManager.Request(uri.toUri())
//            .setTitle(resources.getString(R.string.linksheet_download))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, path)

        downloadManager.enqueue(request)
    }

    /**
     * Swaps the current sheet content for the download manager picker, reusing the list which was
     * precomputed while the link was being resolved so the transition is instant.
     *
     * When at least one downloader is ticked in settings the picker is limited to those apps. If
     * none of the ticked apps are installed the full list is shown instead, so it is never empty.
     */
    fun showDownloadPicker(uri: String, downloadable: DownloadCheckResult.Downloadable) {
        val current = _resolveResultFlow.value as? BottomSheetState.Default ?: return
        val detected = current.downloadManagers
        val chosen = decodePackageSet(chosenDownloaders.value)
        val managers = if (chosen.isEmpty()) {
            detected
        } else {
            detected.filter { it.packageName in chosen }.ifEmpty { detected }
        }

        _resolveResultFlow.value = BottomSheetState.DownloadPicker(
            result = current.result,
            privateBrowsingInfoState = current.privateBrowsingInfoState,
            uri = uri,
            downloadable = downloadable,
            managers = managers,
        )
    }

    /**
     * Hands a downloadable link to a manager explicitly picked by the user.
     */
    private fun tryStartDownloadManager(uri: String, manager: ActivityAppInfo, fileName: String?): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setClassName(manager.componentName.packageName, manager.componentName.className)
            setDataAndType(uri.toUri(), "application/octet-stream")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
        }.isSuccess
    }

    /**
     * Hands a downloadable link to the user's preferred download manager.
     * Returns false when the app is not installed, cannot handle the link or cannot be started.
     */
    private fun tryStartInPreferredManager(uri: String, savedValue: String, fileName: String?): Boolean {
        val data = uri.toUri()
        val mimeType = downloadMimeTypeForFileName(fileName)

        val savedComponent = savedValue
            .takeIf { it.contains('/') }
            ?.let(ComponentName::unflattenFromString)
        val packageName = savedComponent?.packageName ?: savedValue

        val queryIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(data, mimeType)
            `package` = packageName
        }
        val candidates = context.packageManager
            .queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName == packageName }
        if (candidates.isEmpty()) return false

        val target = savedComponent?.let { component ->
            candidates.firstOrNull {
                it.activityInfo.packageName == component.packageName && it.activityInfo.name == component.className
            }
        } ?: pickDownloadActivity(
            candidates.map {
                DownloadManagerActivity(
                    packageName = it.activityInfo.packageName,
                    activityName = it.activityInfo.name,
                    label = it.loadLabel(context.packageManager).toString(),
                )
            }
        )?.let { picked ->
            candidates.firstOrNull {
                it.activityInfo.packageName == picked.packageName && it.activityInfo.name == picked.activityName
            }
        } ?: return false

        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(data, mimeType)
                component = ComponentName(target.activityInfo.packageName, target.activityInfo.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
    }

    suspend fun makeOpenAppIntent(
        info: ActivityAppInfo,
        intent: Intent,
        referrer: Uri?,
        always: Boolean,
        privateBrowsingBrowser: Browser?,
        persist: Boolean,
    ): LaunchIntent {
        // (Hopefully) temporary workaround since Github Mobile doesn't support the releases/latest route (https://github.com/orgs/community/discussions/136120)
        GithubWorkaround.tryFixUri(info.componentName, intent.data)?.let { fixedUri ->
            intent.data = fixedUri
        }

        val launchIntent = intentLauncher.launch(info, intent, referrer, privateBrowsingBrowser)
        if (launchIntent is LaunchMainIntent) {
            return launchIntent
        }

        // Check for intent.data != null to make sure we don't attempt to persist web search intents
        if (persist && privateBrowsingBrowser == null && intent.data != null) {
            persistSelectedIntent(launchIntent.intent, always)
        }

        return launchIntent
    }

    fun ClickType.pickPreference(
        modifier: ClickModifier,
    ): TapConfig {
        if (modifier is ClickModifier.Private || modifier is ClickModifier.Always) {
            return TapConfig.OpenApp
        }

        return when (this) {
            ClickType.Single -> tapConfigSingle
            ClickType.Double -> tapConfigDouble
            ClickType.Long -> tapConfigLong
        }.value
    }

    suspend fun handleClick(
        activity: Activity,
        index: Int,
        isExpanded: Boolean,
        requestExpand: () -> Unit,
        result: Intent,
        referrer: Uri?,
        info: ActivityAppInfo,
        type: ClickType,
        modifier: ClickModifier,
    ): LaunchIntent? {
        val config = type.pickPreference(modifier)
        if (config is TapConfig.OpenApp) {
            return makeOpenAppIntent(
                info = info,
                intent = result,
                referrer = referrer,
                always = modifier is ClickModifier.Always,
                privateBrowsingBrowser = (modifier as? ClickModifier.Private)?.browser,
                persist = modifier !is ClickModifier.Private
            )
        }

        if (config is TapConfig.AlwaysOpenApp) {
            return makeOpenAppIntent(
                info = info,
                intent = result,
                referrer = referrer,
                always = true,
                privateBrowsingBrowser = (modifier as? ClickModifier.Private)?.browser,
                persist = modifier !is ClickModifier.Private
            )
        }

        if (config is TapConfig.OpenSettings) {
            startPackageInfoActivity(activity, info)
            return null
        }

        if (config is TapConfig.SelectItem) {
            appListSelectedIdx.intValue = if (appListSelectedIdx.intValue != index) index else -1
            if (appListSelectedIdx.intValue != -1 && !isExpanded && expandOnAppSelect.value) {
                requestExpand()
            }

            return null
        }

        return null
    }

    suspend fun handle(
        activity: BottomSheetActivity,
        state: BottomSheetState.Default,
        interaction: AppInteraction,
        expanded: Boolean,
        requestExpand: () -> Unit
    ): LaunchIntent? {
        val info = interaction.info ?: return null
        if (interaction is AppClickInteraction) {
            return handleClick(
                activity = activity,
                index = interaction.index,
                isExpanded = expanded,
                requestExpand = requestExpand,
                result = state.result.intent,
                referrer = state.result.referrer,
                info = info,
                type = interaction.type,
                modifier = interaction.modifier
            )
        }

        if (interaction is ChoiceButtonInteraction || interaction is PreferredAppChoiceButtonInteraction) {
            val modifier = interaction.modifier
            return makeOpenAppIntent(
                info = info,
                intent = state.result.intent,
                referrer = state.result.referrer,
                always = modifier is ClickModifier.Always,
                privateBrowsingBrowser = (modifier as? ClickModifier.Private)?.browser,
                persist = modifier !is ClickModifier.Private
            )
        }

        return null
    }

    suspend fun maybeHandleResult(state: BottomSheetState?): Launchable? {
        return when (state) {
            is BottomSheetState.Default if state.result.hasAutoLaunchApp && state.result.app != null -> {
                // The app of a result is launched once: a metadata update of the same link carries
                // the same app and must not start it again.
                if (!autoLaunchGate.tryAcquire()) return null

                makeOpenAppIntent(
                    state.result.app,
                    state.result.intent,
                    state.result.referrer,
                    state.result.isRegularPreferredApp,
                    null,
                    false
                )
            }

            is BottomSheetState.IntentResult -> LaunchRawIntent(state.result.intent)
            is BottomSheetState.OtherProfile -> {
                profileSwitcher.getProfiles()?.singleOrNull()?.let {
                    LaunchOtherProfileIntent(it, state.result.url.toString())
                }
            }

            else -> null
        }
    }

    suspend fun buildPrivateBrowsingInfoState(resolveResult: IntentResolveResult.Default): PrivateBrowsingInfoState {
        val hasUri = resolveResult.uri != null
        if (!enableRequestPrivateBrowsingButton.value || !hasUri) return PrivateBrowsingInfoState(emptyMap())
        val allApps = resolveResult.resolved + resolveResult.filteredItem
        val map = mutableMapOf<ActivityAppInfo, Browser>()
        for (info in allApps) {
            if (info == null) continue
            val browser = privateBrowserUseCase.isAllowedKnownBrowser(info.componentName, true) ?: continue
            map[info] = browser
        }
        return PrivateBrowsingInfoState(map)
    }

    fun getMetaData(activity: Activity): Bundle? {
        return metaDataHandler.getMetaData(activity)
    }
}

// Need to wrap resolver results since Default needs private browsing state infos which are not a resolver concern
// TODO: Clean this up by not embedding result and instead copying props of each IntentResolveState?
/**
 * State of the undo chip under the url in the sheet. Never persisted: it only lives while the sheet
 * is open.
 *
 * [cleaned] means an automatic URL-changing feature changed the url the sheet was opened with,
 * [edited] means the url was changed in the sheet, and [showUndo] tells the url bar to show the chip.
 */
data class UrlTools(
    val cleaned: Boolean = false,
    val edited: Boolean = false,
    val showUndo: Boolean = false,
)

sealed interface BottomSheetState {
    data object Pending : BottomSheetState
    data class WebSearch(val result: IntentResolveResult.WebSearch) : BottomSheetState
    class IntentResult(val result: IntentResolveResult.IntentResult) : BottomSheetState
    class OtherProfile(val result: IntentResolveResult.OtherProfile) : BottomSheetState
    class Default(
        val result: IntentResolveResult.Default,
        val privateBrowsingInfoState: PrivateBrowsingInfoState,
        val downloadManagers: List<ActivityAppInfo> = emptyList(),
    ) : BottomSheetState
    class DownloadPicker(
        val result: IntentResolveResult.Default,
        val privateBrowsingInfoState: PrivateBrowsingInfoState,
        val uri: String,
        val downloadable: DownloadCheckResult.Downloadable,
        val managers: List<ActivityAppInfo>,
    ) : BottomSheetState
    data class IntentParseFailed(val result: IntentResolveResult.IntentParseFailed) : BottomSheetState
    data object UrlModificationFailed : BottomSheetState
    data object ResolveUrlFailed : BottomSheetState
    data object NoScenarioFound : BottomSheetState
}

@JvmInline
value class PrivateBrowsingInfoState(private val map: Map<ActivityAppInfo, Browser>) {
    fun getBrowser(activityAppInfo: ActivityAppInfo): Browser? {
        return map[activityAppInfo]
    }
}
