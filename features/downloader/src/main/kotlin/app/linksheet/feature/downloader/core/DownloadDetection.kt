package app.linksheet.feature.downloader.core

import fe.mimetype.KnownMimeTypes
import fe.std.uri.StdUrl

/**
 * Extensions which make a link look like a file download regardless of what the server answers.
 * Media, archives, installers, documents, disk images and the like.
 */
private val downloadExtensions = setOf(
    // archives
    "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst",
    // installers / packages
    "apk", "apks", "xapk", "aab", "exe", "msi", "deb", "rpm", "appimage", "dmg", "pkg",
    // documents
    "pdf", "epub", "mobi", "azw3", "doc", "docx", "odt", "rtf", "txt", "md",
    "xls", "xlsx", "ods", "csv", "ppt", "pptx", "odp",
    // media
    "mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac", "wma", "mid", "midi",
    "mp4", "m4v", "webm", "mov", "avi", "mkv", "wmv", "flv", "3gp", "mpeg", "mpg",
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "avif", "heic", "tiff", "ico",
    // data / other
    "json", "xml", "torrent", "srt", "vtt", "ass", "ttf", "otf", "woff", "woff2",
    "db", "sqlite", "iso", "img", "bin", "cue", "log", "bak"
)

/**
 * Content types which are served by web pages and are therefore never treated as a download.
 */
private val pageContentTypes = setOf(
    "text/html", "application/xhtml+xml", "text/plain", "application/json",
    "text/json", "application/xml", "text/xml", "application/javascript",
    "text/javascript", "application/x-javascript", "image/svg+xml"
)

private fun String.lastExtension(): String? =
    substringAfterLast('.', "").trim().takeIf { it.isNotEmpty() && it.length <= 10 }

/** Extension of the last path segment. Null when the segment has no extension. */
internal fun StdUrl.fileExtension(): String? = pathSegments.lastOrNull()?.lastExtension()

/**
 * Instant, offline decision: does the URL path end in a well known file extension?
 * When the path has no extension, a query parameter value such as `file=a.zip` also counts.
 */
internal fun isDownloadUrlPath(url: StdUrl): Boolean {
    val extension = url.fileExtension()?.lowercase()
    if (extension != null) return extension in downloadExtensions

    return url.queryParams.any { (_, value) ->
        value?.lastExtension()?.lowercase() in downloadExtensions
    }
}

/**
 * Decides from response headers whether the response is a file to download.
 * Content-Disposition always wins, then a non-page content type.
 */
internal fun isDownloadHeaders(
    contentDispositionAttachment: Boolean,
    contentType: String?,
    contentLength: Long?,
): Boolean {
    if (contentDispositionAttachment) return true

    val normalized = contentType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase()
        ?: return false

    if (normalized == "application/octet-stream") return true
    if (normalized in pageContentTypes) return false

    return KnownMimeTypes.getExtensionsForMimeTypeOrNull(normalized) != null
}

/** File name derived from the response headers, falling back to the URL. */
internal fun fileNameFromHeaders(
    contentDispositionFileName: String?,
    contentType: String?,
    url: StdUrl,
): String {
    if (!contentDispositionFileName.isNullOrBlank()) return contentDispositionFileName

    val extension = contentType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase()
        ?.let { type ->
            when (type) {
                "application/octet-stream" -> null
                in pageContentTypes -> null
                else -> KnownMimeTypes.getExtensionsForMimeTypeOrNull(type)?.firstOrNull()
            }
        }

    val lastSegment = url.pathSegments.lastOrNull()?.takeIf { it.isNotEmpty() } ?: "download"

    if (extension == null) return lastSegment
    if (lastSegment.endsWith(".$extension", ignoreCase = true)) return lastSegment

    return "$lastSegment.$extension"
}

/** Formats the MIME type for the DownloadManager request; falls back to a generic binary type. */
internal fun downloadMimeType(contentType: String?): String {
    val normalized = contentType?.substringBefore(';')?.trim()?.lowercase()
    if (normalized.isNullOrEmpty()) return OCTET_STREAM
    if (normalized in pageContentTypes) return OCTET_STREAM
    return normalized
}

/** MIME type for a detected download, derived from its file name. Never null. */
public fun downloadMimeTypeForFileName(fileName: String?): String {
    val extension = fileName
        ?.substringAfterLast('.', "")
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() }
    return downloadMimeType(extension?.let { KnownMimeTypes.getMimeTypeForExtensionOrNull(it) })
}

private const val OCTET_STREAM = "application/octet-stream"