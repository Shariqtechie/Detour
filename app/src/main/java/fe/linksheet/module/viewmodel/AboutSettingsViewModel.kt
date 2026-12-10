package fe.linksheet.module.viewmodel

import android.app.Application
import app.linksheet.api.SystemInfoService
import app.linksheet.api.preference.AppPreferenceRepository
import com.google.gson.Gson
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.update.UpdateManager
import fe.linksheet.module.viewmodel.base.BaseViewModel
import kotlinx.coroutines.flow.StateFlow

class AboutSettingsViewModel(
    val context: Application,
    val gson: Gson,
    val infoService: SystemInfoService,
    private val preferenceRepository: AppPreferenceRepository,
    private val updateManager: UpdateManager,
) : BaseViewModel(preferenceRepository) {
    val devModeEnabled = preferenceRepository.asViewModelState(AppPreferences.devModeEnabled)
    val updateAutoCheck = preferenceRepository.asViewModelState(AppPreferences.updateAutoCheck)
    val updateBetaChannel = preferenceRepository.asViewModelState(AppPreferences.updateBetaChannel)

    val updaterActive: Boolean = updateManager.isActive
    val installedVersion: String = updateManager.installedVersionName
    val lastChecked: StateFlow<Long> = updateManager.lastChecked

    fun setUpdateAutoCheck(enabled: Boolean) {
        preferenceRepository.put(AppPreferences.updateAutoCheck, enabled)
        updateManager.syncWork()
    }

    fun setUpdateBetaChannel(enabled: Boolean) {
        preferenceRepository.put(AppPreferences.updateBetaChannel, enabled)
        updateManager.syncWork()
    }

    fun checkForUpdates() {
        updateManager.requestOpenSheet()
        updateManager.check(manual = true)
    }

    fun getBuildInfo(): String {
        return gson.toJson(infoService.buildInfo)
    }
}
