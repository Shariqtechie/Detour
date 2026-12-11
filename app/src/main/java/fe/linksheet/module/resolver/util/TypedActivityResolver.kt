@file:Suppress("DEPRECATION")

package fe.linksheet.module.resolver.util

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import app.linksheet.feature.downloader.core.DownloadManagerDiscovery

/** Facts about the intent filter an activity used to resolve a plain web link. */
data class PlainActivityFact(
    val schemes: Set<String>,
    val hasDataTypeFilter: Boolean,
    val browsable: Boolean,
)

/** Plain http/https VIEW resolution with the matched intent filter attached. */
internal fun resolvePlainActivityFacts(
    packageManager: PackageManager,
    uri: Uri,
): Map<ComponentName, PlainActivityFact>? {
    if (!isWebLink(uri)) return null

    val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
    val flags = PackageManager.MATCH_ALL or PackageManager.GET_RESOLVED_FILTER
    return packageManager.queryIntentActivities(intent, flags)
        .mapNotNull { resolveInfo ->
            val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
            val component = ComponentName(activityInfo.packageName, activityInfo.name)
            component to plainFact(resolveInfo.filter)
        }
        .toMap()
}

/** The MAIN/LAUNCHER activities visible to the package manager. */
internal fun resolveLauncherComponents(packageManager: PackageManager): Set<ComponentName> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .mapNotNull { resolveInfo ->
            resolveInfo.activityInfo?.let { ComponentName(it.packageName, it.name) }
        }
        .toSet()
}

/**
 * Typed ACTION_VIEW probe. A `* / *` wildcard matches every MIME-declaring filter; if it finds
 * nothing, the downloader discovery probe MIME list is used instead. No URL extension is used.
 * Returns null for non-web links, which disables role splitting.
 */
internal fun resolveTypedActivityComponents(
    packageManager: PackageManager,
    uri: Uri,
): Set<ComponentName>? {
    if (!isWebLink(uri)) return null

    val wildcard = queryTyped(packageManager, uri, "*/*")
    if (wildcard.isNotEmpty()) return wildcard

    return DownloadManagerDiscovery.PROBE_MIME_TYPES
        .asSequence()
        .filter { it != "*/*" }
        .flatMap { queryTyped(packageManager, uri, it).asSequence() }
        .toSet()
}

private fun queryTyped(
    packageManager: PackageManager,
    uri: Uri,
    mimeType: String,
): Set<ComponentName> {
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType)
    val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.GET_RESOLVED_FILTER
    return packageManager.queryIntentActivities(intent, flags)
        .mapNotNull { resolveInfo ->
            resolveInfo.activityInfo?.let { ComponentName(it.packageName, it.name) }
        }
        .toSet()
}

private fun plainFact(filter: IntentFilter?): PlainActivityFact {
    if (filter == null) {
        return PlainActivityFact(schemes = emptySet(), hasDataTypeFilter = false, browsable = false)
    }

    val schemes = (0 until filter.countDataSchemes())
        .mapNotNull { filter.getDataScheme(it) }
        .toSet()
    return PlainActivityFact(
        schemes = schemes,
        hasDataTypeFilter = filter.countDataTypes() > 0,
        browsable = filter.hasCategory(Intent.CATEGORY_BROWSABLE),
    )
}

private fun isWebLink(uri: Uri): Boolean = uri.scheme == "http" || uri.scheme == "https"
