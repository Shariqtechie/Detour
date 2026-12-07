package fe.linksheet.module.viewmodel

import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.AppInfo
import app.linksheet.feature.app.usecase.AllAppsUseCase
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.viewmodel.base.BaseViewModel

class HiddenAppsSettingsViewModel(
    private val useCase: AllAppsUseCase,
    preferenceRepository: AppPreferenceRepository,
) : BaseViewModel(preferenceRepository) {

    val appListModel by lazy { AppListModel(queryApps = useCase::queryAllApps, scope = viewModelScope) }
    val hiddenPackages = preferenceRepository.asViewModelState(AppPreferences.bottomSheet.hiddenPackages)

    fun save(app: AppInfo, hidden: Boolean, current: Set<String>) {
        val updated = if (hidden) {
            current + app.packageName
        } else {
            current - app.packageName
        }

        hiddenPackages(updated)
    }
}
