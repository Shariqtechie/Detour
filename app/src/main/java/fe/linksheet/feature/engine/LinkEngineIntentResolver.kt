package fe.linksheet.feature.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.app.core.PackageIntentHandler
import app.linksheet.feature.app.core.PackageLauncherService
import app.linksheet.feature.browser.core.PrivateBrowsingService
import app.linksheet.feature.downloader.core.isDownloadable
import app.linksheet.feature.engine.core.*
import app.linksheet.feature.engine.core.context.DefaultEngineRunContext
import app.linksheet.feature.engine.core.context.IgnoreLibRedirectExtra
import app.linksheet.feature.engine.core.context.SkipFollowRedirectsExtra
import app.linksheet.feature.engine.core.context.SkipUrlModifiersExtra
import app.linksheet.feature.engine.core.context.toExtra
import app.linksheet.feature.engine.core.fetcher.ContextResultId
import app.linksheet.feature.engine.core.fetcher.preview.toUnfurlResult
import app.linksheet.feature.engine.core.fetcher.toFetchResult
import app.linksheet.feature.libredirect.database.entity.LibRedirectDefault
import app.linksheet.mozilla.components.support.utils.SafeIntent
import fe.composekit.core.AndroidAppPackage
import fe.composekit.core.Scheme
import fe.composekit.core.getAndroidAppPackage
import fe.composekit.lifecycle.network.core.NetworkStateService
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.linksheet.extension.std.toAndroidUri
import fe.linksheet.extension.std.toStdUrl
import fe.linksheet.module.database.entity.PreferredApp
import fe.linksheet.module.repository.AppSelectionHistoryRepository
import fe.linksheet.module.repository.PreferredAppRepository
import fe.linksheet.module.resolver.*
import fe.linksheet.module.resolver.ImprovedIntentResolver.Companion.IntentKeyResolveRedirects
import fe.linksheet.module.resolver.domainrule.RuleFallback
import fe.linksheet.module.resolver.domainrule.RuleFallback.DownloadState
import fe.linksheet.module.resolver.module.IntentResolverSettings
import fe.linksheet.module.resolver.util.AppSorter
import fe.linksheet.module.resolver.util.CustomTabHandler
import fe.linksheet.module.resolver.util.CustomTabInfo2
import fe.linksheet.module.resolver.util.DomainRuleResult
import fe.linksheet.module.resolver.util.IntentSanitizer
import fe.linksheet.module.resolver.util.domainRuleCandidates
import fe.linksheet.module.resolver.util.domainRulePreferredApp
import fe.linksheet.module.resolver.util.filterHiddenApps
import fe.linksheet.module.resolver.util.knownSourcePackage
import fe.linksheet.module.resolver.util.reInjectRuleTarget
import fe.linksheet.util.intent.parser.IntentParser
import fe.linksheet.util.intent.parser.UriException
import fe.linksheet.util.intent.parser.UriParseException
import fe.std.result.IResult
import fe.std.result.isFailure
import fe.std.result.unaryPlus
import fe.std.uri.StdUrl
import io.ktor.client.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class LinkEngineIntentResolver(
    val context: Context,
    val client: HttpClient,
    private val appSelectionHistoryRepository: AppSelectionHistoryRepository,
    private val preferredAppRepository: PreferredAppRepository,
    private val packageIntentHandler: PackageIntentHandler,
    private val packageLauncherService: PackageLauncherService,
    private val appInfoCreator: AppInfoCreator,
    private val appSorter: AppSorter,
    private val browserHandler: ImprovedBrowserHandler,
    private val inAppBrowserHandler: InAppBrowserHandler,
    private val networkStateService: NetworkStateService,
    private val selector: ScenarioSelector,
    private val privateBrowsingService: PrivateBrowsingService,
    private val settings: IntentResolverSettings,
) : IntentResolver {
    private val logger = Logger("LinkEngineIntentResolver")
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

    private val _interactions = MutableStateFlow<ResolverInteraction>(value = ResolverInteraction.Idle)
    override val interactions = _interactions.asStateFlow()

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

    private fun parseIntent(intent: SafeIntent): IResult<StdUrl> {
        val uriResult = IntentParser.getUriFromIntent(intent, settings.parseTextUrlsToHttps())
        if (uriResult.isFailure()) {
            logger.error("Failed to parse intent ${intent.action}")
            return +uriResult
        }

        val url = uriResult.value.toStdUrl() ?: return +UriParseException()
        return +url
    }

    override suspend fun resolve(
        intent: SafeIntent,
        options: ResolveOptions
    ): IntentResolveResult = coroutineScope scope@{
        val canAccessInternet = networkStateService.isNetworkConnected
        val urlParseResult = parseIntent(intent)
        if (urlParseResult.isFailure()) {
            return@scope IntentResolveResult.IntentParseFailed(urlParseResult.exception as UriException)
        }

        val startUrl = urlParseResult.value
        val referringPackage = options.referrer?.getAndroidAppPackage(Scheme.Package)
        val knownBrowser = privateBrowsingService.isKnownBrowser(referringPackage?.packageName)
        val isReferrerBrowser = knownBrowser != null

        emitEvent(ResolveEvent.QueryingBrowsers)
        val browsers = packageIntentHandler.findHttpBrowsable(null)

        val shouldFollowRedirects = ImprovedIntentResolver.shouldFollowRedirects(
            enabled = followRedirectsSettings.followRedirects(),
            mode = followRedirectsSettings.followRedirectsMode(),
            skipBrowser = followRedirectsSettings.followRedirectsSkipBrowser(),
            isReferrerBrowser = isReferrerBrowser,
            hasManualFlag = intent.getBooleanExtra(IntentKeyResolveRedirects, false),
        )
        intent.extras?.remove(IntentKeyResolveRedirects)

        val ignoreLibRedirect = checkIntentFlag(
            intent,
            LibRedirectDefault.IgnoreIntentKey,
            libRedirectSettings.enableIgnoreLibRedirectButton()
        )

        val context = DefaultEngineRunContext {
            if (ignoreLibRedirect) {
                add(IgnoreLibRedirectExtra)
            }

            if (intent.getBooleanExtra(ImprovedIntentResolver.IntentKeySkipUrlModifiers, false)) {
                add(SkipUrlModifiersExtra)
            }

            if (!shouldFollowRedirects) {
                add(SkipFollowRedirectsExtra)
            }

            referringPackage?.toExtra()?.let(::add)
            knownBrowser?.toExtra()?.let(::add)
        }

        val input = EngineScenarioInput(startUrl, referringPackage)
        val scenario = selector.findScenario(input)
        logger.info("Found scenario $scenario")
        if (scenario == null) {
            // TODO: What do we do in this situation?
            return@scope IntentResolveResult.NoScenarioFound
        }

        val [_, result] = scenario.run(startUrl, context)
        if (result is IntentEngineResult) {
            return@scope IntentResolveResult.IntentResult(result.intent)
        }

        if (result is ForwardOtherProfileResult) {
            return@scope IntentResolveResult.OtherProfile(result.url)
        }

        val urlResult = result as UrlEngineResult
        val resultUrl = urlResult.url
        val resultUri = resultUrl.toAndroidUri()


        val allowCustomTab = inAppBrowserHandler.shouldAllowCustomTab(
            referrer = referringPackage,
            inAppBrowserMode = browserSettings.inAppBrowserSettings()
        )
        val customTab = CustomTabHandler.getInfo2(intent, allowCustomTab)
        val newIntent = IntentSanitizer.sanitize(
            intent = intent,
            action = Intent.ACTION_VIEW,
            uri = resultUri,
            dropExtras = customTab.dropExtras
        )

        emitEvent(ResolveEvent.LoadingPreferredApps)
        val app = queryPreferredApp(
            repository = preferredAppRepository,
            packageLauncherService = packageLauncherService,
            uri = resultUri
        )

        val lastUsedApps = queryAppSelectionHistory(
            repository = appSelectionHistoryRepository,
            packageLauncherService = packageLauncherService,
            uri = resultUri
        )
        var resolveList = packageIntentHandler.findHandlers(resultUri, referringPackage?.packageName)
        resolveList = maybeFilter(
            resolveList,
            referringPackage,
            settings.bottomSheetSettings.hideReferringApp()
        )

        emitEvent(ResolveEvent.CheckingBrowsers)
        val browserModeConfigHelper = IntentResolverCommon.createBrowserModeConfig(browserSettings, customTab is CustomTabInfo2.Allowed)
        val appList = browserHandler.filterBrowsers(
            config = browserModeConfigHelper,
            autoLaunchSingleBrowser = settings.browserSettings.autoLaunchSingleBrowser(),
            browsers = browsers,
            resolveList = resolveList
        )

        emitEvent(ResolveEvent.SortingApps)
        // The browsers are not in the handler list (they declare every host), so they have to be
        // added for the rules: a browser can be a rule target or the fallback browser.
        val ruleCandidates = domainRuleCandidates(resolveList, browsers)
        // An exact "Always" choice is stronger than any rule, so the rules are not consulted at all.
        val ruleResult = if (app == null) {
            domainRulePreferredApp(
                scheme = resultUri.scheme,
                host = resultUri.host,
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
            appList = appListWithRule,
            lastChosen = preferredApp,
            historyMap = lastUsedApps,
            returnLastChosen = !settings.bottomSheetSettings.dontShowFilteredItem()
        )
        val sorted = filterHiddenApps(
            apps = sortedApps,
            hiddenPackages = settings.bottomSheetSettings.hiddenPackages(),
            preferredPackageName = preferredApp?.pkg,
        )

        val isRegularPreferredApp = preferredApp?.alwaysPreferred == true && filtered != null
        scenario.fetch(resultUrl, context).collect { fetchHandle ->
            when (fetchHandle) {
                null -> clearInteraction()
                else -> {
                    val resolveEvent = when (fetchHandle.id) {
                        ContextResultId.Download -> ResolveEvent.CheckingDownloader
                        ContextResultId.Preview -> ResolveEvent.GeneratingPreview
                        // TODO: Get rid of this, not a fetch result
                        ContextResultId.LibRedirect -> null
                    }
                    if (resolveEvent != null) {
                        emitEvent(resolveEvent)
                        emitInteraction(ResolverInteraction.Cancelable(resolveEvent, fetchHandle.cancel))
                    }
                }
            }
        }

        val sealedContext = context.seal()
        val downloadResult = sealedContext[ContextResultId.Download]

        // The bypass of the sheet is decided once, right here. The engine has no metadata update
        // afterwards, so the decision can never change while the sheet is visible.
        val fallbackPackage = settings.preferredAppSettings.fallbackBrowser()
        val viablePackages = ruleCandidates.mapNotNull { it.activityInfo?.packageName }.toSet()
        val bypassTarget = if (RuleFallback.shouldBypassSheet(
                enabled = settings.preferredAppSettings.bypassSheetForUnruled(),
                fallbackPackage = fallbackPackage,
                scheme = resultUri.scheme,
                sourcePackage = knownSourcePackage(referringPackage?.packageName, selfPackage),
                hasAlways = app != null,
                hasMatchedRule = ruleResult.hasMatchedRule,
                downloadState = when {
                    downloadResult == null -> DownloadState.FinishedNotDownloadable
                    downloadResult.toFetchResult().isDownloadable() -> DownloadState.FinishedDownloadable
                    else -> DownloadState.FinishedNotDownloadable
                },
                viablePackages = viablePackages,
            )
        ) {
            ruleCandidates.firstOrNull { it.activityInfo?.packageName == fallbackPackage }
                ?.let { appInfoCreator.toActivityAppInfo(it, null) }
        } else null

        return@scope IntentResolveResult.Default(
            intent = newIntent,
            uri = resultUri,
            referrer = options.referrer,
            unfurlResult = sealedContext[ContextResultId.Preview]?.toUnfurlResult(),
            referringPackageName = referringPackage?.packageName,
            resolved = sorted,
            filteredItem = bypassTarget ?: filtered,
            isRegularPreferredApp = bypassTarget != null || isRegularPreferredApp,
            hasSingleMatchingOption = appList.isSingleOption || appList.noBrowsersOnlySingleApp,
            resolveModuleStatus = ResolveModuleStatus(),
            libRedirectResult = sealedContext[ContextResultId.LibRedirect]?.wrapped,
            downloadable = downloadResult?.toFetchResult(),
            customTab = customTab is CustomTabInfo2.Allowed,
            changedUrlFeatures = urlResult.changedFeatures,
        )
    }

    private fun maybeFilter(
        resolveList: List<ResolveInfo>,
        referringPackage: AndroidAppPackage?,
        hideReferringApp: Boolean
    ): List<ResolveInfo> {
        if (hideReferringApp && referringPackage != null) {
            return resolveList.filter { it.activityInfo.packageName != referringPackage.packageName }
        }

        return resolveList
    }

    private fun checkIntentFlag(intent: SafeIntent, flag: String, setting: Boolean): Boolean {
        if (!intent.getBooleanExtra(flag, false)) return false
        intent.extras?.remove(flag)
        return setting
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

    override suspend fun warmup() {
    }
}
