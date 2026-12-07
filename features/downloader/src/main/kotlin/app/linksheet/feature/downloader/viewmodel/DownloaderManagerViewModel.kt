package app.linksheet.feature.downloader.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.app.core.PackageIntentHandler
import app.linksheet.feature.app.extension.activityDescriptor
import app.linksheet.feature.downloader.preference.DownloaderPreferences

class DownloaderManagerViewModel(
    preferenceRepository: AppPreferenceRepository,
    downloaderPreferences: DownloaderPreferences,
    private val appInfoCreator: AppInfoCreator,
    private val packageIntentHandler: PackageIntentHandler,
) : ViewModel() {
    private val selectedManagerPref = preferenceRepository.asViewModelState(downloaderPreferences.preferredManager)
    val selectedManager = selectedManagerPref.stateFlow

    val appListModel by lazy {
        AppListModel(
            queryApps = { findDownloadManagers() },
            scope = viewModelScope
        )
    }

    fun selectManager(packageName: String?) {
        selectedManagerPref(packageName)
    }

    /**
     * Installed apps which can handle a file download: everything which can view (or receive) a file,
     * which covers download managers such as ADM, 1DM+ or FDM.
     */
    private fun findDownloadManagers(): List<ActivityAppInfo> {
        val fileUri = Uri.parse("file:///download/archive.zip")
        val viewIntents = DOWNLOAD_MIME_TYPES.map { mimeType ->
            Intent(Intent.ACTION_VIEW).setDataAndType(fileUri, mimeType)
        }
        val sendIntents = DOWNLOAD_MIME_TYPES.map { mimeType ->
            Intent(Intent.ACTION_SEND).setType(mimeType)
                .putExtra(Intent.EXTRA_STREAM, fileUri)
        }

        return (viewIntents + sendIntents)
            .flatMap { packageIntentHandler.findHandlers(it) }
            .distinctBy { it.activityInfo.activityDescriptor }
            .map { appInfoCreator.toActivityAppInfo(it, null) }
    }

    private companion object {
        private val DOWNLOAD_MIME_TYPES = listOf(
            "application/zip",
            "application/x-zip-compressed",
            "application/vnd.android.package-archive",
            "application/octet-stream",
            "application/pdf",
            "video/mp4"
        )
    }
}