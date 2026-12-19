package app.linksheet.feature.engine.core.resolver

import fe.linksheet.extension.ktor.urlString
import fe.linksheet.util.privacy.InstagramShareTokenPolicy
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.head
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import java.net.URI
import java.net.URISyntaxException

private val InstagramCanonicalPath = Regex("^/(p|reel)/([A-Za-z0-9_-]+)/?$")

/**
 * Returns true only for the Instagram share-link forms handled by this feature.
 *
 * The host allowlist is exact: `instagram.com`, `www.instagram.com`, and
 * `m.instagram.com`. Userinfo, explicit ports, non-HTTPS schemes, and other hosts are rejected.
 */
fun isInstagramShareLink(url: String): Boolean {
    if (url.toValidatedUri() == null) return false
    return InstagramShareTokenPolicy.containsToken(url)
}

/**
 * Converts an allowlisted Instagram post or reel URL to its canonical lowercase form.
 *
 * The query string and fragment are intentionally discarded. The final path must be exactly
 * `/p/<code>` or `/reel/<code>`; login pages and arbitrary Instagram paths are rejected.
 */
fun toCanonicalInstagramUrl(url: String): String? {
    if (url.toValidatedUri() == null) return null
    val canonicalPath = InstagramShareTokenPolicy.canonicalPath(url) ?: return null
    val match = InstagramCanonicalPath.matchEntire(canonicalPath) ?: return null
    val kind = match.groupValues[1].lowercase()
    val code = match.groupValues[2]
    return "https://www.instagram.com/$kind/$code/"
}

class InstagramShareLinkResolver(
    private val client: HttpClient,
    private val requestTimeoutMillis: () -> Long = { MAX_REQUEST_TIMEOUT_MILLIS },
) {
    companion object {
        /** Keeps a slow Instagram redirect from holding up the sheet for the full redirect timeout. */
        const val MAX_REQUEST_TIMEOUT_MILLIS = 5_000L
    }
    /**
     * Resolves an Instagram share link to a canonical post or reel URL.
     *
     * Any network, timeout, redirect, or validation failure leaves the input URL unchanged so
     * normal link resolution can continue.
     */
    suspend fun resolve(url: String): String {
        if (!isInstagramShareLink(url)) return url

        val timeoutMillis = requestTimeoutMillis().takeIf { it > 0 }
            ?: HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        return try {
            client.head(url) {
                configureHeaders()
                timeout {
                    requestTimeoutMillis = timeoutMillis
                    connectTimeoutMillis = timeoutMillis
                    socketTimeoutMillis = timeoutMillis
                }
            }.let { response ->
                if (response.status.value !in 200..299) return@let url

                val location = response.headers[HttpHeaders.Location]
                val candidate = if (location != null) {
                    runCatching { URI(url).resolve(location).toString() }.getOrNull()
                } else {
                    response.urlString()
                }

                candidate?.let(::toCanonicalInstagramUrl) ?: url
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            url
        }
    }
}

private fun String.toValidatedUri(): URI? {
    val uri = try {
        URI(this)
    } catch (_: URISyntaxException) {
        return null
    }

    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (uri.rawUserInfo != null || uri.port != -1) return null
    if (uri.host?.lowercase() !in InstagramHosts) return null
    return uri
}

private val InstagramHosts = setOf(
    "instagram.com",
    "www.instagram.com",
    "m.instagram.com",
)
