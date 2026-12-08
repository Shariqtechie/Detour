package app.linksheet.feature.downloader.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.downloader.core.DownloadManagerDiscovery
import app.linksheet.feature.downloader.preference.DownloaderPreferences

class DownloaderManagerViewModel(
    preferenceRepository: AppPreferenceRepository,
    downloaderPreferences: DownloaderPreferences,
    private val downloadManagerDiscovery: DownloadManagerDiscovery,
) : ViewModel() {
    val selectedManager = preferenceRepository.asViewModelState(downloaderPreferences.preferredManager)

    val appListModel by lazy {
        AppListModel(
            queryApps = { downloadManagerDiscovery.findDownloadManagers() },
            scope = viewModelScope
        )
    }

    fun selectManager(value: String?) {
        selectedManager(value)
    }
}
