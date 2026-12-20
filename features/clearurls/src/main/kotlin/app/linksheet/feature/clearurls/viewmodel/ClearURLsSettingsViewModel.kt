package app.linksheet.feature.clearurls.viewmodel

import androidx.lifecycle.ViewModel
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.clearurls.preference.ClearURLsPreferences

class ClearURLsSettingsViewModel internal constructor(
    preferenceRepository: AppPreferenceRepository,
    clearURLsPreferences: ClearURLsPreferences,
) : ViewModel() {
    val useClearUrls = preferenceRepository.asViewModelState(clearURLsPreferences.useClearUrls)
    val instagramShareLinkCleaner =
        preferenceRepository.asViewModelState(clearURLsPreferences.instagramShareLinkCleaner)
}
