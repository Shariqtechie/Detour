package fe.linksheet.module.viewmodel


import android.app.Application
import app.linksheet.api.preference.AppPreferenceRepository
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.viewmodel.base.BaseViewModel

class BottomSheetActionBarSettingsViewModel(
    val context: Application,
    preferenceRepository: AppPreferenceRepository,
) : BaseViewModel(preferenceRepository) {

    val enableActionBar = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.enable)
    val enableIgnoreLibRedirectButton = preferenceRepository.asViewModelState(AppPreferences.libRedirect.enableIgnoreLibRedirectButton)
    val enableOpenExternallyButton = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.enableOpenExternallyButton)
    val enableDownloader = preferenceRepository.asViewModelState(AppPreferences.downloader.enable)
    val urlPreview = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.openGraphPreview.enable)
    val hideAfterCopying = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.hideAfterCopying)
    val doubleTapUrl = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.doubleTapUrl)

    val showCopyLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showCopyLabel)
    val showShareLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showShareLabel)
    val showDownloadLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showDownloadLabel)
    val showUndoLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showUndoLabel)
    val showIgnoreLibRedirectLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showIgnoreLibRedirectLabel)
    val showManualRedirectLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showManualRedirectLabel)
    val showOpenExternallyLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showOpenExternallyLabel)
    val showProfileLabel = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.actionBar.showProfileLabel)
}
