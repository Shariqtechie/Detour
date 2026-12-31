package fe.linksheet.module.resolver

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.compose.runtime.Stable
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.app.core.PackageIntentHandler
import app.linksheet.feature.app.core.PackageLauncherService
import app.linksheet.feature.app.core.labelSorted
import app.linksheet.feature.browser.core.PrivateBrowsingService
import app.linksheet.feature.clearurls.core.ClearUrlsProviderLoader
import app.linksheet.feature.downloader.core.DownloadCheckResult
import app.linksheet.feature.downloader.core.Downloader
import app.linksheet.feature.downloader.core.DownloaderMode
import app.linksheet.feature.downloader.core.isDownloadable
import app.linksheet.feature.engine.core.resolver.InstagramShareLinkResolver
import app.linksheet.feature.engine.core.step.EngineStepId
import app.linksheet.feature.engine.database.entity.ResolveType
import app.linksheet.feature.libredirect.LibRedirectResolver
import app.linksheet.feature.libredirect.LibRedirectResult
import app.linksheet.feature.libredirect.database.entity.LibRedirectDefault
import app.linksheet.mozilla.components.support.utils.SafeIntent
import app.linksheet.util.SuspendingLazy
import fe.clearurlskt.ClearUrlSettings
import fe.clearurlskt.ClearUrls
import fe.composekit.core.AndroidAppPackage
import fe.composekit.core.AndroidPackageUri
import fe.composekit.core.Scheme
import fe.composekit.lifecycle.network.core.NetworkStateService
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.embed.resolve.EmbedResolver
import fe.embed.resolve.loader.BundledEmbedResolveConfigLoader
import fe.fastforwardkt.FastForward
import fe.linksheet.extension.std.toStdUrl
import fe.linksheet.module.database.entity.PreferredApp
import fe.linksheet.module.repository.AppSelectionHistoryRepository
import fe.linksheet.module.repository.PreferredAppRepository
import fe.linksheet.module.resolver.domainrule.RuleFallback
import fe.linksheet.module.resolver.domainrule.RuleFallback.DownloadState
import fe.linksheet.module.resolver.module.IntentResolverSettings
import fe.linksheet.module.resolver.urlresolver.base.ResolvePredicate
import fe.linksheet.module.resolver.urlresolver.base.UrlResolver
import fe.linksheet.module.resolver.util.AppSorter
import fe.linksheet.module.resolver.util.CustomTabHandler
import fe.linksheet.module.resolver.util.DomainRuleResult
import fe.linksheet.module.resolver.util.IntentSanitizer
import fe.linksheet.module.resolver.util.domainRuleCandidates
import fe.linksheet.module.resolver.util.domainRulePreferredApp
import fe.linksheet.module.resolver.util.filterHiddenApps
import fe.linksheet.module.resolver.util.knownSourcePackage
import fe.linksheet.module.resolver.util.reInjectRuleTarget
import fe.linksheet.util.intent.cloneIntent
import fe.linksheet.util.privacy.InstagramShareTokenPolicy
import fe.linksheet.util.intent.parser.IntentParser
import fe.linksheet.util.intent.parser.UriException
import fe.linksheet.util.intent.parser.UriParseException
import fe.std.result.getOrNull
import fe.std.result.isFailure
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import me.saket.unfurl.UnfurlResult
import me.saket.unfurl.Unfurler
import java.util.concurrent.atomic.AtomicReference

@Stable
class ImprovedIntentResolver(
    val context: Context,
    private val clearUrlsProviderLoader: ClearUrlsProviderLoader,
    private val appSelectionHistoryRepository: AppSelectionHistoryRepository,
    private val preferredAppRepository: PreferredAppRepository,
    private val appInfoCreator: AppInfoCreator,
    private val packageIntentHandler: PackageIntentHandler,
    private val packageLauncherService: PackageLauncherService,
    private val appSorter: AppSorter,
    private val downloader: Downloader,
    private val urlResolver: UrlResolver,
    private val browserHandler: ImprovedBrowserHandler,
    private val inAppBrowserHandler: InAppBrowserHandler,
    private val libRedirectResolver: LibRedirectResolver,
    private val unfurler: Unfurler,
    private val networkStateService: NetworkStateService,
    private val privateBrowsingService: PrivateBrowsingService,
    private val instagramShareLinkResolver: InstagramShareLinkResolver,
    private val settings: IntentResolverSettings,
) : IntentResolver {
    private val logger = Logger("ImprovedIntentResolver")
    private val browserSettings = settings.browserSettings
    private val previewSettings = settings.previewSettings
    private val downloaderSettings = settings.downloaderSettings
    private val libRedirectSettings = settings.libRedirectSettings
    private val amp2HtmlSettings = settings.amp2HtmlSettings
    private val followRedirectsSettings = settings.followRedirectsSettings

    /** The package of Detour itself, which is never the source app of a link. */
    private val selfPackage = context.packageName

    private val _events = MutableStateFlow(value = ResolveEvent.Idle)
    override val events = _events.asStateFlow()

    private val _interactions =
        MutableStateFlow<ResolverInteraction>(value = ResolverInteraction.Idle)
    override val interactions = _interactions.asStateFlow()

    private val metadataScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _metadataUpdates =
        MutableSharedFlow<IntentResolveResult.Default>(extraBufferCapacity = 1)
    override val metadataUpdates = _metadataUpdates.asSharedFlow()

    private fun emitEvent(event: ResolveEvent) {
        _events.tryEmit(event)
        logger.debug { event.toString() }
    }

    private fun emitEventIf(predicate: Boolean, event: ResolveEvent) {
        if (!predicate) return
        emitEvent(event)
    }

    private fun emitInteraction(interaction: ResolverInteraction) {
        _interactions.tryEmit(interaction)
        logger.debug { "Emitted interaction $interaction" }
    }

    private fun clearInteraction() = emitInteraction(ResolverInteraction.Clear)

    private fun fail(error: String, result: IntentResolveResult): IntentResolveResult {
        logger.error(error)
        return result
    }

    private suspend fun initState(event: ResolveEvent, interaction: ResolverInteraction) {
        _events.emit(event)
        _interactions.emit(interaction)
    }

//    private val exceptionHandler = CoroutineExceptionHandler { _, exception ->
//
//    }

    override suspend fun resolve(
        intent: SafeIntent,
        options: ResolveOptions
    ): IntentResolveResult = coroutineScope scope@{
        initState(ResolveEvent.Initialized, ResolverInteraction.Initialized)
        val canAccessInternet = networkStateService.isNetworkConnected

        logger.debug { "Referrer=${options.referrer}" }
        val referringPackage = AndroidPackageUri.get(Scheme.AppScheme, options.referrer)
        val isReferrerBrowser =
            privateBrowsingService.isKnownBrowser(referringPackage?.packageName) != null

        val searchIntentResult = tryHandleSearchIntent(intent)
        if (searchIntentResult != null) {
            return@scope searchIntentResult
        }

        val uriResult = IntentParser.getUriFromIntent(intent, settings.parseTextUrlsToHttps())

        if (uriResult.isFailure()) {
            logger.error("Failed to parse intent ${intent.action}")
            return@scope IntentResolveResult.IntentParseFailed(uriResult.exception as UriException)
        }

        var uri = uriResult.getOrNull()
        if (options.forwardProfile) {
            val stdUrl = uri?.toStdUrl()
                ?: return@scope IntentResolveResult.IntentParseFailed(UriParseException())
            return@scope IntentResolveResult.OtherProfile(stdUrl)
        }

        emitEvent(ResolveEvent.QueryingBrowsers)
        val browsers = packageIntentHandler.findHttpBrowsable(null)
            .filter { it.activityInfo.exported }

        val skipUrlModifiers = intent.getBooleanExtra(IntentKeySkipUrlModifiers, false)
        val resolveEmbeds = !skipUrlModifiers && settings.resolveEmbeds()
        val useClearUrls = !skipUrlModifiers &&
            settings.useClearUrls() &&
            !intent.getBooleanExtra(IntentKeySkipClearUrls, false)
        val clearUrlsSkipUnchanged = settings.clearUrlsSkipUnchanged()
        val useFastForwardRules = !skipUrlModifiers && settings.useFastForwardRules()
        val instagramShareLink = !skipUrlModifiers && settings.instagramShareLinkCleaner()
        val changedUrlFeatures = linkedSetOf<EngineStepId>()

        val shouldRunUriModifiers =
            resolveEmbeds || useClearUrls || useFastForwardRules || instagramShareLink
        if (shouldRunUriModifiers) {
            // TODO: We do an "eager" cache warmup in the activity anyway, do we still need this? Should we add a toggle for eager cache warmup?
            warmup()
        }

        emitEventIf(shouldRunUriModifiers, ResolveEvent.ApplyingLinkModifiers)

        uri = this@ImprovedIntentResolver.runUriModifiers(
            uri = uri,
            resolveEmbeds = resolveEmbeds,
            clearUrl = useClearUrls,
            fastForward = useFastForwardRules,
            instagramShareLink = instagramShareLink,
            skipUnchanged = clearUrlsSkipUnchanged,
            changedFeatures = changedUrlFeatures,
        )

        if (uri == null) {
            return@scope fail(
                error = "Failed to run uri modifiers",
                result = IntentResolveResult.UrlModificationFailed
            )
        }

        var containsSensitiveShareToken = InstagramShareTokenPolicy.containsToken(uri.toString())
        val resolveStatus = ResolveModuleStatus()

        val shouldFollowRedirects = !skipUrlModifiers && shouldFollowRedirects(
            enabled = followRedirectsSettings.followRedirects(),
            mode = followRedirectsSettings.followRedirectsMode(),
            skipBrowser = followRedirectsSettings.followRedirectsSkipBrowser(),
            isReferrerBrowser = isReferrerBrowser,
            hasManualFlag = intent.getBooleanExtra(IntentKeyResolveRedirects, false),
            sensitiveShareToken = containsSensitiveShareToken,
        )

        var resolvedUri: Uri? = uri
        if (shouldFollowRedirects) {
            val redirectsUri = cancelable(ResolveEvent.ResolvingRedirects) {
                runRedirectResolver(
                    resolveModuleStatus = resolveStatus,
                    resolver = urlResolver,
                    uri = resolvedUri,
                    canAccessInternet = canAccessInternet,
                    requestTimeout = settings.requestTimeout(),
                    followRedirects = true,
                    followRedirectsExternalService = followRedirectsSettings.followRedirectsExternalService(),
                    followOnlyKnownTrackers = followRedirectsSettings.followOnlyKnownTrackers(),
                    followRedirectsLocalCache = followRedirectsSettings.followRedirectsLocalCache(),
                    followRedirectsAllowDarknets = followRedirectsSettings.followRedirectsAllowDarknets(),
                    followRedirectsAllowLocalNetwork = followRedirectsSettings.followRedirectsAllowLocalNetwork(),
                    followRedirectsAggressive = followRedirectsSettings.followRedirectsAggressive()
                )
            }
            if (redirectsUri != null) {
                if (redirectsUri != resolvedUri) {
                    changedUrlFeatures += EngineStepId.FollowRedirects
                }
                resolvedUri = redirectsUri
            }
        }

        containsSensitiveShareToken = InstagramShareTokenPolicy.containsToken(
            resolvedUri?.toString().orEmpty()
        )
        val amp2Html = !skipUrlModifiers && !containsSensitiveShareToken &&
            amp2HtmlSettings.enableAmp2Html()
        val skipAmp2Html = amp2HtmlSettings.amp2HtmlSkipBrowser() && isReferrerBrowser
        if (amp2Html && !skipAmp2Html) {
            val amp2HtmlUri = cancelable(ResolveEvent.RunningAmp2Html) {
                runAmp2HtmlResolver(
                    resolveModuleStatus = resolveStatus,
                    resolver = urlResolver,
                    uri = resolvedUri,
                    canAccessInternet = canAccessInternet,
                    requestTimeout = settings.requestTimeout(),
                    enableAmp2Html = true,
                    amp2HtmlAllowDarknets = amp2HtmlSettings.amp2HtmlAllowDarknets(),
                    amp2HtmlAllowLocalNetwork = amp2HtmlSettings.amp2HtmlAllowLocalNetwork(),
                    amp2HtmlExternalService = amp2HtmlSettings.amp2HtmlExternalService(),
                    amp2HtmlLocalCache = amp2HtmlSettings.amp2HtmlLocalCache()
                )
            }
            if (amp2HtmlUri != null) {
                if (amp2HtmlUri != resolvedUri) {
                    changedUrlFeatures += EngineStepId.Amp2Html
                }
                resolvedUri = amp2HtmlUri
            }
        }

        if (resolvedUri == null) {
            return@scope fail("Failed to run resolvers", IntentResolveResult.ResolveUrlFailed)
        }

        emitEventIf(shouldRunUriModifiers, ResolveEvent.ApplyingLinkModifiers)

        // The Instagram share link resolver already ran in the first pass. Running it again
        // would add a second network wait when the first attempt failed or timed out.
        uri = this@ImprovedIntentResolver.runUriModifiers(
            uri = resolvedUri,
            resolveEmbeds = resolveEmbeds,
            clearUrl = useClearUrls,
            fastForward = useFastForwardRules,
            instagramShareLink = false,
            skipUnchanged = clearUrlsSkipUnchanged,
            changedFeatures = changedUrlFeatures,
        )

        if (uri == null) {
            return@scope fail(
                "Failed to run uri modifiers",
                IntentResolveResult.UrlModificationFailed
            )
        }

        containsSensitiveShareToken = InstagramShareTokenPolicy.containsToken(uri.toString())
        val enableLibRedirect = !skipUrlModifiers && !containsSensitiveShareToken &&
            libRedirectSettings.enableLibRedirect()
        emitEventIf(enableLibRedirect, ResolveEvent.CheckingLibRedirect)

        val libRedirectResult = tryRunLibRedirect(
            resolver = libRedirectResolver,
            enabled = enableLibRedirect,
            intent = intent,
            uri = uri,
            ignoreLibRedirectButton = libRedirectSettings.enableIgnoreLibRedirectButton(),
            jsEngine = libRedirectSettings.libRedirectJsEngine()
        )

        if (libRedirectResult is LibRedirectResult.Redirected) {
            if (libRedirectResult.redirectedUri != uri) {
                changedUrlFeatures += EngineStepId.LibRedirect
            }
            uri = libRedirectResult.redirectedUri
        }

        containsSensitiveShareToken = InstagramShareTokenPolicy.containsToken(uri.toString())

        val allowCustomTab = inAppBrowserHandler.shouldAllowCustomTab(
            referrer = referringPackage,
            inAppBrowserMode = browserSettings.inAppBrowserSettings()
        )
        val (customTab, dropExtras) = CustomTabHandler.getInfo(intent, allowCustomTab)
        val newIntent = IntentSanitizer.sanitize(intent, Intent.ACTION_VIEW, uri, dropExtras)

        emitEvent(ResolveEvent.LoadingPreferredApps)
        val app = queryPreferredApp(
            repository = preferredAppRepository,
            packageLauncherService = packageLauncherService,
            uri = uri
        )
        val lastUsedApps = queryAppSelectionHistory(
            repository = appSelectionHistoryRepository,
            packageLauncherService = packageLauncherService,
            uri = uri
        )
        var resolveList = packageIntentHandler.findHandlers(uri, referringPackage?.packageName)
            .filter { it.activityInfo.exported }
        resolveList = maybeFilterReferrer(
            resolveList = resolveList,
            referringPackage = referringPackage,
            hideReferringApp = settings.bottomSheetSettings.hideReferringApp()
        )

        emitEvent(ResolveEvent.CheckingBrowsers)
        val browserModeConfigHelper = IntentResolverCommon.createBrowserModeConfig(browserSettings, customTab)
        val autoLaunchSingleBrowser = browserSettings.autoLaunchSingleBrowser()
        val appList = browserHandler.filterBrowsers(
            browserModeConfigHelper,
            autoLaunchSingleBrowser,
            browsers,
            resolveList
        )

        emitEvent(ResolveEvent.SortingApps)
        // The browsers are not in the handler list (they declare every host), so they have to be
        // added for the rules: a browser can be a rule target or the fallback browser.
        val ruleCandidates = domainRuleCandidates(resolveList, browsers)
        // An exact "Always" choice is stronger than any rule, so the rules are not consulted at all.
        val ruleResult = if (app == null) {
            domainRulePreferredApp(
                scheme = uri.scheme,
                host = uri.host,
                sourcePackage = knownSourcePackage(referringPackage?.packageName, selfPackage),
                candidates = ruleCandidates,
                rules = settings.preferredAppSettings.domainRules(),
                targets = settings.preferredAppSettings.ruleTargets(),
                fallbackBrowser = settings.preferredAppSettings.fallbackBrowser(),
            )
        } else {
            DomainRuleResult.notConsulted()
        }
        logger.debug("Domain rule matched: ${ruleResult.hasMatchedRule}")
        val preferredApp = app ?: ruleResult.preferredApp
        val appListWithRule = appList.reInjectRuleTarget(
            resolveInfo = ruleResult.resolveInfo,
            browserCandidates = browsers,
        )
        val [sortedApps, filtered] = appSorter.sort(
            appListWithRule,
            preferredApp,
            lastUsedApps,
            returnLastChosen = !settings.bottomSheetSettings.dontShowFilteredItem()
        )
        val sorted = filterHiddenApps(
            apps = sortedApps,
            hiddenPackages = settings.bottomSheetSettings.hiddenPackages(),
            preferredPackageName = preferredApp?.pkg,
        )

        val isRegularPreferredApp = preferredApp?.alwaysPreferred == true && filtered != null

        val shouldRunDownloader = shouldRunDownloader(
            enabled = downloaderSettings.enableDownloader(),
            mode = downloaderSettings.downloaderMode(),
            isRegularPreferredApp = isRegularPreferredApp,
            hasManualFlag = intent.getBooleanExtra(IntentKeyDownloader, false),
            sensitiveShareToken = containsSensitiveShareToken,
        )

        val shouldRunPreviewUrl = shouldRunPreviewUrl(
            enabled = previewSettings.previewUrl(),
            previewUrlSkipBrowser = previewSettings.previewUrlSkipBrowser(),
            isReferrerBrowser = isReferrerBrowser,
            isRegularPreferredApp = isRegularPreferredApp,
            sensitiveShareToken = containsSensitiveShareToken,
        )

        // A link which was checked a moment ago is answered from the cache, so
        // the sheet shows the download button right away instead of waiting.
        val cachedDownloadable = if (shouldRunDownloader) {
            runCatching {
                uri?.toStdUrl()?.let { downloader.cachedDownloadCheck(it) }
            }.getOrNull()
        } else null

        // The bypass of the sheet is decided once, right here. A later metadata update only
        // refreshes the download button and the preview of a sheet which is already visible, so
        // it can never launch anything over a sheet the user already sees.
        val fallbackPackage = settings.preferredAppSettings.fallbackBrowser()
        val viablePackages = ruleCandidates.mapNotNull { it.activityInfo?.packageName }.toSet()
        val bypassTarget = if (RuleFallback.shouldBypassSheet(
                enabled = settings.preferredAppSettings.bypassSheetForUnruled(),
                fallbackPackage = fallbackPackage,
                scheme = uri.scheme,
                sourcePackage = knownSourcePackage(referringPackage?.packageName, selfPackage),
                hasAlways = app != null,
                hasMatchedRule = ruleResult.hasMatchedRule,
                downloadState = when {
                    !shouldRunDownloader -> DownloadState.FinishedNotDownloadable
                    cachedDownloadable == null -> DownloadState.Pending
                    cachedDownloadable.isDownloadable() -> DownloadState.FinishedDownloadable
                    else -> DownloadState.FinishedNotDownloadable
                },
                viablePackages = viablePackages,
            )
        ) {
            ruleCandidates.firstOrNull { it.activityInfo?.packageName == fallbackPackage }
                ?.let { appInfoCreator.toActivityAppInfo(it, null) }
        } else null

        // The bypass replaces the app the sheet would open, so every result of this resolve - the
        // first one and the metadata updates which follow - carries the same app. A result built
        // from the values of before the bypass would show the ordinary app list again and would
        // cancel the auto launch of the fallback browser.
        val bypassRegularPreferredApp = bypassTarget != null || isRegularPreferredApp
        val bypassPreferredItem = bypassTarget ?: filtered

        fun result(
            downloadable: DownloadCheckResult?,
            unfurl: UnfurlResult?,
            // The bypass of the sheet launches the fallback browser instead of the app of a rule,
            // so the result can carry another preferred app.
            regularPreferredApp: Boolean = bypassRegularPreferredApp,
            preferredItem: ActivityAppInfo? = bypassPreferredItem,
        ) = IntentResolveResult.Default(
            intent = newIntent,
            uri = uri,
            referrer = options.referrer,
            unfurlResult = unfurl,
            referringPackageName = referringPackage?.packageName,
            resolved = sorted,
            filteredItem = preferredItem,
            isRegularPreferredApp = regularPreferredApp,
            hasSingleMatchingOption = appList.isSingleOption || appList.noBrowsersOnlySingleApp,
            resolveModuleStatus = resolveStatus,
            libRedirectResult = libRedirectResult,
            downloadable = downloadable,
            // The download button only shows up once the check is done; until
            // then the sheet says that the check is still running.
            isDownloadCheckRunning = shouldRunDownloader && downloadable == null,
            customTab = customTab,
            changedUrlFeatures = changedUrlFeatures.toSet(),
        )

        val baseResult = result(downloadable = cachedDownloadable, unfurl = null)

        // Download checks and previews need network roundtrips; the app choices
        // are usable before they finish, so they are merged in afterwards.
        if (shouldRunDownloader || shouldRunPreviewUrl) {
            metadataScope.launch {
                val download = if (shouldRunDownloader && cachedDownloadable == null) {
                    async {
                        runCatching {
                            checkDownloadable(
                                downloader = downloader,
                                uri = uri,
                                checkUrlMimeType = downloaderSettings.downloaderCheckUrlMimeType(),
                                requestTimeout = settings.requestTimeout()
                            )
                        }.getOrElse {
                            logger.error("Download check failed", it)
                            DownloadCheckResult.NonDownloadable
                        }
                    }
                } else null
                val preview = async {
                    if (shouldRunPreviewUrl) {
                        runCatching { tryUnfurl(uri = uri) }.getOrElse {
                            logger.error("Preview fetch failed", it)
                            null
                        }
                    } else null
                }

                // Publish each result as soon as it is ready: a slow preview
                // must not hold back the download button.
                val downloadable = AtomicReference<DownloadCheckResult?>(cachedDownloadable)
                val unfurl = AtomicReference<UnfurlResult?>(null)

                download?.let { deferred ->
                    launch {
                        downloadable.set(deferred.await())
                        _metadataUpdates.emit(
                            baseResult.withMetadata(
                                downloadable = downloadable.get(),
                                unfurlResult = unfurl.get(),
                                isDownloadCheckRunning = shouldRunDownloader && downloadable.get() == null,
                            )
                        )
                    }
                }

                launch {
                    unfurl.set(preview.await())
                    _metadataUpdates.emit(
                        baseResult.withMetadata(
                            downloadable = downloadable.get(),
                            unfurlResult = unfurl.get(),
                            isDownloadCheckRunning = shouldRunDownloader && downloadable.get() == null,
                        )
                    )
                }
            }
        }

        return@scope baseResult
    }

    private fun maybeFilterReferrer(
        resolveList: List<ResolveInfo>,
        referringPackage: AndroidAppPackage?,
        hideReferringApp: Boolean
    ): List<ResolveInfo> {
        if (hideReferringApp && referringPackage != null) {
            return resolveList.filter { it.activityInfo.packageName != referringPackage.packageName }
        }

        return resolveList
    }

    private suspend fun <R> CoroutineScope.cancelable(
        event: ResolveEvent,
        block: suspend () -> R
    ): R? {
        emitEvent(event)
        val deferred = async { block() }

        val cancelable = ResolverInteraction.Cancelable(event) {
            logger.debug { "Cancelling $deferred" }
            deferred.cancel()
        }

        emitInteraction(cancelable)

        var result: R? = null
        try {
            result = deferred.await()
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
        }

        clearInteraction()
        return result
    }

    private suspend fun queryAppSelectionHistory(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        repository: AppSelectionHistoryRepository,
        packageLauncherService: PackageLauncherService,
        uri: Uri?,
    ): Map<String, Long> = withContext(dispatcher) {
        val lastUsedApps = repository.getLastUsedForHostGroupedByPackage(uri)
            ?: return@withContext emptyMap()

        val [result, delete] = packageLauncherService.hasLauncher(lastUsedApps.keys)
        if (delete.isNotEmpty()) repository.delete(delete)

        lastUsedApps.filter { it.key in result }.toMap()
    }

    private suspend fun queryPreferredApp(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        repository: PreferredAppRepository,
        packageLauncherService: PackageLauncherService,
        uri: Uri?,
    ): PreferredApp? = withContext(dispatcher) {
        val app = repository.getByHost(uri)
        val resolveInfo = packageLauncherService.getLauncherOrNull(app?.pkg)
        if (app != null && resolveInfo == null) {
            repository.delete(app)
            return@withContext null
        }

        app
    }

    private fun tryHandleSearchIntent(intent: SafeIntent): IntentResolveResult.WebSearch? {
        if (intent.action != Intent.ACTION_WEB_SEARCH) return null
        val query = IntentParser.parseSearchIntent(intent) ?: return null
        val newIntent = intent.unsafe
            .cloneIntent(Intent.ACTION_WEB_SEARCH, null, true)
            .putExtra(SearchManager.QUERY, query)

        val resolvedList = filterHiddenApps(
            apps = packageIntentHandler.findHandlers(newIntent)
                .map { appInfoCreator.toActivityAppInfo(it, null) }
                .labelSorted(),
            hiddenPackages = settings.bottomSheetSettings.hiddenPackages(),
            preferredPackageName = null,
        )

        return IntentResolveResult.WebSearch(query, newIntent, resolvedList)
    }

    private suspend fun tryUnfurl(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
//        enabled: Boolean,
        uri: Uri,
    ): UnfurlResult? = withContext(dispatcher) {
//        if (!enabled) return@withContext null
//        delay(10_000)
        // TODO: Move everything to okhttp
        unfurler.unfurl(uri.toString())
    }

    private suspend fun checkDownloadable(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        downloader: Downloader,
        uri: Uri?,
        checkUrlMimeType: Boolean,
        requestTimeout: Int,
    ): DownloadCheckResult = withContext(dispatcher) {
        val url = uri?.toStdUrl() ?: return@withContext DownloadCheckResult.NonDownloadable

        if (checkUrlMimeType) {
            val result = downloader.checkIsNonHtmlFileEnding(url)
            if (result.isDownloadable()) return@withContext result
        }

        downloader.checkIsDownloadable(url, requestTimeout)
    }

    private suspend fun tryRunLibRedirect(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        resolver: LibRedirectResolver,
        enabled: Boolean,
        intent: SafeIntent,
        uri: Uri,
        ignoreLibRedirectButton: Boolean,
        jsEngine: Boolean,
    ): LibRedirectResult? = withContext(dispatcher) {
        if (!enabled) return@withContext null

        val ignoreLibRedirectExtra = intent.getBooleanExtra(LibRedirectDefault.IgnoreIntentKey, false)
        if (ignoreLibRedirectExtra) {
            intent.extras?.remove(LibRedirectDefault.IgnoreIntentKey)
        }

        if (ignoreLibRedirectExtra && ignoreLibRedirectButton) return@withContext null

        return@withContext resolver.resolve(uri, jsEngine)
    }

    fun <T> CoroutineScope.suspendLazy(initializer: suspend CoroutineScope.() -> T): Deferred<T> {
        return async(start = CoroutineStart.LAZY, block = initializer)
    }

    companion object {
        // TODO: Is this a good idea? Do we leak memory? (=> also check libredirect settings)
        private val embedResolverConfig by lazy {
            BundledEmbedResolveConfigLoader.load().getOrNull()
        }

        const val IntentKeyDownloader = "downloader"
        const val IntentKeyResolveRedirects = "resolve_redirects"
        const val IntentKeySkipClearUrls = "skip_clear_urls"
        const val IntentKeySkipUrlModifiers = "skipUrlModifiers"

        internal fun shouldRunDownloader(
            enabled: Boolean,
            mode: DownloaderMode,
            isRegularPreferredApp: Boolean,
            hasManualFlag: Boolean,
            sensitiveShareToken: Boolean = false,
        ): Boolean {
            if (!enabled) return false
            if (sensitiveShareToken) return false
            if (isRegularPreferredApp) return false
            return when (mode) {
                is DownloaderMode.Auto -> true
                is DownloaderMode.Manual -> hasManualFlag
            }
        }

        internal fun shouldRunPreviewUrl(
            enabled: Boolean,
            previewUrlSkipBrowser: Boolean,
            isReferrerBrowser: Boolean,
            isRegularPreferredApp: Boolean,
            sensitiveShareToken: Boolean = false,
        ): Boolean {
            if (!enabled) return false
            if (sensitiveShareToken) return false
            if (previewUrlSkipBrowser && isReferrerBrowser) return false

            return !isRegularPreferredApp
        }

        internal fun shouldFollowRedirects(
            enabled: Boolean,
            mode: FollowRedirectsMode,
            skipBrowser: Boolean,
            isReferrerBrowser: Boolean,
            hasManualFlag: Boolean,
            sensitiveShareToken: Boolean = false,
        ): Boolean {
            if (!enabled) return false
            if (sensitiveShareToken) return false
            return when (mode) {
                is FollowRedirectsMode.Auto -> !(skipBrowser && isReferrerBrowser)
                is FollowRedirectsMode.Manual -> hasManualFlag
            }
        }
    }
    private val clearUrls = SuspendingLazy {
        val result = clearUrlsProviderLoader.getProviders()
        // TODO: Log this
        if (result.isFailure()) return@SuspendingLazy null
        ClearUrls(result.value)
    }

//    private val clearUrls by lazy { ClearUrls(clearUrlsProviderLoader.getProviders()) }
    private val embedResolver by lazy { embedResolverConfig?.let { EmbedResolver(it) } }

    override suspend fun warmup(): Unit = withContext(Dispatchers.IO) {
        clearUrls.value()
        embedResolverConfig
        libRedirectResolver.warmup()
    }

    private suspend fun runUriModifiers(
        uri: Uri?,
        resolveEmbeds: Boolean,
        clearUrl: Boolean,
        fastForward: Boolean,
        instagramShareLink: Boolean,
        skipUnchanged: Boolean,
        changedFeatures: MutableSet<EngineStepId>,
    ): Uri? {
        if (uri?.host == null || uri.scheme == null) return null
        var url = uri.toString()

        if (resolveEmbeds && embedResolver == null) {
            logger.error("embed-resolve is enabled, but config failed to load, ignoring..")
        }

        runUriModifier(
            condition = resolveEmbeds,
            sensitiveShareToken = InstagramShareTokenPolicy.containsToken(url),
        ) { embedResolver?.resolve(url) }?.let { resolvedUrl ->
            if (resolvedUrl != url) {
                changedFeatures += EngineStepId.Embed
            }
            url = resolvedUrl
        }

        runUriModifier(
            condition = fastForward,
            sensitiveShareToken = InstagramShareTokenPolicy.containsToken(url),
        ) { FastForward.getRuleRedirect(url) }?.let { resolvedUrl ->
            if (resolvedUrl != url) {
                changedFeatures += EngineStepId.FastForward
            }
            url = resolvedUrl
        }

        runUriModifier(
            condition = instagramShareLink,
            sensitiveShareToken = InstagramShareTokenPolicy.containsToken(url),
            allowSensitiveShareToken = true,
        ) {
            instagramShareLinkResolver.resolve(url)
        }?.let { resolvedUrl ->
            if (resolvedUrl != url) {
                changedFeatures += EngineStepId.InstagramShare
            }
            url = resolvedUrl
        }

        if (clearUrl && clearUrls == null) {
            logger.error("ClearURLs is enabled, but rules failed to load, ignoring..")
        }
        runUriModifier(
            condition = clearUrl,
            sensitiveShareToken = InstagramShareTokenPolicy.containsToken(url),
        ) {
            clearUrls.value()?.clearUrl(
                url,
                ClearUrlSettings(skipUnchanged = skipUnchanged)
            )
        }?.let { (resolvedUrl, _) ->
            if (resolvedUrl != url) {
                changedFeatures += EngineStepId.ClearURLs
            }
            url = resolvedUrl
        }

        return runCatching { Uri.parse(url) }.getOrNull()
    }

    private suspend inline fun <R> runUriModifier(
        condition: Boolean,
        sensitiveShareToken: Boolean = false,
        allowSensitiveShareToken: Boolean = false,
        block: suspend () -> R,
    ): R? {
        if (!condition) return null
        if (sensitiveShareToken && !allowSensitiveShareToken) return null
        return try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            if (sensitiveShareToken) {
                logger.error("Uri modification failed for a sensitive Instagram share URL")
            } else {
                logger.error("Uri modification failed", error)
            }
            null
        }
    }

    private suspend fun runRedirectResolver(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        resolveModuleStatus: ResolveModuleStatus,
        resolver: UrlResolver,
        uri: Uri?,
        canAccessInternet: Boolean = true,
        requestTimeout: Int,
        followRedirects: Boolean,
        followRedirectsExternalService: Boolean,
        followOnlyKnownTrackers: Boolean,
        followRedirectsLocalCache: Boolean,
        followRedirectsAllowDarknets: Boolean,
        followRedirectsAllowLocalNetwork: Boolean,
        followRedirectsAggressive: Boolean
    ): Uri? = withContext(dispatcher) {
        logger.debug { "Executing runRedirectResolver on ${Thread.currentThread().name}" }
        currentCoroutineContext().ensureActive()
        resolveModuleStatus.resolveIfEnabled(
            enabled = followRedirects,
            resolveModule = ResolveModule.Redirect,
            uri = uri
        ) { uriToResolve ->
            logger.debug { "Inside redirect func, on ${Thread.currentThread().name}" }

            val resolvePredicate: ResolvePredicate = { uri ->
                (!followRedirectsExternalService && !followOnlyKnownTrackers) || FastForward.isTracker(
                    uri.toString()
                )
            }

            resolver.resolveRedirect(
                uriToResolve,
                followRedirectsLocalCache,
                resolvePredicate,
                followRedirectsAggressive,
                followRedirectsExternalService,
                requestTimeout,
                canAccessInternet,
                followRedirectsAllowDarknets,
                followRedirectsAllowLocalNetwork,
            )
        }
    }

    private suspend fun runAmp2HtmlResolver(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        resolveModuleStatus: ResolveModuleStatus,
        resolver: UrlResolver,
        uri: Uri?,
        canAccessInternet: Boolean = true,
        requestTimeout: Int,
        enableAmp2Html: Boolean,
        amp2HtmlLocalCache: Boolean,
        amp2HtmlExternalService: Boolean,
        amp2HtmlAllowDarknets: Boolean,
        amp2HtmlAllowLocalNetwork: Boolean
    ): Uri? = withContext(dispatcher) {
        logger.debug { "Executing runAmp2HtmlResolver on ${Thread.currentThread().name}" }

        currentCoroutineContext().ensureActive()
        resolveModuleStatus.resolveIfEnabled(
            enabled = enableAmp2Html,
            resolveModule = ResolveModule.Amp2Html,
            uri = uri
        ) { uriToResolve ->
            logger.debug { "Inside amp2html func, on ${Thread.currentThread().name}" }

            resolver.resolve(
                uriToResolve,
                amp2HtmlLocalCache,
                null,
                amp2HtmlExternalService,
                requestTimeout,
                canAccessInternet,
                amp2HtmlAllowDarknets,
                amp2HtmlAllowLocalNetwork,
                ResolveType.Amp2Html
            )
        }
    }
}
