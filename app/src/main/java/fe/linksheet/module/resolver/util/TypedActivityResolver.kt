package fe.linksheet.module.resolver.util

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.MimeTypeMap

/**
 * Resolves the activities that handle [uri] with its MIME type, using the same
 * ACTION_VIEW + setDataAndType query the downloader discovery uses.
 *
 * Returns null when the MIME type is unknown or empty: callers then skip role
 * splitting entirely. Returns an empty set when the MIME type is known but no
 * activity matched it.
 */
internal fun resolveTypedActivityComponents(
    packageManager: PackageManager,
    uri: Uri,
): Set<ComponentName>? {
    if (uri.scheme != "http" && uri.scheme != "https") return null

    val mimeType = mimeTypeFor(uri) ?: return null
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType)

    return packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        .mapNotNull { resolveInfo ->
            resolveInfo.activityInfo?.let { ComponentName(it.packageName, it.name) }
        }
        .toSet()
}

private fun mimeTypeFor(uri: Uri): String? {
    val extension = uri.lastPathSegment
        ?.substringAfterLast('.', missingDelimiterValue = "")
        ?.lowercase()
        ?.takeIf { it.isNotBlank() }
        ?: return null

    return MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(extension)
        ?.takeIf { it.isNotBlank() }
}
