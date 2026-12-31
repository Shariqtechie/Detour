package fe.linksheet.module.viewmodel.module


import android.content.ClipboardManager
import android.content.pm.getApplicationInfoCompatOrNull
import app.linksheet.api.SystemInfoService
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.exportimport.ExportImportUseCase
import app.linksheet.feature.profile.ProfileFeatureModule
import app.linksheet.module.viewmodel.privacy.PrivacyIncognitoSettingsViewModel
import app.linksheet.module.viewmodel.privacy.PrivacySettingsViewModel
import com.akuleshov7.ktoml.Toml
import fe.composekit.extension.getSystemServiceOrThrow
import fe.composekit.preference.asFlow
import fe.composekit.preference.asFunction
import fe.droidkit.koin.getPackageManager
import fe.gson.GsonQualifier
import fe.linksheet.module.log.DefaultLogModule
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.preference.experiment.ExperimentRepository
import fe.linksheet.module.preference.experiment.Experiments
import fe.linksheet.module.repository.module.RepositoryModule
import fe.linksheet.module.resolver.SelfIntentUseCase
import fe.linksheet.module.viewmodel.AboutSettingsViewModel
import fe.linksheet.module.viewmodel.Amp2HtmlSettingsViewModel
import fe.linksheet.module.viewmodel.AppConfigViewModel
import fe.linksheet.module.viewmodel.BottomSheetActionBarSettingsViewModel
import fe.linksheet.module.viewmodel.BottomSheetSettingsViewModel
import fe.linksheet.module.viewmodel.BottomSheetViewModel
import fe.linksheet.module.viewmodel.BrowserSettingsViewModel
import fe.linksheet.module.viewmodel.ClipboardProxyViewModel
import fe.linksheet.module.viewmodel.CrashHandlerViewerViewModel
import fe.linksheet.module.viewmodel.DevSettingsViewModel
import fe.linksheet.module.viewmodel.DomainRulesSettingsViewModel
import fe.linksheet.module.viewmodel.ExperimentsViewModel
import fe.linksheet.module.viewmodel.FeatureFlagViewModel
import fe.linksheet.module.viewmodel.FollowRedirectsSettingsViewModel
import fe.linksheet.module.viewmodel.GeneralSettingsViewModel
import fe.linksheet.module.viewmodel.HiddenAppsSettingsViewModel
import fe.linksheet.module.viewmodel.InAppBrowserSettingsViewModel
import fe.linksheet.module.viewmodel.LanguageSettingsViewModel
import fe.linksheet.module.viewmodel.LinksSettingsViewModel
import fe.linksheet.module.viewmodel.LoadDumpedPreferencesViewModel
import fe.linksheet.module.viewmodel.LogSettingsViewModel
import fe.linksheet.module.viewmodel.LogTextSettingsViewModel
import fe.linksheet.module.viewmodel.ShizukuLogSettingsViewModel
import fe.linksheet.module.viewmodel.ShizukuLogTextSettingsViewModel
import fe.linksheet.module.viewmodel.MainViewModel
import fe.linksheet.module.viewmodel.NotificationSettingsViewModel
import fe.linksheet.module.viewmodel.OnboardingViewModel
import fe.linksheet.module.viewmodel.PreferredAppCompatHelper
import fe.linksheet.module.viewmodel.PreferredBrowserViewModel
import fe.linksheet.module.viewmodel.PretendToBeAppSettingsViewModel
import fe.linksheet.module.viewmodel.PreviewSettingsViewModel
import fe.linksheet.module.viewmodel.RootViewModel
import fe.linksheet.module.viewmodel.SelectDomainsConfirmationViewModel
import fe.linksheet.module.viewmodel.SettingsViewModel
import fe.linksheet.module.viewmodel.SingleBrowserViewModel
import fe.linksheet.module.viewmodel.SqlViewModel
import fe.linksheet.module.viewmodel.ThemeSettingsViewModel
import fe.linksheet.module.viewmodel.UndoSettingsViewModel
import fe.linksheet.module.viewmodel.VerifiedLinkHandlerViewModel
import fe.linksheet.module.viewmodel.VerifiedLinkHandlersViewModel
import fe.linksheet.module.viewmodel.WhitelistedBrowsersViewModel
import fe.linksheet.module.viewmodel.util.LogViewCommon
import fe.linksheet.usecase.ClipboardUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.qualifier
import org.koin.dsl.bind
import org.koin.dsl.module

val ViewModelModule = module {
    includes(
//        PreferenceRepositoryModule,
        RepositoryModule,
        DefaultLogModule,
        ProfileFeatureModule
    )
    factory {
        LogViewCommon(
            preferenceRepository = get(),
            experimentRepository = get(),
            pasteService = get(),
            gson = get(qualifier(GsonQualifier.Pretty)),
            toml = Toml.Default,
            systemInfoService = get(),
            useCase = get()
        )
    }
    factory {
        ExportImportUseCase(
            repository = get<AppPreferenceRepository>(),
            json = Json.Default,
            toml = Toml.Default,
            ioDispatcher = Dispatchers.IO
        )
    }
    factory { [scope: CoroutineScope] ->
        ClipboardUseCase(
            isPermittedFlow = get<AppPreferenceRepository>().asFlow(AppPreferences.homeClipboardCard),
            extractUrl = get<ExperimentRepository>().asFunction(Experiments.extractUrlFromClipboard),
            parseTextUrlsToHttps = get<ExperimentRepository>().asFunction(Experiments.parseTextUrlsToHttps),
            clipboardManager = androidContext().getSystemServiceOrThrow<ClipboardManager>(),
            coroutineScope = scope
        )
    }

    viewModel {
        MainViewModel(
            context = get(),
            appStateRepository = get(),
            preferenceRepository = get(),
            experimentRepository = get(),
            analyticsService = get(),
            miuiCompatProvider = get(),
            miuiCompat = get(),
            debugMenu = get(),
            intentHandler = get(),
            systemInfoService = get(),
            shizukuStatusUseCase = get(),
            clipboardUseCaseFactory = { scope -> get<ClipboardUseCase> { parametersOf(scope) } }
        )
    }
    viewModelOf(::OnboardingViewModel)
    factory {
        PreferredAppCompatHelper(
            creator = get(),
            getApplicationInfoOrNull = getPackageManager()::getApplicationInfoCompatOrNull,
        )
    }
    viewModelOf(::VerifiedLinkHandlersViewModel)
    viewModel { parameters ->
        VerifiedLinkHandlerViewModel(
            handle = parameters.get(),
            preferenceRepository = get(),
            preferredAppRepository = get(),
            service = get(),
            intentCompat = get()
        )
    }
    viewModelOf(::InAppBrowserSettingsViewModel)
    viewModelOf(::HiddenAppsSettingsViewModel)
    viewModelOf(::DomainRulesSettingsViewModel)
    viewModelOf(::PreferredBrowserViewModel)
    viewModelOf(::BottomSheetSettingsViewModel)
    viewModelOf(::BottomSheetActionBarSettingsViewModel)
    viewModelOf(::LinksSettingsViewModel)
    viewModelOf(::UndoSettingsViewModel)
    single { SelfIntentUseCase(selfPackage = get<SystemInfoService>().getApplicationId()) }
    viewModelOf(::BottomSheetViewModel)
    viewModelOf(::BrowserSettingsViewModel)
    viewModelOf(::ClipboardProxyViewModel)
    viewModelOf(::ThemeSettingsViewModel).bind<RootViewModel>()
    viewModelOf(::LanguageSettingsViewModel)
    viewModelOf(::FollowRedirectsSettingsViewModel)
    viewModelOf(::LogSettingsViewModel)
    viewModelOf(::ShizukuLogSettingsViewModel)
    viewModel { parameters ->
        ShizukuLogTextSettingsViewModel(
            sessionId = parameters[0],
            store = get()
        )
    }
    viewModel { parameters ->
        LogTextSettingsViewModel(
            context = get(),
            sessionId = parameters[0],
            logViewCommon = get(),
            logPersistService = get()
        )
    }
    viewModelOf(::CrashHandlerViewerViewModel)
    viewModelOf(::Amp2HtmlSettingsViewModel)
    viewModelOf(::FeatureFlagViewModel)
    viewModelOf(::PretendToBeAppSettingsViewModel)
    viewModelOf(::GeneralSettingsViewModel)
    viewModelOf(::LoadDumpedPreferencesViewModel)
    viewModelOf(::PrivacySettingsViewModel)
    viewModel {
        PrivacyIncognitoSettingsViewModel(
            context = get(),
            preferenceRepository = get(),
            amp2HtmlRepository = get(),
            resolvedRedirectRepository = get(),
            appSelectionHistoryRepository =get(),
            preferredAppRepository = get(),
            cacheRepository = get(),
            logPersistService = get(),
            ioDispatcher = Dispatchers.IO
        )
    }

    viewModel {
        AboutSettingsViewModel(
            context = get(),
            gson = get(qualifier(GsonQualifier.Pretty)),
            preferenceRepository = get(),
            infoService = get(),
            updateManager = get()
        )
    }
    viewModel {
        DevSettingsViewModel(
            context = get(),
            preferenceRepository = get(),
            miuiCompatProvider = get(),
            gson = get(qualifier(GsonQualifier.Pretty)),
            systemInfoService = get(),
            logPersistService = get(),
            shizukuLogStore = get(),
            experimentRepository = get(),
            ioDispatcher = Dispatchers.IO
        )
    }
    viewModelOf(::SettingsViewModel)
    viewModelOf(::NotificationSettingsViewModel)
    viewModelOf(::ExperimentsViewModel)
    viewModelOf(::AppConfigViewModel)
    viewModelOf(::SqlViewModel)
    viewModelOf(::PreviewSettingsViewModel)
    viewModel { parameters ->
        WhitelistedBrowsersViewModel(
            type = parameters.get(),
            useCase = get(),
            normalBrowsersRepository = get(),
            inAppBrowsersRepository = get(),
            preferenceRepository = get()
        )
    }
    viewModel { parameters ->
        SingleBrowserViewModel(
            type = parameters.get(),
            useCase = get(),
            preferenceRepository = get()
        )
    }
    viewModelOf(::SelectDomainsConfirmationViewModel)
}
