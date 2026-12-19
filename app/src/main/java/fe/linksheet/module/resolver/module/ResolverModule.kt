package fe.linksheet.module.resolver.module

import android.app.usage.UsageStatsManager
import app.linksheet.api.SensitivePreference
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.downloader.core.DownloaderMode
import app.linksheet.feature.engine.core.resolver.InstagramShareLinkResolver
import fe.composekit.preference.asFunction
import fe.droidkit.koin.getPackageManager
import fe.droidkit.koin.getSystemServiceOrThrow
import fe.kotlin.extension.iterable.mapToSet
import fe.linksheet.BuildConfig
import fe.linksheet.feature.engine.RealLinkEngine
import fe.linksheet.module.http.InstagramShareClientQualifier
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleTarget
import fe.linksheet.module.preference.experiment.ExperimentRepository
import fe.linksheet.module.preference.experiment.Experiments
import fe.linksheet.module.repository.whitelisted.WhitelistedInAppBrowsersRepository
import fe.linksheet.module.repository.whitelisted.WhitelistedNormalBrowsersRepository
import fe.linksheet.module.resolver.*
import fe.linksheet.module.resolver.browser.BrowserMode
import fe.linksheet.module.resolver.util.AppSorter
import fe.linksheet.module.resolver.util.DefaultIntentLauncher
import fe.linksheet.module.resolver.util.IntentLauncher
import kotlinx.coroutines.flow.firstOrNull
import org.koin.dsl.module

val ResolverModule = module {
    single {
        ImprovedBrowserHandler()
    }
    single {
        AppSorter(
            queryAndAggregateUsageStats = getSystemServiceOrThrow<UsageStatsManager>()::queryAndAggregateUsageStats,
            toActivityAppInfo = get<AppInfoCreator>()::toActivityAppInfo,
            clock = get()
        )
    }
    single<IntentLauncher> {
        val appPreferenceRepository = get<AppPreferenceRepository>()
        DefaultIntentLauncher(
            getComponentEnabledSetting = getPackageManager()::getComponentEnabledSetting,
            showAsReferrer = appPreferenceRepository.asFunction(AppPreferences.privacy.showLinkSheetAsReferrer),
            selfPackage = BuildConfig.APPLICATION_ID
        )
    }
    single<InAppBrowserHandler> {
        InAppBrowserHandler(repository = get())
    }
    single<InstagramShareLinkResolver> {
        val requestTimeoutSeconds = get<AppPreferenceRepository>().asFunction(AppPreferences.requestTimeout)
        InstagramShareLinkResolver(
            client = get(InstagramShareClientQualifier),
            requestTimeoutMillis = {
                minOf(
                    requestTimeoutSeconds().toLong() * 1000L,
                    InstagramShareLinkResolver.MAX_REQUEST_TIMEOUT_MILLIS,
                )
            },
        )
    }
    single<IntentResolver> {
        val settings = createSettings(get(), get(), get(), get())
        val experimentRepository = get<ExperimentRepository>()

        val realLinkEngine = RealLinkEngine(
            context = get(),
            client = get(),
            clearUrlsProviderLoader = get(),
            appSelectionHistoryRepository = get(),
            preferredAppRepository = get(),
            packageIntentHandler = get(),
            packageLauncherService = get(),
            appInfoCreator = get(),
            appSorter = get(),
            downloader = get(),
            browserHandler = get(),
            inAppBrowserHandler = get(),
            libRedirectResolver = get(),
            cacheRepository = get(),
            networkStateService = get(),
            privateBrowsingService = get(),
            scenarioRepository = get(),
            instagramShareLinkResolver = get(),
        )

        IntentResolverDelegate(
            improvedIntentResolver = ImprovedIntentResolver(
                context = get(),
                clearUrlsProviderLoader = get(),
                appSelectionHistoryRepository = get(),
                preferredAppRepository = get(),
                appInfoCreator = get(),
                packageIntentHandler = get(),
                packageLauncherService = get(),
                appSorter = get(),
                downloader = get(),
                urlResolver = get(),
                browserHandler = get(),
                inAppBrowserHandler = get(),
                libRedirectResolver = get(),
                unfurler = get(),
                networkStateService = get(),
                privateBrowsingService = get(),
                instagramShareLinkResolver = get(),
                settings = settings,
            ),
            linkEngineIntentResolver = realLinkEngine.createResolver(settings),
            useLinkEngine = experimentRepository.asFunction(Experiments.linkEngine)
        )
    }
}

data class IntentResolverSettings(
    val useClearUrls: () -> Boolean,
    val instagramShareLinkCleaner: () -> Boolean,
    val clearUrlsSkipUnchanged: () -> Boolean,
    val useFastForwardRules: () -> Boolean,
    val requestTimeout: () -> Int,
    val resolveEmbeds: () -> Boolean,
    val bottomSheetSettings: BottomSheetSettings,
    val browserSettings: BrowserSettings,
    val libRedirectSettings: LibRedirectSettings,
    val amp2HtmlSettings: Amp2HtmlSettings,
    val followRedirectsSettings: FollowRedirectsSettings,
    val downloaderSettings: DownloaderSettings,
    val previewSettings: PreviewSettings,
    val preferredAppSettings: PreferredAppSettings,
    val parseTextUrlsToHttps: () -> Boolean
)

data class PreferredAppSettings(
    val domainRules: () -> List<DomainRule>,
    val ruleTargets: () -> List<RuleTarget>,
    val fallbackBrowser: () -> String?,
    val bypassSheetForUnruled: () -> Boolean,
)

data class BottomSheetSettings(
    val dontShowFilteredItem: () -> Boolean,
    val hideReferringApp: () -> Boolean,
    val hiddenPackages: () -> Set<String>,
)

data class BrowserSettings(
    val autoLaunchSingleBrowser: () -> Boolean,
    val inAppBrowserSettings: () -> InAppBrowserHandler.InAppBrowserMode,
    val browserMode: () -> BrowserMode,
    val selectedBrowser: () -> String?,
    val inAppBrowserMode: () -> BrowserMode,
    val selectedInAppBrowser: () -> String?,
    val unifiedPreferredBrowser: () -> Boolean,
    val whitelistedInAppBrowserPackages: suspend () -> Set<String>?,
    val whitelistedNormalBrowserPackages: suspend () -> Set<String>?,
)

data class FollowRedirectsSettings(
    val followRedirects: () -> Boolean,
    val followRedirectsMode: () -> FollowRedirectsMode,
    val followRedirectsSkipBrowser: () -> Boolean,
    val followOnlyKnownTrackers: () -> Boolean,
    val followRedirectsLocalCache: () -> Boolean,
    val followRedirectsExternalService: () -> Boolean,
    val followRedirectsAllowDarknets: () -> Boolean,
    val followRedirectsAllowLocalNetwork: () -> Boolean,
    val followRedirectsAggressive: () -> Boolean
)

data class Amp2HtmlSettings(
    val enableAmp2Html: () -> Boolean,
    val amp2HtmlLocalCache: () -> Boolean,
    val amp2HtmlExternalService: () -> Boolean,
    val amp2HtmlAllowDarknets: () -> Boolean,
    val amp2HtmlAllowLocalNetwork: () -> Boolean,
    val amp2HtmlSkipBrowser: () -> Boolean,
)

data class DownloaderSettings(
    val enableDownloader: () -> Boolean,
    val downloaderMode: () -> DownloaderMode,
    val downloaderCheckUrlMimeType: () -> Boolean,
)

data class LibRedirectSettings(
    val enableIgnoreLibRedirectButton: () -> Boolean,
    val enableLibRedirect: () -> Boolean,
    val libRedirectJsEngine: () -> Boolean,
)

data class PreviewSettings(
    val previewUrl: () -> Boolean,
    val previewUrlSkipBrowser: () -> Boolean,
    val useLocalCache: () -> Boolean = { true }
)

@OptIn(SensitivePreference::class)
fun createSettings(
    prefRepo: AppPreferenceRepository,
    experimentRepository: ExperimentRepository,
    normalBrowsersRepository: WhitelistedNormalBrowsersRepository,
    inAppBrowsersRepository: WhitelistedInAppBrowsersRepository,
): IntentResolverSettings {
    val fallbackBrowserPreference = prefRepo.asFunction(AppPreferences.browserMode.routingFallbackBrowser)

    return IntentResolverSettings(
        useClearUrls = prefRepo.asFunction(AppPreferences.useClearUrls),
        instagramShareLinkCleaner = prefRepo.asFunction(AppPreferences.clearUrls.instagramShareLinkCleaner),
        useFastForwardRules = prefRepo.asFunction(AppPreferences.useFastForwardRules),
        requestTimeout = prefRepo.asFunction(AppPreferences.requestTimeout),
        resolveEmbeds = prefRepo.asFunction(AppPreferences.resolveEmbeds),
        bottomSheetSettings = BottomSheetSettings(
            dontShowFilteredItem = prefRepo.asFunction(AppPreferences.bottomSheet.dontShowFilteredItem),
            hideReferringApp = prefRepo.asFunction(AppPreferences.bottomSheet.hideReferringApp),
            hiddenPackages = prefRepo.asFunction(AppPreferences.bottomSheet.hiddenPackages),
        ),
        browserSettings = BrowserSettings(
            autoLaunchSingleBrowser = prefRepo.asFunction(AppPreferences.browserMode.autoLaunchSingleBrowser),
            inAppBrowserSettings = prefRepo.asFunction(AppPreferences.browserMode.inAppBrowserSettings),
            browserMode = prefRepo.asFunction(AppPreferences.browserMode.browserMode),
            selectedBrowser = prefRepo.asFunction(AppPreferences.browserMode.selectedBrowser),
            inAppBrowserMode = prefRepo.asFunction(AppPreferences.browserMode.inAppBrowserMode),
            selectedInAppBrowser = prefRepo.asFunction(AppPreferences.browserMode.selectedInAppBrowser),
            unifiedPreferredBrowser = prefRepo.asFunction(AppPreferences.browserMode.unifiedPreferredBrowser),
            whitelistedInAppBrowserPackages = {
                inAppBrowsersRepository.getAll().firstOrNull()?.mapToSet { it.packageName }
            },
            whitelistedNormalBrowserPackages = {
                normalBrowsersRepository.getAll().firstOrNull()?.mapToSet { it.packageName }
            },
        ),
        libRedirectSettings = LibRedirectSettings(
            enableIgnoreLibRedirectButton = prefRepo.asFunction(AppPreferences.libRedirect.enableIgnoreLibRedirectButton),
            enableLibRedirect = prefRepo.asFunction(AppPreferences.libRedirect.enable),
            libRedirectJsEngine = experimentRepository.asFunction(Experiments.libRedirectJsEngine)
        ),
        amp2HtmlSettings = Amp2HtmlSettings(
            enableAmp2Html = prefRepo.asFunction(AppPreferences.amp2Html.enable),
            amp2HtmlLocalCache = prefRepo.asFunction(AppPreferences.amp2Html.localCache),
            amp2HtmlExternalService = prefRepo.asFunction(AppPreferences.amp2Html.externalService),
            amp2HtmlAllowDarknets = prefRepo.asFunction(AppPreferences.amp2Html.allowDarknets),
            amp2HtmlAllowLocalNetwork = prefRepo.asFunction(AppPreferences.amp2Html.allowLocalNetwork),
            amp2HtmlSkipBrowser = prefRepo.asFunction(AppPreferences.amp2Html.skipBrowser),
        ),
        followRedirectsSettings = FollowRedirectsSettings(
            followRedirects = prefRepo.asFunction(AppPreferences.followRedirects.enable),
            followRedirectsMode = prefRepo.asFunction(AppPreferences.followRedirects.mode),
            followRedirectsSkipBrowser = prefRepo.asFunction(AppPreferences.followRedirects.skipBrowser),
            followOnlyKnownTrackers = prefRepo.asFunction(AppPreferences.followRedirects.onlyKnownTrackers),
            followRedirectsLocalCache = prefRepo.asFunction(AppPreferences.followRedirects.localCache),
            followRedirectsExternalService = prefRepo.asFunction(AppPreferences.followRedirects.externalService),
            followRedirectsAllowDarknets = prefRepo.asFunction(AppPreferences.followRedirects.allowDarknets),
            followRedirectsAllowLocalNetwork = prefRepo.asFunction(AppPreferences.followRedirects.allowLocalNetwork),
            followRedirectsAggressive = prefRepo.asFunction(AppPreferences.followRedirects.aggressive)
        ),
        downloaderSettings = DownloaderSettings(
            enableDownloader = prefRepo.asFunction(AppPreferences.downloader.enable),
            downloaderMode = prefRepo.asFunction(AppPreferences.downloader.mode),
            downloaderCheckUrlMimeType = prefRepo.asFunction(AppPreferences.downloader.checkUrlMimeType),
        ),
        previewSettings = PreviewSettings(
            previewUrl = prefRepo.asFunction(AppPreferences.bottomSheet.openGraphPreview.enable),
            previewUrlSkipBrowser = prefRepo.asFunction(AppPreferences.bottomSheet.openGraphPreview.skipBrowser),
        ),
        preferredAppSettings = PreferredAppSettings(
            domainRules = prefRepo.asFunction(AppPreferences.domainRules.rules),
            ruleTargets = prefRepo.asFunction(AppPreferences.domainRules.targets),
            fallbackBrowser = { fallbackBrowserPreference()?.takeIf { it.isNotBlank() } },
            bypassSheetForUnruled = prefRepo.asFunction(AppPreferences.browserMode.bypassSheetForUnruled),
        ),
        parseTextUrlsToHttps = experimentRepository.asFunction(Experiments.parseTextUrlsToHttps),
        clearUrlsSkipUnchanged = experimentRepository.asFunction(Experiments.clearUrlsSkipUnchanged),
    )
}
