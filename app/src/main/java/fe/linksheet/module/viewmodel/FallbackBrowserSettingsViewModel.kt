package fe.linksheet.module.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.usecase.BrowsersUseCase
import fe.linksheet.module.preference.app.AppPreferences

class FallbackBrowserSettingsViewModel(
    val useCase: BrowsersUseCase,
    preferenceRepository: AppPreferenceRepository,
) : ViewModel() {

    val appListModel by lazy {
        AppListModel(
            queryApps = useCase::queryBrowsers,
            scope = viewModelScope
        )
    }

    val selectedBrowser = preferenceRepository.asViewModelState(AppPreferences.browser.fallbackBrowserPackage)

    fun updateSelectedBrowser(selectedBrowserPackage: ActivityAppInfo) {
        selectedBrowser(selectedBrowserPackage.flatComponentName)
    }
}
