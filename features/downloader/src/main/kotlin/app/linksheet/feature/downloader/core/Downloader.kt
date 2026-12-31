package app.linksheet.feature.downloader.core

import app.linksheet.feature.downloader.core.DownloadCheckResult.Downloadable
import fe.linksheet.extension.ktor.contentDisposition
import fe.linksheet.util.TtlLruCache
import fe.linksheet.util.mime.MimeType
import fe.linksheet.util.privacy.InstagramShareTokenPolicy
import fe.linksheet.web.ContentDispositionHelper
import fe.mimetype.KnownMimeTypes
import fe.std.result.getOrNull
import fe.std.result.isFailure
import fe.std.result.tryCatch
import fe.std.uri.StdUrl
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.headers
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeoutOrNull

sealed interface DownloadCheckResult {
    class Downloadable(val fileName: String, val contentType: String? = null) : DownloadCheckResult

    data object NonDownloadable : DownloadCheckResult
    data object MimeTypeDetectionFailed : DownloadCheckResult
}

fun DownloadCheckResult.isDownloadable() = this is Downloadable

class Downloader(
    private val client: HttpClient
) {
    /**
     * Download checks cost a network roundtrip, so the answer is remembered for
     * a while: opening the same link again does not ask the server a second
     * time. Only definitive answers are cached, a check which could not be
     * completed is tried again the next time.
     */
    private val checkCache = TtlLruCache<String, DownloadCheckResult>(
        maxSize = 32,
        ttlMillis = CACHE_TTL_MS,
    )

    fun checkIsNonHtmlFileEnding(url: StdUrl): DownloadCheckResult {
        if (InstagramShareTokenPolicy.containsToken(url.toString())) {
            return DownloadCheckResult.MimeTypeDetectionFailed
        }

        val lastSegment = url.pathSegments.lastOrNull() ?: return DownloadCheckResult.MimeTypeDetectionFailed
        val [fileNameOnly, extension] = getFileNameAndExtension(lastSegment)
        if (extension == null) return DownloadCheckResult.MimeTypeDetectionFailed

        val mimeType = KnownMimeTypes.getMimeTypeForExtensionOrNull(extension)
            ?: return DownloadCheckResult.MimeTypeDetectionFailed
        if (mimeType == MimeType.TEXT_HTML) return DownloadCheckResult.NonDownloadable
        return Downloadable("$fileNameOnly.$extension", mimeType)
    }

    suspend fun isNonHtmlContentUri(url: StdUrl, requestTimeout: Int): DownloadCheckResult {
        if (InstagramShareTokenPolicy.containsToken(url.toString())) {
            return DownloadCheckResult.NonDownloadable
        }

        val result = tryCatch {
            client.get(urlString = url.toString()) {
                timeout {
                    requestTimeoutMillis = timeoutMillis(requestTimeout)
                }
            }
        }

        if (result.isFailure()) return DownloadCheckResult.NonDownloadable
        val value = result.value
        if (!value.status.isSuccess()) return DownloadCheckResult.NonDownloadable

        return value.findFileName() ?: DownloadCheckResult.NonDownloadable
    }

    /**
     * The answer of the last check for [url], if it was made recently. Lets
     * the caller show the result right away instead of checking again.
     */
    fun cachedDownloadCheck(url: StdUrl): DownloadCheckResult? {
        if (InstagramShareTokenPolicy.containsToken(url.toString())) return null
        return checkCache.get(url.toString())
    }

    /**
     * Detects whether [url] serves a file. An instant URL path check runs first, then a HEAD request
     * (falling back to a one byte ranged GET when HEAD is rejected) inside the configured request timeout.
     * Never downloads the body. The answer is cached, so the same link is not checked
     * against the server again.
     */
    suspend fun checkIsDownloadable(url: StdUrl, requestTimeout: Int = 15): DownloadCheckResult {
        if (InstagramShareTokenPolicy.containsToken(url.toString())) {
            return DownloadCheckResult.NonDownloadable
        }

        val key = url.toString()
        checkCache.get(key)?.let { return it }

        val result = checkIsDownloadableUncached(url, requestTimeout)
        if (result != null) checkCache.put(key, result)

        return result ?: DownloadCheckResult.NonDownloadable
    }

    /**
     * Returns null when the server could not be asked, either because the request failed, timed out
     * or answered with an error status. Such an answer is not cached, so the next check can try
     * again instead of remembering a wrong result.
     */
    private suspend fun checkIsDownloadableUncached(url: StdUrl, requestTimeout: Int): DownloadCheckResult? {
        if (isDownloadUrlPath(url)) {
            val fileName = url.pathSegments.lastOrNull() ?: "download"
            return Downloadable(fileName, downloadMimeTypeForFileName(fileName))
        }

        return withTimeoutOrNull(timeoutMillis(requestTimeout)) {
            val response = headOrRangeGet(url, requestTimeout) ?: return@withTimeoutOrNull null
            if (!response.status.isSuccess()) return@withTimeoutOrNull null

            val header = response.contentDisposition()
            val fileName = header?.let { ContentDispositionHelper.getFileName(it) }
            val isAttachment = header != null &&
                (header.disposition.equals("attachment", ignoreCase = true) || fileName != null)
            val contentType = response.contentType()?.withoutParameters()?.toString()

            if (!isDownloadHeaders(isAttachment, contentType, null)) {
                return@withTimeoutOrNull DownloadCheckResult.NonDownloadable
            }

            Downloadable(fileNameFromHeaders(fileName, contentType, url), contentType)
        }
    }

    /**
     * HEAD first; servers which reject HEAD (405/501) are re-queried with a one byte range GET, reading
     * headers only. Returns null when neither request could be made.
     */
    private suspend fun headOrRangeGet(url: StdUrl, requestTimeout: Int): HttpResponse? {
        val head = tryCatch {
            client.head(urlString = url.toString()) {
                timeout {
                    requestTimeoutMillis = timeoutMillis(requestTimeout)
                }
            }
        }
        if (head.isFailure()) return null

        val response = head.value
        if (response.status.value !in 405..405 && response.status.value !in 501..501) {
            return response
        }

        return tryCatch {
            client.get(urlString = url.toString()) {
                timeout {
                    requestTimeoutMillis = timeoutMillis(requestTimeout)
                }
                headers { append("Range", "bytes=0-0") }
            }
        }.getOrNull()
    }

    private fun getFileNameAndExtension(fileName: String): Pair<String, String?> {
        val foundExtension = KnownMimeTypes.findKnownExtensions(fileName).firstOrNull()
        if (foundExtension != null) {
            return foundExtension.fileNameOnly to foundExtension.extension
        }

        return fileName to null
    }

    internal fun HttpResponse.findFileName(): Downloadable? {
        val contentType = contentType()?.withoutParameters()?.toString()
        val contentDispositionFileName = contentDisposition()?.let { ContentDispositionHelper.getFileName(it) }
        if (contentDispositionFileName != null) {
            return Downloadable(contentDispositionFileName, contentType)
        }

        if (contentType == MimeType.TEXT_HTML) return null

        val contentTypeExtension = contentType?.let {
            KnownMimeTypes.getExtensionsForMimeTypeOrNull(it)?.firstOrNull()
        }

        val lastSegment = request.url.segments.lastOrNull() ?: return null
        val [fileNameOnly, segmentExtension] = getFileNameAndExtension(lastSegment)
        if (segmentExtension != null) {
            if (contentTypeExtension != null && contentTypeExtension != segmentExtension) {
                return Downloadable("$fileNameOnly.$contentTypeExtension", contentType)
            }

            return Downloadable("$fileNameOnly.$segmentExtension", contentType)
        }

        if (contentTypeExtension != null) {
            return Downloadable("$lastSegment.$contentTypeExtension", contentType)
        }

        return Downloadable(lastSegment, contentType)
    }

    private fun timeoutMillis(requestTimeout: Int): Long =
        (requestTimeout * 1000L).takeIf { it > 0L } ?: HttpTimeoutConfig.INFINITE_TIMEOUT_MS

    private companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
    }
}