package fe.linksheet.module.resolver.urlcleaner

/**
 * Query parameter names which never change what a page shows, only who opened it.
 * Matched case-insensitively, everything else is left byte-for-byte as it was.
 */
private val TRACKING_PARAMETERS = setOf(
    "utm_source",
    "utm_medium",
    "utm_campaign",
    "utm_term",
    "utm_content",
    "utm_id",
    "fbclid",
    "gclid",
    "dclid",
    "gbraid",
    "wbraid",
    "msclkid",
    "yclid",
    "twclid",
    "ttclid",
    "mc_cid",
    "mc_eid",
    "igshid",
    "_hsenc",
    "_hsmi",
)

/**
 * Removes known tracking parameters from [url].
 *
 * Host, path, fragment and the order and encoding of the kept parameters are preserved.
 * Returns [url] unchanged when there is nothing to remove.
 */
fun cleanUrl(url: String): String {
    val queryStart = url.indexOf('?')
    if (queryStart == -1) return url

    val fragmentStart = url.indexOf('#', startIndex = queryStart + 1)
    val queryEnd = if (fragmentStart == -1) url.length else fragmentStart
    val query = url.substring(queryStart + 1, queryEnd)
    if (query.isEmpty()) return url

    val parameters = query.split('&')
    val kept = parameters.filterNot { parameter ->
        parameter.substringBefore('=').lowercase() in TRACKING_PARAMETERS
    }

    if (kept.size == parameters.size) return url

    val prefix = url.substring(0, queryStart)
    val fragment = if (fragmentStart == -1) "" else url.substring(fragmentStart)
    if (kept.isEmpty()) return prefix + fragment

    return prefix + "?" + kept.joinToString("&") + fragment
}
