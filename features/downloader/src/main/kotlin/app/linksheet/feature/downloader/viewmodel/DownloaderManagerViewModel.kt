package app.linksheet.feature.downloader.viewmodel

import android.app.Application
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.app.core.PackageIntentHandler
import app.linksheet.feature.downloader.core.DownloadManagerActivity
import app.linksheet.feature.downloader.core.selectDownloadManagerActivities
import app.linksheet.feature.downloader.preference.DownloaderPreferences

class DownloaderManagerViewModel(
    private val context: Application,
    preferenceRepository: AppPreferenceRepository,
    downloaderPreferences: DownloaderPreferences,
    private val appInfoCreator: AppInfoCreator,
    private val packageIntentHandler: PackageIntentHandler,
) : ViewModel() {
    val selectedManager = preferenceRepository.asViewModelState(downloaderPreferences.preferredManager)

    val appListModel by lazy {
        AppListModel(
            queryApps = { findDownloadManagers() },
            scope = viewModelScope
        )
    }

    fun selectManager(value: String?) {
        selectedManager(value)
    }

    /**
     * Installable apps which register as handlers for actual download MIME types. Share targets
     * (ACTION_SEND with a file URI) are deliberately not queried, since they also match apps like
     * messengers and shops which are not download managers.
     */
    private fun findDownloadManagers(): List<ActivityAppInfo> {
        val packageManager = context.packageManager

        val browserPackages = packageIntentHandler.findHandlers(
            Intent(Intent.ACTION_VIEW, BROWSER_PROBE_URI).addCategory(Intent.CATEGORY_BROWSABLE)
        ).mapTo(mutableSetOf()) { it.activityInfo.packageName }

        val resolveInfoByActivity = mutableMapOf<Pair<String, String>, ResolveInfo>()
        val activities = DOWNLOAD_MIME_TYPES.flatMap { mimeType ->
            packageIntentHandler.findHandlers(
                Intent(Intent.ACTION_VIEW).setDataAndType(DOWNLOAD_PROBE_URI, mimeType)
            )
        }.map { resolveInfo ->
            val activityInfo = resolveInfo.activityInfo
            resolveInfoByActivity[activityInfo.packageName to activityInfo.name] = resolveInfo
            DownloadManagerActivity(
                packageName = activityInfo.packageName,
                activityName = activityInfo.name,
                label = resolveInfo.loadLabel(packageManager).toString(),
            )
        }

        return selectDownloadManagerActivities(activities, browserPackages).mapNotNull { activity ->
            resolveInfoByActivity[activity.packageName to activity.activityName]
                ?.let { appInfoCreator.toActivityAppInfo(it, null) }
        }
    }

    private companion object {
        private val BROWSER_PROBE_URI: Uri = Uri.parse("https://example.com/")
        private val DOWNLOAD_PROBE_URI: Uri = Uri.parse("https://example.com/file.bin")
        private val DOWNLOAD_MIME_TYPES = listOf(
            "application/octet-stream",
            "application/zip",
            "application/x-zip-compressed",
            "application/vnd.android.package-archive",
            "application/pdf",
            "video/mp4",
        )
    }
}
