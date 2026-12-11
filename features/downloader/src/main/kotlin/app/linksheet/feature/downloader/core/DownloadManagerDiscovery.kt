package app.linksheet.feature.downloader.core

import android.content.ComponentName

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfoCreator

/**
 * Finds installed apps which can handle a specific download link, the way Firefox does it: query
 * the package manager for `ACTION_VIEW` on the real URL over a set of common download MIME types,
 * merge the results by package and drop our own package together with non-exported activities.
 *
 * The link itself is always included as the first content type, which keeps the result focused on
 * apps which can really open that download. A wildcard type is one of the probes as well.
 */
class DownloadManagerDiscovery(
    private val context: Context,
    private val appInfoCreator: AppInfoCreator,
) {
    /**
     * Returns the apps which can open [url] as [contentType]. At most one activity per package is
     * returned, in the order the probes found them.
     */
    fun findDownloadManagers(url: String, contentType: String?): List<ActivityAppInfo> {
        val packageManager = context.packageManager
        val uri = Uri.parse(url)
        val selfPackage = context.packageName
        val mimeTypes = (listOf(downloadIntentMimeType(contentType)) + PROBE_MIME_TYPES).distinct()
        val launchers = launcherComponents(packageManager)

        val byPackage = linkedMapOf<String, MutableList<ResolveInfo>>()
        for (mimeType in mimeTypes) {
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType)
            for (handler in queryIntentActivities(packageManager, intent)) {
                val activityInfo = handler.activityInfo ?: continue
                if (activityInfo.packageName == selfPackage) continue
                if (!activityInfo.exported) continue
                byPackage.getOrPut(activityInfo.packageName) { mutableListOf() }.add(handler)
            }
        }

        return byPackage.values.mapNotNull { handlers ->
            selectDownloadActivity(handlers, launchers)?.let { appInfoCreator.toActivityAppInfo(it, null) }
        }
    }

    /**
     * Discovery for settings screens where no link is being downloaded yet.
     */
    fun findDownloadManagers(): List<ActivityAppInfo> {
        return findDownloadManagers(url = DEFAULT_PROBE_URL, contentType = null)
    }

    @Suppress("DEPRECATION")
    private fun queryIntentActivities(
        packageManager: PackageManager,
        intent: Intent,
    ): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }

    /**
     * Every handler here matched a typed probe, so a package with both a launcher browser and a
     * separate download activity must launch the non-launcher download activity.
     */
    private fun selectDownloadActivity(
        handlers: List<ResolveInfo>,
        launchers: Set<ComponentName>,
    ): ResolveInfo? {
        return handlers.firstOrNull { handler ->
            val info = handler.activityInfo ?: return@firstOrNull false
            ComponentName(info.packageName, info.name) !in launchers
        } ?: handlers.firstOrNull()
    }

    private fun launcherComponents(packageManager: PackageManager): Set<ComponentName> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return queryIntentActivities(packageManager, intent)
            .mapNotNull { it.activityInfo?.let { info -> ComponentName(info.packageName, info.name) } }
            .toSet()
    }

    companion object {
        private const val DEFAULT_PROBE_URL = "https://example.com/file.bin"

        /**
         * MIME types probed for every download, mirroring the types Firefox queries.
         */
        val PROBE_MIME_TYPES = listOf(
            "application/octet-stream",
            "application/zip",
            "application/pdf",
            "application/vnd.android.package-archive",
            "video/mp4",
            "audio/mpeg",
            "image/jpeg",
            "*/*",
        )
    }
}

/**
 * Normalizes the content type used for the discovery intents. Unknown, empty and wildcard types map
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

private const val GENERIC_DOWNLOAD_MIME_TYPE = "application/octet-stream"

/**
 * A launchable activity which can receive a download intent.
 */
data class DownloadManagerActivity(
    val packageName: String,
    val activityName: String,
    val label: String? = null,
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
