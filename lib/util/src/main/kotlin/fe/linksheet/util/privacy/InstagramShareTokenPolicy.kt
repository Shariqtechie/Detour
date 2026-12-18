package fe.linksheet.util.privacy

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Privacy policy for Instagram share-token URLs.
 *
 * This policy is intentionally broader than the HTTPS-only share-link resolver. It recognizes both
 * HTTP and HTTPS share-token paths so unresolved tokens are still kept out of generic logs,
 * caches, and automatic network stages.
 */
object InstagramShareTokenPolicy {
    private val SharePath = Regex(
        "^/share/(?:(?:p|reel)/[A-Za-z0-9_-]+|(?!(?:p|reel)/?$)[A-Za-z0-9_-]+)/?$",
        RegexOption.IGNORE_CASE,
    )
    private val AllowedSchemes = setOf("http", "https")
    private val AllowedHosts = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
    )
    private val UrlCandidate = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val TrailingPunctuation = setOf('.', ',', ';', ':', ')', ']', '}')

    /**
     * Returns the canonical decoded path for an allowlisted Instagram HTTP(S) URL.
     *
     * OkHttp applies the same dot-segment canonicalization used by the HTTP client, so equivalent
     * path spellings cannot bypass privacy checks before a request is sent.
     */
    fun canonicalPath(url: String): String? {
        return parse(url)?.path
    }

    /** Returns true when [url] contains an Instagram share-token path. */
    fun containsToken(url: String): Boolean {
        val parsed = parse(url) ?: return false
        return SharePath.matches(parsed.path)
    }

    /**
     * Replaces an Instagram share token with a stable placeholder.
     *
     * The scheme, host, and share-link kind are retained for diagnostics. Query parameters and
     * fragments are discarded because they can also contain link-specific data.
     */
    fun redactUrl(url: String): String {
        val parsed = parse(url) ?: return url
        if (!SharePath.matches(parsed.path)) return url

        val lowerPath = parsed.path.lowercase()
        val kind = when {
            lowerPath.startsWith("/share/p/") -> "p"
            lowerPath.startsWith("/share/reel/") -> "reel"
            else -> null
        }
        val prefix = kind?.let { "/share/$it" } ?: "/share"

        return "${parsed.scheme}://${parsed.host}$prefix/<redacted>"
    }

    /** Redacts share-token URLs embedded in an otherwise free-form log message. */
    fun redactText(text: String): String {
        return UrlCandidate.replace(text) { match -> redactCandidate(match.value) }
    }

    private fun redactCandidate(candidate: String): String {
        var end = candidate.length
        while (end > 0 && candidate[end - 1] in TrailingPunctuation) {
            end--
        }

        val url = candidate.substring(0, end)
        val suffix = candidate.substring(end)
        return if (containsToken(url)) redactUrl(url) + suffix else candidate
    }

    private data class ParsedUrl(
        val scheme: String,
        val host: String,
        val path: String,
    )

    private fun parse(url: String): ParsedUrl? {
        val httpUrl = url.toHttpUrlOrNull() ?: return null

        val scheme = httpUrl.scheme.lowercase()
        if (scheme !in AllowedSchemes) return null

        // A single trailing root label denotes the same DNS host. Normalize exactly one label so
        // privacy guards also cover literal and percent-encoded trailing-dot spellings without
        // admitting other Instagram subdomains or unrelated hosts.
        val host = httpUrl.host.removeSuffix(".").lowercase()
        if (host !in AllowedHosts) return null

        val canonicalPath = httpUrl.pathSegments.joinToString(separator = "/", prefix = "/")
        return ParsedUrl(scheme, host, canonicalPath)
    }
}
