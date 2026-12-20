package fe.linksheet.module.viewmodel

import android.app.Application
import app.linksheet.api.preference.AppPreferenceRepository
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.viewmodel.base.BaseViewModel

class UndoSettingsViewModel(
    val context: Application,
    preferenceRepository: AppPreferenceRepository,
) : BaseViewModel(preferenceRepository) {
    val undoClearUrls = preferenceRepository.asViewModelState(AppPreferences.undo.undoClearUrls)
    val undoInstagramShareLinkCleaner =
        preferenceRepository.asViewModelState(AppPreferences.undo.undoInstagramShareLinkCleaner)
    val undoFastForward = preferenceRepository.asViewModelState(AppPreferences.undo.undoFastForward)
    val undoFollowRedirects = preferenceRepository.asViewModelState(AppPreferences.undo.undoFollowRedirects)
    val undoAmp2Html = preferenceRepository.asViewModelState(AppPreferences.undo.undoAmp2Html)
    val undoResolveEmbeds = preferenceRepository.asViewModelState(AppPreferences.undo.undoResolveEmbeds)
    val undoLibRedirect = preferenceRepository.asViewModelState(AppPreferences.undo.undoLibRedirect)
}
