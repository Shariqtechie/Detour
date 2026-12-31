package app.linksheet.feature.shizuku

import android.content.Context
import android.content.pm.getApplicationInfoCompatOrNull
import android.content.pm.getInstalledPackagesCompat
import android.content.pm.getSignatureInfo
import android.content.pm.setComponentEnabledSettingCompat
import app.linksheet.api.DiQualifier
import app.linksheet.api.SystemInfoService
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.api.preference.RemoteConfigRepository
import app.linksheet.feature.app.usecase.DomainVerificationUseCase
import app.linksheet.feature.shizuku.core.ShizukuAppLinkWriter
import app.linksheet.feature.shizuku.log.DefaultShizukuLogger
import app.linksheet.feature.shizuku.log.FileShizukuLogStore
import app.linksheet.feature.shizuku.log.ShizukuLogger
import app.linksheet.feature.shizuku.log.ShizukuLogStore
import app.linksheet.feature.shizuku.preference.ShizukuPreferences
import app.linksheet.feature.shizuku.service.RealWrappedShizuku
import app.linksheet.feature.shizuku.service.ShizukuManagementService
import app.linksheet.feature.shizuku.service.UserServiceConfig
import app.linksheet.feature.shizuku.usecase.ShizukuManagerIdentityUseCase
import app.linksheet.feature.shizuku.usecase.ShizukuManagerUseCase
import app.linksheet.feature.shizuku.usecase.ShizukuStatusUseCase
import app.linksheet.feature.shizuku.viewmodel.AppLinkHandlingViewModel
import app.linksheet.feature.shizuku.viewmodel.ShizukuManagerViewModel
import app.linksheet.feature.shizuku.viewmodel.ShizukuSettingsViewModel
import app.linksheet.util.buildconfig.StaticBuildInfo
import fe.android.lifecycle.koin.extension.service
import fe.composekit.preference.asFlow
import fe.droidkit.koin.getPackageManager
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val ShizukuFeatureModule = module {
    single<ShizukuLogStore> {
        FileShizukuLogStore(
            context = get(),
            policy = get(),
        )
    }
    single<ShizukuLogger> { DefaultShizukuLogger(store = get()) }
    factory {
        val repo = get<AppPreferenceRepository>()
        val preferences = get<ShizukuPreferences>()
        ShizukuAppLinkWriter(
            managementService = get(),
            domainVerificationManager = get(),
            enabledFlow = repo.asFlow(preferences.enable),
            logger = get(),
        )
    }
    service<ShizukuManagementService> {
        val info = scope.get<SystemInfoService>()
        val repo = scope.get<AppPreferenceRepository>()
        val preferences = scope.get<ShizukuPreferences>()
        val pm = scope.getPackageManager()
        val identityUseCase = scope.get<ShizukuManagerIdentityUseCase>()
        ShizukuManagementService(
            wrappedShizuku = RealWrappedShizuku,
            enabledFlow = repo.asFlow(preferences.enable),
            managerFlow = repo.asFlow(preferences.manager),
            identityUseCase = identityUseCase,
            eventBus = scope.get(),
            autoDisableLinkHandlers = repo.asFlow(preferences.autoDisableLinkHandling),
            getLaunchIntent = pm::getLaunchIntentForPackage,
            config = UserServiceConfig(
                packageName = scope.get<Context>().packageName,
                versionCode = info.buildInfo.versionCode + if (StaticBuildInfo.IsDebug) 9999 else 0,
                debuggable = StaticBuildInfo.IsDebug,
                tag = info.getApplicationId()
            ),
            setComponentEnabledSetting = pm::setComponentEnabledSettingCompat,
            shizukuLogger = scope.get<ShizukuLogger>(),
            appLinkWriterProvider = { scope.get<ShizukuAppLinkWriter>() },
        )
    }
    viewModel {
        AppLinkHandlingViewModel(
            context = get<Context>(),
            preferenceRepository = get(),
            shizukuPreferences = get(),
            statusUseCase = get(),
            managementService = get(),
            domainVerificationUseCase = get(),
            writer = get(),
            logger = get(),
            ioDispatcher = Dispatchers.IO,
        )
    }
    factory {
        val managementService = get<ShizukuManagementService>()
        ShizukuStatusUseCase(
            remoteConfigRepository = get<RemoteConfigRepository>(),
            linkAssetsPreference = get(DiQualifier.LinkAssetsPreference),
            _statusFlow = managementService.statusFlow,
            _requestPermission = managementService::requestPermission,
            buildManagerIntent = managementService::buildManagerIntent
        )
    }
    factory { ShizukuManagerIdentityUseCase(getSignatureInfo = getPackageManager()::getSignatureInfo) }
    factory {
        val pm = getPackageManager()
        ShizukuManagerUseCase(
            creator = get(),
            getInstalledPackages = pm::getInstalledPackagesCompat,
            getApplicationInfoOrNull = pm::getApplicationInfoCompatOrNull,
        )
    }
    viewModel {
        ShizukuSettingsViewModel(
            preferenceRepository = get(),
            shizukuPreferences = get(),
            statusUseCase = get(),
            shizukuManagementService = get(),
            managerUseCase = get(),
            identityUseCase = get(),
            ioDispatcher = Dispatchers.IO
        )
    }
    viewModel {
        ShizukuManagerViewModel(
            preferenceRepository = get(),
            shizukuPreferences = get(),
            managerUseCase = get(),
            identityUseCase = get(),
        )
    }
}
