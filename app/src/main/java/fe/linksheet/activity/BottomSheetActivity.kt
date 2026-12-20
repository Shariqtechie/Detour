package fe.linksheet.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.linksheet.compose.debug.LocalUiDebug
import app.linksheet.compose.debugBorder
import app.linksheet.compose.extension.collectOnIO
import app.linksheet.feature.downloader.core.DownloaderMode
import app.linksheet.feature.libredirect.database.entity.LibRedirectDefault
import app.linksheet.feature.profile.core.switchTo
import app.linksheet.m3sheet.androidx.compose.material3_1_5_0_rc01.ComposeMaterial3Flags
import app.linksheet.m3sheet.androidx.compose.material3_1_5_0_rc01.SheetValue
import app.linksheet.mozilla.components.support.utils.WebURLFinder
import app.linksheet.mozilla.components.support.utils.toSafeIntent
import fe.android.compose.extension.thenIf
import fe.composekit.extension.setText
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.linksheet.R
import fe.linksheet.activity.bottomsheet.*
import fe.linksheet.activity.bottomsheet.compat.m3fix.M3FixModalBottomSheet
import fe.linksheet.activity.bottomsheet.compat.m3fix.rememberM3FixModalBottomSheetState
import fe.linksheet.activity.bottomsheet.content.failure.FailureSheetContentWrapper
import fe.linksheet.activity.bottomsheet.content.pending.LoadingIndicatorWrapper
import fe.linksheet.activity.bottomsheet.content.success.download.DownloadPickerSheet
import fe.linksheet.activity.bottomsheet.content.success.url.ActionBarLabels
import fe.linksheet.composable.ui.AppTheme
import fe.linksheet.extension.android.showToast
import fe.linksheet.module.resolver.*
import fe.linksheet.module.resolver.util.LaunchIntent
import fe.linksheet.module.resolver.util.LaunchOtherProfileIntent
import fe.linksheet.module.resolver.util.Launchable
import fe.linksheet.module.viewmodel.BottomSheetState
import fe.linksheet.module.viewmodel.BottomSheetViewModel
import fe.linksheet.module.viewmodel.UrlTools
import fe.linksheet.util.intent.Intents
import fe.linksheet.util.intent.StandardIntents
import fe.linksheet.util.intent.parser.IntentParser
import fe.std.result.getOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.component.KoinComponent
import app.linksheet.compose.R as CommonR

//import relocated.androidx.compose.material3.SheetValue
//import relocated.androidx.compose.material3.rememberModalBottomSheetState

/** Returns intent metadata that is safe to log without exposing the intent data URI. */
internal fun Intent.safeLogDescription(): String {
    return "action=${action ?: "null"}, host=${data?.host ?: "null"}"
}

/** Returns state metadata that is safe to log without exposing a URI path or query. */
internal fun BottomSheetState.safeLogDescription(): String = when (this) {
    is BottomSheetState.Pending -> "Pending"
    is BottomSheetState.WebSearch -> "WebSearch"
    is BottomSheetState.IntentResult -> "IntentResult"
    is BottomSheetState.OtherProfile -> "OtherProfile"
    is BottomSheetState.Default -> "Default(host=${result.uri?.host ?: "null"})"
    is BottomSheetState.DownloadPicker -> "DownloadPicker(host=${uri.toUri().host ?: "null"})"
    is BottomSheetState.IntentParseFailed -> "IntentParseFailed"
    is BottomSheetState.UrlModificationFailed -> "UrlModificationFailed"
    is BottomSheetState.ResolveUrlFailed -> "ResolveUrlFailed"
    is BottomSheetState.NoScenarioFound -> "NoScenarioFound"
}

// Must not be moved or renamed since LinkSheetCompat hardcodes the package/name
class BottomSheetActivity : BaseComponentActivity(), KoinComponent {
    private val logger = Logger("BottomSheetActivity")
    private val viewModel by viewModel<BottomSheetViewModel>()

    // The intent the sheet was opened with; undo and link editing go back to it
    private var originalIntent: Intent? = null

    // The url the sheet was opened with, before ClearURLs. Never persisted.
    private var openedUrl: String? = null

    // The url the user typed in the sheet, or null when the link was not edited. Never persisted.
    private var editedUrl: String? = null

    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        Log.d(BottomSheetActivity::class.simpleName, "Received result for $result")
        // Apps may "refuse" to handle an intent and return back to LinkSheet instantly
        // * Amazon does this for Prime links, which results in a new intent being passed to onNewIntent
        // (and subsequently being written to latestNewIntent) and RESULT_CANCELED
        // * Hermit also sends RESULT_CANCELED for some reason, but doesn't provide a new intent first, meaning we can
        // still differentiate between a successful and a non-successful launch using the condition below
        if (result.resultCode == RESULT_OK || viewModel.latestNewIntentFlow.value == null) {
            finish()
        } else {
            showToast(
                textId = R.string.bottom_sheet__event_app_refusal,
                duration = Toast.LENGTH_LONG,
                uiThread = true
            )
        }
    }
    private val launchHandler = LaunchHandler(launcher)

    private val editorLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK || result.data == null) return@registerForActivityResult

        val intent = result.data
            ?.getStringExtra(TextEditorActivity.EXTRA_TEXT)
            ?.toUri()
            ?.let { StandardIntents.createSelfIntent(it) }

        onNewIntent(intent!!)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logger.info("sheet opened")
        // Set to true to so we always have a partial expanded state, otherwise bottom sheet cuts off always/once buttons for small app lists (e.g. one app)
        ComposeMaterial3Flags.isBottomSheetPartiallyExpandedDeterministicEnabled = false
        // Set to true so .show() is always called, otherwise sheet will not properly show up in cases where first
        // frame already shows the app list (due to the processing being either very fast or a proving a cached? result),
        // since the app list is not intrinsically measurable
        ComposeMaterial3Flags.isModalBottomSheetStateRestorationFixEnabled = false

        window.decorView.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            logger.debug("Activity window size: ${view.width}x${view.height}")
        }

        lifecycleScope.launch {
            viewModel.resolveResultFlow
                .flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
                .mapNotNull(viewModel::maybeHandleResult)
                .collectLatest(::handleLaunch)
        }

        lifecycleScope.launch {
            viewModel.warmupAsync()
        }

        setInitialIntent(intent)
        setContent(edgeToEdge = true) {
            AppTheme {
                Wrapper()
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Wrapper() {
        val event by viewModel.events.collectOnIO()
        val interaction by viewModel.interactions.collectOnIO()

        val resolveResult by viewModel.resolveResultFlow.collectAsStateWithLifecycle()
        val currentIntent by viewModel.intentFlow.collectAsStateWithLifecycle()
        val urlTools by viewModel.urlTools.collectAsStateWithLifecycle()
        val showUndoButtonPref by viewModel.showUndoButton.collectAsStateWithLifecycle()
        val undoClearUrls by viewModel.undoClearUrls.collectAsStateWithLifecycle()
        val undoInstagramShareLinkCleaner by viewModel.undoInstagramShareLinkCleaner.collectAsStateWithLifecycle()
        val undoFastForward by viewModel.undoFastForward.collectAsStateWithLifecycle()
        val undoFollowRedirects by viewModel.undoFollowRedirects.collectAsStateWithLifecycle()
        val undoAmp2Html by viewModel.undoAmp2Html.collectAsStateWithLifecycle()
        val undoResolveEmbeds by viewModel.undoResolveEmbeds.collectAsStateWithLifecycle()
        val undoLibRedirect by viewModel.undoLibRedirect.collectAsStateWithLifecycle()

        LaunchedEffect(
            resolveResult,
            showUndoButtonPref,
            undoClearUrls,
            undoInstagramShareLinkCleaner,
            undoFastForward,
            undoFollowRedirects,
            undoAmp2Html,
            undoResolveEmbeds,
            undoLibRedirect,
        ) {
            updateUrlTools(
                state = resolveResult,
                masterEnabled = showUndoButtonPref,
                switches = UrlUndoPolicy.UndoSwitches(
                    clearUrls = undoClearUrls,
                    instagramShareLinkCleaner = undoInstagramShareLinkCleaner,
                    fastForward = undoFastForward,
                    followRedirects = undoFollowRedirects,
                    amp2Html = undoAmp2Html,
                    resolveEmbeds = undoResolveEmbeds,
                    libRedirect = undoLibRedirect,
                ),
            )
        }

        val coroutineScope = rememberCoroutineScope()
        val sheetState = rememberM3FixModalBottomSheetState()
//        val sheetState = rememberModalBottomSheetState(
////            confirmValueChange = {
////                if(it == SheetValue.Hidden) true else true
////            }
//        )

        val sheetContentType = resolveResult::class
        LaunchedEffect(key1 = sheetContentType) {
            val expand = resolveResult != BottomSheetState.Pending
            logger.debug("Resolve result: ${resolveResult.safeLogDescription()}, will expand=$expand")
            if (expand) {
                // Need to do this in a separate effect as otherwise the preview image seems to mess up the layout-ing
                if (viewModel.expandFully.value) {
                    sheetState.expand()
                } else {
                    sheetState.partialExpand()
                }
            }
        }

        // A metadata update (preview, download check) can make the sheet taller after it has
        // settled. Re-apply the target anchor so the sheet follows the new height instead of
        // staying at the old offset with the app list below the screen.
        LaunchedEffect(resolveResult) {
            if (resolveResult !is BottomSheetState.Default) return@LaunchedEffect
            when {
                viewModel.expandFully.value && sheetState.state.currentValue != SheetValue.Hidden ->
                    sheetState.expand()
                sheetState.state.currentValue == SheetValue.PartiallyExpanded ->
                    sheetState.partialExpand()
            }
        }

        LaunchedEffect(key1 = interaction) {
            logger.debug("Interaction=$interaction, isClear=${interaction == ResolverInteraction.Clear}, " +
                        "isInitialized=${interaction == ResolverInteraction.Initialized}"
            )
            if (resolveResult == BottomSheetState.Pending && interaction != ResolverInteraction.Initialized) {
                // Request resize on interaction change to accommodate interaction UI
                sheetState.expand()
            }
        }

        LaunchedEffect(key1 = event) {
            logger.debug("Latest event: $event")
        }

        val controller = remember {
            DefaultBottomSheetStateController(
                editorLauncher = editorLauncher,
                dispatch = { interaction ->
                    logger.debug("Received interaction $interaction")
                    handleInteraction(
                        interaction = interaction,
                        resolveResult = resolveResult,
                        isExpanded = sheetState.isExpanded(),
                        expandSheet = {
                            coroutineScope.launch { sheetState.expand() }
                        },
                        hideSheet = {
                            coroutineScope.launch { sheetState.hide() }
                        }
                    )
                },
            )
        }

        val themeAmoled by viewModel.themeAmoled.collectAsStateWithLifecycle()
        val interceptAccidentalTaps by viewModel.interceptAccidentalTaps.collectAsStateWithLifecycle()
        val closeOnBackPress by viewModel.closeOnBackPress.collectAsStateWithLifecycle()
        val bottomSheetLog by LocalUiDebug.current.bottomSheetLog.collectAsStateWithLifecycle()
        val debug by LocalUiDebug.current.drawBorders.collectAsStateWithLifecycle()
        M3FixModalBottomSheet(
            contentModifier = Modifier
                .interceptTaps(sheetState, interceptAccidentalTaps)
                .debugBorder(debug, 1.dp, Color.Red)
                .thenIf(bottomSheetLog) { modifier ->
                    modifier.onPlaced {
                        logger.debug("Bottom sheet placed; size=${it.size}, parent coords=${it.parentCoordinates?.size}")
                    }
                },
            debug = debug,
            // TODO: Replace with pref
            isBlackTheme = themeAmoled,
            closeOnBackPress = closeOnBackPress,
            sheetState = sheetState,
            shape = RoundedCornerShape(
                topStart = 22.0.dp,
                topEnd = 22.0.dp,
                bottomEnd = 0.0.dp,
                bottomStart = 0.0.dp
            ),
            hide = {
                finish()
            },
            sheetContent = { modifier ->
                if (bottomSheetLog) {
                    SideEffect {
                        logger.debug("Sheet content for result=${resolveResult.safeLogDescription()}, event=$event, interaction=$interaction")
                    }
                }
                SheetContent(
                    state = resolveResult,
                    modifier = modifier,
                    event = event,
                    interaction = interaction,
                    controller = controller,
                    urlTools = urlTools,
                    onUndoClean = { undoUrlTools() },
                    onEditUrl = { url -> editUrl(url) }
                )
            }
        )
    }

    @Composable
    private fun SheetContent(
        state: BottomSheetState,
        modifier: Modifier,
        event: ResolveEvent,
        interaction: ResolverInteraction,
        controller: BottomSheetStateController,
        urlTools: UrlTools,
        onUndoClean: () -> Unit,
        onEditUrl: (String) -> Unit,
    ) {
        when (state) {
            is BottomSheetState.Pending -> {
                LoadingIndicatorWrapper(
                    modifier = modifier,
                    event = event,
                    interaction = interaction,
                )
            }

            is BottomSheetState.Default -> {
                val enableIgnoreLibRedirectButton by viewModel.enableIgnoreLibRedirectButton.collectAsStateWithLifecycle()
                val bottomSheetProfileSwitcher by viewModel.bottomSheetProfileSwitcher.collectAsStateWithLifecycle()
                val bottomSheetNativeLabel by viewModel.bottomSheetNativeLabel.collectAsStateWithLifecycle()
                val gridLayout by viewModel.gridLayout.collectAsStateWithLifecycle()
                val showOpenWithHeader by viewModel.showOpenWithHeader.collectAsStateWithLifecycle()
                val enableActionBar by viewModel.enableActionBar.collectAsStateWithLifecycle()
                val hideBottomSheetChoiceButtons by viewModel.hideBottomSheetChoiceButtons.collectAsStateWithLifecycle()
                val alwaysShowPackageName by viewModel.alwaysShowPackageName.collectAsStateWithLifecycle()
                val followRedirectsEnabled by viewModel.followRedirectsEnabled.collectAsStateWithLifecycle()
                val followRedirectsMode by viewModel.followRedirectsMode.collectAsStateWithLifecycle()
                val downloaderEnable by viewModel.downloaderEnabled.collectAsStateWithLifecycle()
                val downloaderMode by viewModel.downloaderMode.collectAsStateWithLifecycle()
                val doubleTapUrl by viewModel.doubleTapUrl.collectAsStateWithLifecycle()
                val enableOpenExternallyButton by viewModel.enableOpenExternallyButton.collectAsStateWithLifecycle()
                val showCopyLabel by viewModel.showCopyLabel.collectAsStateWithLifecycle()
                val showShareLabel by viewModel.showShareLabel.collectAsStateWithLifecycle()
                val showDownloadLabel by viewModel.showDownloadLabel.collectAsStateWithLifecycle()
                val showUndoLabel by viewModel.showUndoLabel.collectAsStateWithLifecycle()
                val showIgnoreLibRedirectLabel by viewModel.showIgnoreLibRedirectLabel.collectAsStateWithLifecycle()
                val showManualRedirectLabel by viewModel.showManualRedirectLabel.collectAsStateWithLifecycle()
                val showOpenExternallyLabel by viewModel.showOpenExternallyLabel.collectAsStateWithLifecycle()
                val showProfileLabel by viewModel.showProfileLabel.collectAsStateWithLifecycle()

                BottomSheetApps(
                    modifier = modifier,
                    state = state,
                    imageLoader = viewModel.imageLoader,
                    enableDownloader = downloaderEnable,
                    enableIgnoreLibRedirectButton = enableIgnoreLibRedirectButton,
                    enableOpenExternallyButton = enableOpenExternallyButton,
                    profiles = if (bottomSheetProfileSwitcher) viewModel.profileSwitcher.getProfiles() else null,
                    enableManualRedirect = followRedirectsEnabled && followRedirectsMode == FollowRedirectsMode.Manual,
                    enableManualDownload = downloaderEnable && downloaderMode == DownloaderMode.Manual,
                    bottomSheetNativeLabel = bottomSheetNativeLabel,
                    gridLayout = gridLayout,
                    showOpenWithHeader = showOpenWithHeader,
                    appListSelectedIdx = viewModel.appListSelectedIdx.intValue,
                    controller = controller,
                    showPackage = alwaysShowPackageName,
                    enableActionBar = enableActionBar,
                    hideBottomSheetChoiceButtons = hideBottomSheetChoiceButtons,
                    urlCardDoubleTap = doubleTapUrl,
                    urlTools = urlTools,
                    onUndoClean = onUndoClean,
                    onEditUrl = onEditUrl,
                    actionBarLabels = ActionBarLabels(
                        copy = showCopyLabel,
                        share = showShareLabel,
                        download = showDownloadLabel,
                        undo = showUndoLabel,
                        ignoreLibRedirect = showIgnoreLibRedirectLabel,
                        manualRedirect = showManualRedirectLabel,
                        openExternally = showOpenExternallyLabel,
                        profile = showProfileLabel,
                    )
                )
            }

            is BottomSheetState.DownloadPicker -> {
                DownloadPickerSheet(
                    modifier = modifier,
                    state = state,
                    onSelect = { manager ->
                        controller.dispatch(
                            StartDownloadWithManagerInteraction(
                                url = state.uri,
                                downloadable = state.downloadable,
                                manager = manager,
                            )
                        )
                    },
                )
            }

            is BottomSheetState.IntentParseFailed -> {
                FailureSheetContentWrapper(
                    modifier = modifier,
                    exception = state.result.exception,
                    onShareClick = {},
                    onCopyClick = {},
                    onSearchClick = { data -> searchOnWeb(data) },
                    onRetryClick = { data -> retryParsing(data) }
                )
            }


            is BottomSheetState.ResolveUrlFailed, is BottomSheetState.UrlModificationFailed -> {}
            is BottomSheetState.WebSearch -> {}
            BottomSheetState.NoScenarioFound -> {}
            else -> {}
        }
    }

    private fun handleInteraction(
        interaction: BottomSheetInteraction,
        resolveResult: BottomSheetState,
        isExpanded: Boolean,
        expandSheet: () -> Unit,
        hideSheet: () -> Job
    ) {
        when (interaction) {
            is AppInteraction -> {
                lifecycleScope.launch {
                    if (interaction.info == null) {
                        showToast(R.string.something_went_wrong, Toast.LENGTH_SHORT)
                    } else {
                        (resolveResult as? BottomSheetState.Default)
                            ?.let { viewModel.handle(this@BottomSheetActivity, it, interaction, isExpanded, expandSheet) }
                            ?.let { handleLaunch(it) }
                    }
                }
            }

            is SwitchProfileInteraction -> {
                hideAndFinish(hideSheet)
                viewModel.profileSwitcher.switchTo<BottomSheetActivity>(interaction.crossProfile, interaction.url, this)
            }

            is ManualRedirectInteraction -> {
                val intent = StandardIntents.createSelfIntent(
                    uri = interaction.uri.toUri(),
                    extras = Bundle().apply {
                        putBoolean(ImprovedIntentResolver.IntentKeyResolveRedirects, true)
                    }
                )
                onNewIntent(intent)
            }

            is ManualDownloadInteraction -> {
                val intent = StandardIntents.createSelfIntent(
                    uri = interaction.uri.toUri(),
                    extras = Bundle().apply {
                        putBoolean(ImprovedIntentResolver.IntentKeyDownloader, true)
                    }
                )
                onNewIntent(intent)
            }

            is IgnoreLibRedirectInteraction -> {
                val intent = StandardIntents.createSelfIntent(
                    uri = interaction.result.originalUri,
                    extras = Bundle().apply {
                        putBoolean(LibRedirectDefault.IgnoreIntentKey, true)
                    }
                )
                onNewIntent(intent)
            }

            is OpenExternallyInteraction -> {
                val selfIntent = viewModel.selfIntentUseCase.buildOpenExternallyIntent(interaction.intent)
                onNewIntent(selfIntent)
            }

            is CopyUrlInteraction -> {
                val clipboardLabel = resources.getString(CommonR.string.generic__text_url)
                viewModel.clipboardManager.setText(clipboardLabel, interaction.url)
                if (viewModel.urlCopiedToast()) {
                    lifecycleScope.launch { showToast(R.string.url_copied, Toast.LENGTH_SHORT) }
                }

                if (viewModel.hideAfterCopying()) {
                    hideAndFinish(hideSheet)
                }
            }

            is StartDownloadInteraction -> {
                val pickerState = resolveResult as? BottomSheetState.Default
                if (
                    viewModel.twoStageDownloaderPicker.value &&
                    pickerState != null &&
                    pickerState.downloadManagers.isNotEmpty()
                ) {
                    viewModel.showDownloadPicker(interaction.url, interaction.downloadable)
                } else {
                    viewModel.startDownload(resources, interaction.url, interaction.downloadable)
                    if (viewModel.downloadStartedToast()) {
                        lifecycleScope.launch { showToast(R.string.download_started, Toast.LENGTH_SHORT) }
                    }

                    if (viewModel.hideAfterDownloading()) {
                        hideAndFinish(hideSheet)
                    }
                }
            }

            is StartDownloadWithManagerInteraction -> {
                viewModel.startDownload(
                    resources = resources,
                    uri = interaction.url,
                    downloadable = interaction.downloadable,
                    manager = interaction.manager,
                )

                if (viewModel.downloadStartedToast()) {
                    lifecycleScope.launch { showToast(R.string.download_started, Toast.LENGTH_SHORT) }
                }

                if (viewModel.hideAfterDownloading()) {
                    hideAndFinish(hideSheet)
                }
            }

            is ShareUrlInteraction -> {
                hideAndFinish(hideSheet)
                startActivity(Intent.createChooser(Intents.createShareUriIntent(interaction.url), null))
            }
        }
    }

    private suspend fun showToast(textId: Int, duration: Int = Toast.LENGTH_SHORT) {
        val text = getString(textId)
        withContext(Dispatchers.Main) {
            Toast.makeText(this@BottomSheetActivity, text, duration).show()
        }
    }

    private suspend fun handleLaunch(intent: Launchable) {
        when (intent) {
            is LaunchOtherProfileIntent -> {
                finish()
                viewModel.profileSwitcher.switchTo<BottomSheetActivity>(intent.profile, intent.url, this)
            }
            is LaunchIntent -> {
                val result = launchHandler.start(intent.intent)
                if (result !is LaunchFailure) return

                logLaunchFailure(logger, result)
                val textId = when (result) {
                    is LaunchResult.Illegal -> R.string.bottom_sheet__text_launch_illegal
                    is LaunchResult.NotAllowed -> R.string.bottom_sheet__text_launch_not_allowed
                    is LaunchResult.Other -> R.string.bottom_sheet__text_launch_failure_other
                    is LaunchResult.Unknown -> R.string.bottom_sheet__text_launch_failure_unknown
                    is LaunchResult.NotFound -> R.string.resolve_activity_failure
                }

                showToast(textId)
            }
        }
    }

    private fun searchOnWeb(text: String) {
        val searchUri = "https://www.google.com/search?q=${Uri.encode(text)}".toUri()
        onNewIntent(StandardIntents.createSelfIntent(searchUri))
    }

    private fun retryParsing(text: String) {
        val url = WebURLFinder(text).bestWebURL()
        if (url.isNullOrBlank()) {
            lifecycleScope.launch { showToast(R.string.something_went_wrong, Toast.LENGTH_LONG) }
            return
        }

        val normalized = if (url.contains("://")) url else "https://$url"
        onNewIntent(StandardIntents.createSelfIntent(normalized.toUri()))
    }

    override fun onStop() {
        super.onStop()
        logger.debug("onStop")

        finish()
    }

    override fun onResume() {
        super.onResume()
        logger.debug("onResume")
    }

    override fun onPause() {
        super.onPause()
        logger.debug("onPause")
    }

    fun setInitialIntent(intent: Intent) {
        rememberOpenedIntent(intent)
        viewModel.tryEmitIntent(intent, null)

        resolveIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        logger.debug("onNewIntent: ${intent.safeLogDescription()}")

        rememberOpenedIntent(intent)
        viewModel.tryEmitIntent(null, intent)

        resolveIntent(intent)
    }

    /** Keeps the intent and the url the sheet was opened with, so undo can always go back to them. */
    private fun rememberOpenedIntent(intent: Intent) {
        originalIntent = Intent(intent)
        // A share sheet (ACTION_SEND) carries the link in an extra, not in the data URI.
        openedUrl = IntentParser.getUriFromIntent(
            intent = intent.toSafeIntent(),
            parseTextUrlsToHttps = viewModel.parseTextUrlsToHttps(),
        ).getOrNull()?.toString() ?: intent.data?.toString()
        editedUrl = null
    }

    /**
     * Resolves [intent]. With [skipUrlModifiers] the resolver keeps the url exactly as it is,
     * which is what undo and link editing need: the user asked for exactly this url.
     */
    private fun resolveIntent(intent: Intent, skipUrlModifiers: Boolean = false) {
        val outgoingIntent = if (skipUrlModifiers) {
            Intent(intent).apply {
                putExtra(ImprovedIntentResolver.IntentKeySkipUrlModifiers, true)
            }
        } else {
            intent
        }

        val options = ResolveOptions(referrer, viewModel.getMetaData(this))
        viewModel.resolveAsync(outgoingIntent.toSafeIntent(), options)
    }

    /** Goes back to the url the sheet was opened with, before any URL modifier and before any edit. */
    private fun undoUrlTools() {
        val source = originalIntent ?: return
        editedUrl = null
        resolveIntent(source, skipUrlModifiers = true)
    }

    private fun editUrl(url: String) {
        val source = originalIntent ?: return
        if (url == openedUrl) return

        editedUrl = url
        val editedIntent = Intent(source).apply { data = url.toUri() }
        resolveIntent(editedIntent, skipUrlModifiers = true)
    }

    /**
     * Manual edits always offer undo. Automatic URL changes offer it only when the master switch
     * and at least one changed feature's undo switch are enabled.
     */
    private fun updateUrlTools(
        state: BottomSheetState,
        masterEnabled: Boolean,
        switches: UrlUndoPolicy.UndoSwitches,
    ) {
        val result = (state as? BottomSheetState.Default)?.result
        val shownUrl = result?.uri?.toString()
        val edited = editedUrl != null
        val changed = openedUrl != null && shownUrl != null && shownUrl != openedUrl

        viewModel.setUrlTools(
            UrlTools(
                cleaned = changed,
                edited = edited,
                showUndo = UrlUndoPolicy.shouldShowUndo(
                    edited = edited,
                    urlChanged = changed,
                    masterEnabled = masterEnabled,
                    changedFeatures = result?.changedUrlFeatures ?: emptySet(),
                    switches = switches,
                ),
            )
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (!viewModel.noBottomSheetStateSave.value) {
            super.onSaveInstanceState(outState)
        }
    }
}
