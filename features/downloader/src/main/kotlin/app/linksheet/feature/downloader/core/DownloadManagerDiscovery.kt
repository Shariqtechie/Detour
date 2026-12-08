package app.linksheet.feature.downloader.core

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
