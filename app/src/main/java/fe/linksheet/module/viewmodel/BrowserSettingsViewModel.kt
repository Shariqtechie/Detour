package fe.linksheet.module.viewmodel

import android.app.Application
import android.content.ComponentName
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.usecase.BrowsersUseCase
import fe.composekit.preference.asFlow
import fe.linksheet.module.browserchooser.BrowserChooserVisibility
import fe.linksheet.module.preference.app.AppPreferences
import kotlinx.coroutines.launch

class BrowserSettingsViewModel(
    private val context: Application,
    private val preferenceRepository: AppPreferenceRepository,
    private val browserUseCase: BrowsersUseCase,
) : ViewModel() {
    val hideFromBrowserChooser = preferenceRepository.asViewModelState(AppPreferences.hideFromBrowserChooser)
    val bypassSheetForDefaultBrowser = preferenceRepository.asViewModelState(AppPreferences.browser.bypassSheetForDefaultBrowser)
    val unruledDefaultBrowserPackage = preferenceRepository.asViewModelState(AppPreferences.browser.unruledDefaultBrowserPackage)

    val appListModel by lazy {
        AppListModel(
            queryApps = browserUseCase::queryBrowsers,
            scope = viewModelScope,
        )
    }

    fun getAppInfo(state: String?): ActivityAppInfo? {
        if (state == null) return null
        val cmp = ComponentName.unflattenFromString(state)
        val packageName = cmp?.packageName ?: state
        return browserUseCase.queryBrowser(packageName)
    }

    fun selectDefaultBrowser(app: ActivityAppInfo) {
        unruledDefaultBrowserPackage(app.flatComponentName)
    }

    init {
        viewModelScope.launch {
            preferenceRepository.asFlow(AppPreferences.hideFromBrowserChooser).collect { hidden ->
                BrowserChooserVisibility.sync(context, hidden)
            }
        }
    }
}
