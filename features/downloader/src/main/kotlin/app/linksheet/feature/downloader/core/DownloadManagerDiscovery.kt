package app.linksheet.feature.downloader.core

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfoCreator
import app.linksheet.feature.app.core.PackageIntentHandler

/**
 * Finds installed apps which register as handlers for actual download MIME types.
 * Share targets (ACTION_SEND with a file URI) are deliberately not queried, since they also match
 * apps like messengers and shops which are not download managers.
 *
 * The query is intentionally strict, similar to Firefox: only generic binary downloads
 * (`application/octet-stream`) and common download file types (archives, APKs, PDFs) are probed.
 * Video/audio MIME types are not probed, and apps which identify as media players are filtered out
 * unless they are a known download manager, explicitly handle generic binary downloads, or expose a
 * download-looking activity (so recently updated custom managers keep working).
 */
class DownloadManagerDiscovery(
    private val context: Context,
    private val appInfoCreator: AppInfoCreator,
    private val packageIntentHandler: PackageIntentHandler,
) {
    fun findDownloadManagers(): List<ActivityAppInfo> {
        val packageManager = context.packageManager

        val browserPackages = packageIntentHandler.findHandlers(
            Intent(Intent.ACTION_VIEW, BROWSER_PROBE_URI).addCategory(Intent.CATEGORY_BROWSABLE)
        ).mapTo(mutableSetOf()) { it.activityInfo.packageName }

        val mediaPlayerPackages = findHandlerPackages(MEDIA_PROBE_MIME_TYPES)
        val genericDownloadPackages = findHandlerPackages(listOf(GENERIC_DOWNLOAD_MIME_TYPE))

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
        }.filterNot { activity ->
            activity.isMediaPlayerOnly(mediaPlayerPackages, genericDownloadPackages)
        }

        return selectDownloadManagerActivities(activities, browserPackages).mapNotNull { activity ->
            resolveInfoByActivity[activity.packageName to activity.activityName]
                ?.let { appInfoCreator.toActivityAppInfo(it, null) }
        }
    }

    private fun findHandlerPackages(mimeTypes: List<String>): Set<String> {
        return mimeTypes.flatMap { mimeType ->
            packageIntentHandler.findHandlers(
                Intent(Intent.ACTION_VIEW).setDataAndType(DOWNLOAD_PROBE_URI, mimeType)
            )
        }.mapTo(mutableSetOf()) { it.activityInfo.packageName }
    }

    private fun DownloadManagerActivity.isMediaPlayerOnly(
        mediaPlayerPackages: Set<String>,
        genericDownloadPackages: Set<String>,
    ): Boolean {
        if (packageName !in mediaPlayerPackages) return false
        if (packageName in knownDownloadManagerPackages) return false
        if (packageName in genericDownloadPackages) return false
        return !isLikelyDownloadActivity(activityName, label)
    }

    private companion object {
        private val BROWSER_PROBE_URI: Uri = Uri.parse("https://example.com/")
        private val DOWNLOAD_PROBE_URI: Uri = Uri.parse("https://example.com/file.bin")

        private const val GENERIC_DOWNLOAD_MIME_TYPE = "application/octet-stream"

        /**
         * Generic binary plus common download file types. Media MIME types are deliberately omitted so
         * media players are not discovered as download managers.
         */
        private val DOWNLOAD_MIME_TYPES = listOf(
            GENERIC_DOWNLOAD_MIME_TYPE,
            "application/zip",
            "application/x-zip-compressed",
            "application/vnd.android.package-archive",
            "application/pdf",
            "application/x-7z-compressed",
            "application/x-rar-compressed",
            "application/x-rar",
            "application/vnd.rar",
            "application/gzip",
            "application/x-tar",
            "application/x-bzip2",
        )

        private val MEDIA_PROBE_MIME_TYPES = listOf("video/*")
    }
}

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
 * Keeps at most one activity per package: drops system and package installer packages, removes browser
 * activities from hybrid apps (like 1DM) and picks the activity most likely to handle downloads.
 * Pure browser packages are dropped unless they are a known download manager or expose a download activity.
 */
fun selectDownloadManagerActivities(
    activities: List<DownloadManagerActivity>,
    browserPackages: Set<String>,
): List<DownloadManagerActivity> {
    return activities
        .filterNot { it.packageName in excludedDownloadManagerPackages }
        .distinctBy { it.packageName to it.activityName }
        .groupBy { it.packageName }
        .mapNotNull { (packageName, packageActivities) ->
            pickDownloadActivity(packageName, packageActivities, browserPackages)
        }
}

/**
 * Picks the best download activity for one package. Returns null when the package is only a browser.
 */
fun pickDownloadActivity(
    packageName: String,
    activities: List<DownloadManagerActivity>,
    browserPackages: Set<String>,
): DownloadManagerActivity? {
    if (activities.isEmpty()) return null

    val known = packageName in knownDownloadManagerPackages
    val nonBrowser = activities.filterNot { isBrowserActivity(it.activityName, it.label) }
    val candidates = when {
        nonBrowser.isNotEmpty() -> nonBrowser
        known -> activities
        else -> return null
    }

    if (packageName in browserPackages && !known &&
        candidates.none { isLikelyDownloadActivity(it.activityName, it.label) }
    ) {
        return null
    }

    return candidates.minWithOrNull(
        compareBy<DownloadManagerActivity>(
            { downloadPriority(it.activityName, it.label) },
            { it.activityName },
        )
    )
}

/**
 * For an explicitly selected package (legacy preference value) picks the best matching activity.
 */
fun pickDownloadActivity(activities: List<DownloadManagerActivity>): DownloadManagerActivity? {
    if (activities.isEmpty()) return null
    return pickDownloadActivity(activities.first().packageName, activities, emptySet())
}
