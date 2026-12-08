package fe.linksheet.module.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import fe.composekit.preference.asFlow
import fe.linksheet.module.browserchooser.BrowserChooserVisibility
import fe.linksheet.module.preference.app.AppPreferences
import kotlinx.coroutines.launch

class BrowserSettingsViewModel(
    private val context: Application,
    private val preferenceRepository: AppPreferenceRepository,
) : ViewModel() {
    val hideFromBrowserChooser = preferenceRepository.asViewModelState(AppPreferences.hideFromBrowserChooser)
    val bypassSheetForDefaultBrowser = preferenceRepository.asViewModelState(AppPreferences.browser.bypassSheetForDefaultBrowser)

    init {
        viewModelScope.launch {
            preferenceRepository.asFlow(AppPreferences.hideFromBrowserChooser).collect { hidden ->
                BrowserChooserVisibility.sync(context, hidden)
            }
        }
    }
}
