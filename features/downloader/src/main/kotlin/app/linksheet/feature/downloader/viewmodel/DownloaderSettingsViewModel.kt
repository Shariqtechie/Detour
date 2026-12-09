package app.linksheet.feature.downloader.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.downloader.core.DownloadManagerDiscovery
import app.linksheet.feature.downloader.core.DownloaderPickerMode
import app.linksheet.feature.downloader.core.decodePackageSet
import app.linksheet.feature.downloader.core.encodePackageSet
import app.linksheet.feature.downloader.preference.DownloaderPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DownloaderSettingsViewModel(
    val context: Application,
    preferenceRepository: AppPreferenceRepository,
    downloaderPreferences: DownloaderPreferences,
    private val downloadManagerDiscovery: DownloadManagerDiscovery,
) : ViewModel() {

    val enableDownloader = preferenceRepository.asViewModelState(downloaderPreferences.enable)
    val mode = preferenceRepository.asViewModelState(downloaderPreferences.mode)
    val downloaderCheckUrlMimeType = preferenceRepository.asViewModelState(downloaderPreferences.checkUrlMimeType)
    val requestTimeout = preferenceRepository.asViewModelState(downloaderPreferences.requestTimeout)
    val hideAfterDownloading = preferenceRepository.asViewModelState(downloaderPreferences.hideAfterDownloading)
    val twoStagePicker = preferenceRepository.asViewModelState(downloaderPreferences.twoStagePicker)
    val pickerMode = preferenceRepository.asViewModelState(downloaderPreferences.pickerMode)
    val chosenDownloaders = preferenceRepository.asViewModelState(downloaderPreferences.chosenDownloaders)
    val defaultDownloaderPackage = preferenceRepository.asViewModelState(downloaderPreferences.defaultDownloaderPackage)

    private val _downloadManagers = MutableStateFlow<List<ActivityAppInfo>>(emptyList())
    val downloadManagers = _downloadManagers.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _downloadManagers.value = downloadManagerDiscovery.findDownloadManagers()
        }
    }

    fun selectPickerMode(mode: DownloaderPickerMode) {
        pickerMode(mode)
    }

    fun setChosenDownloader(packageName: String, chosen: Boolean) {
        val current = decodePackageSet(chosenDownloaders.value).toMutableSet()
        if (chosen) current.add(packageName) else current.remove(packageName)
        chosenDownloaders(encodePackageSet(current))
    }

    fun selectDefaultDownloader(packageName: String) {
        defaultDownloaderPackage(packageName)
    }
}
