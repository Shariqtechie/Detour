package app.linksheet.feature.downloader.core

import android.content.Intent
import android.net.Uri
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.app.core.PackageIntentHandler
import app.linksheet.feature.app.usecase.BrowsersUseCase

/**
 * Finds installed apps which can handle a specific download link, the same way Firefox does it:
 * query the package manager for `ACTION_VIEW` with the real URL and content type, then drop every
 * package which is a known browser.
 *
 * No MIME type probing lists or name heuristics are used: only the link that is actually being
 * downloaded matters. When the content type is unknown or a wildcard it falls back to
 * `application/octet-stream`, which is what servers use for unknown binary files.
 */
class DownloadManagerDiscovery(
    private val appInfoCreator: AppInfoCreator,
    private val packageIntentHandler: PackageIntentHandler,
    private val browsersUseCase: BrowsersUseCase,
) {
    /**
     * Returns the apps which can open [url] as [contentType], excluding browsers and system
     * packages. At most one activity per package is returned.
     */
    fun findDownloadManagers(url: String, contentType: String?): List<ActivityAppInfo> {
        val mimeType = downloadIntentMimeType(contentType)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), mimeType)

        val browserPackages = browsersUseCase.queryBrowsers()
            .mapTo(mutableSetOf()) { it.appInfo.packageName }

        return packageIntentHandler.findHandlers(intent)
            .filterNot { isExcludedBrowserPackage(it.activityInfo.packageName, browserPackages) }
            .distinctBy { it.activityInfo.packageName }
            .map { appInfoCreator.toActivityAppInfo(it, null) }
    }

    /**
     * Discovery for settings screens where no link is being downloaded yet.
     */
    fun findDownloadManagers(): List<ActivityAppInfo> {
        return findDownloadManagers(url = DEFAULT_PROBE_URL, contentType = null)
    }

    private companion object {
        private const val DEFAULT_PROBE_URL = "https://example.com/file.bin"
    }
}

/**
 * Normalizes the content type used for the discovery intent. Unknown, empty and wildcard types map
 * to `application/octet-stream`; parameters such as `charset` are stripped.
 */
internal fun downloadIntentMimeType(contentType: String?): String {
    val normalized = contentType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase()
    if (normalized.isNullOrEmpty() || normalized == "*/*") return GENERIC_DOWNLOAD_MIME_TYPE
    return downloadMimeType(normalized)
}

/**
 * True when [packageName] must not be offered as a download manager: system packages, and packages
 * which are known browsers. Known download managers are kept, since they also expose browser
 * activities for normal web links.
 */
internal fun isExcludedBrowserPackage(packageName: String, browserPackages: Set<String>): Boolean {
    if (packageName in excludedDownloadManagerPackages) return true
    if (packageName !in browserPackages) return false
    return packageName !in knownDownloadManagerPackages
}

private const val GENERIC_DOWNLOAD_MIME_TYPE = "application/octet-stream"

/**
 * A launchable activity which can receive a download intent.
 */
data class DownloadManagerActivity(
    val packageName: String,
    val activityName: String,
    val label: String? = null,
)

/**
 * Packages which must never be offered as preferred download managers.
 */
internal val excludedDownloadManagerPackages = setOf(
    "android",
    "com.android.bluetooth",
    "com.android.packageinstaller",
    "com.google.android.packageinstaller",
)

/**
 * Packages which are known to be download managers, so they may keep a browser activity.
 */
internal val knownDownloadManagerPackages = setOf(
    "idm.internet.download.manager",
    "idm.internet.download.manager.plus",
    "com.dv.adm",
    "com.dv.adm.pay",
    "org.freedownloadmanager.fdm",
    "com.abdownloadmanager",
    "com.tachibana.downloader",
    "com.gianlu.aria2app",
    "com.junkfood.seal",
)

private val browserTokens = listOf("browser", "webview")
private val downloadTokens = listOf("download", "fetch", "aria", "torrent")
private val downloadPrefixes = listOf("dl", "add")
private val priorityTokens = listOf("download", "add", "main", "handler")

fun isBrowserActivity(activityName: String, label: String?): Boolean {
    val name = activityName.lowercase()
    val labelLower = label?.lowercase().orEmpty()
    return browserTokens.any { name.contains(it) || labelLower.contains(it) }
}

fun isLikelyDownloadActivity(activityName: String, label: String?): Boolean {
    val name = activityName.lowercase()
    val labelLower = label?.lowercase().orEmpty()
    if (downloadTokens.any { name.contains(it) || labelLower.contains(it) }) return true

    val simpleName = name.substringAfterLast('.')
    return downloadPrefixes.any { simpleName.startsWith(it) || labelLower.startsWith(it) }
}

private fun downloadPriority(activityName: String, label: String?): Int {
    val haystack = activityName.lowercase() + " " + label?.lowercase().orEmpty()
    priorityTokens.forEachIndexed { index, token ->
        if (haystack.contains(token)) return index
    }
    return priorityTokens.size
}

/**
 * For an explicitly selected package (legacy preference value) picks the activity most likely to
 * handle downloads, preferring non-browser activities.
 */
fun pickDownloadActivity(activities: List<DownloadManagerActivity>): DownloadManagerActivity? {
    if (activities.isEmpty()) return null

    val nonBrowser = activities.filterNot { isBrowserActivity(it.activityName, it.label) }
    val candidates = nonBrowser.ifEmpty { activities }

    return candidates.minWithOrNull(
        compareBy<DownloadManagerActivity>(
            { downloadPriority(it.activityName, it.label) },
            { it.activityName },
        )
    )
}
