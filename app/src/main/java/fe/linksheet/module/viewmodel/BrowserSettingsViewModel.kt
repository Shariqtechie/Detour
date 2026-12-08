package fe.linksheet.module.viewmodel

import android.app.Application
import android.content.ComponentName
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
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
    val enableFallbackBrowser = preferenceRepository.asViewModelState(AppPreferences.browser.enableFallbackBrowser)
    val fallbackBrowserPackage = preferenceRepository.asViewModelState(AppPreferences.browser.fallbackBrowserPackage)

    fun getAppInfo(state: String?): ActivityAppInfo? {
        if (state == null) return null
        val cmp = ComponentName.unflattenFromString(state)
        val packageName = cmp?.packageName ?: state
        return browserUseCase.queryBrowser(packageName)
    }

    init {
        viewModelScope.launch {
            preferenceRepository.asFlow(AppPreferences.hideFromBrowserChooser).collect { hidden ->
                BrowserChooserVisibility.sync(context, hidden)
            }
        }
    }
}
