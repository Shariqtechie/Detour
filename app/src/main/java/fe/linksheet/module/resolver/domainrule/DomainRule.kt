package fe.linksheet.module.resolver.domainrule

/**
 * A persisted "domain rule": open every link of [pattern] (and its subdomains) in [packageName].
 */
data class DomainRule(
    val pattern: String,
    val packageName: String,
)

/** Lowercased host name without the optional leading "*." marker. */
internal fun DomainRule.normalizedPattern(): String = pattern.lowercase().removePrefix("*.")

/** A leading "*." means "subdomains only". */
internal val DomainRule.isWildcard: Boolean
    get() = pattern.startsWith("*.")

private val hostLabel = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$")

private val hostPattern = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)*$")

/**
 * Validates a rule pattern: an optional leading "*." followed by a plausible host name.
 * Rejects schemes, paths, query strings, ports, spaces and stray wildcards.
 */
fun isDomainRulePatternValid(pattern: String): Boolean {
    if (pattern.isBlank()) return false

    val normalized = pattern.trim().lowercase()
    if (normalized.any { it in ":/?#@ \t" }) return false

    val base = normalized.removePrefix("*.")
    if (base.isBlank()) return false
    if (!hostPattern.matches(base)) return false

    val labels = base.split('.')
    if (labels.size < 2 && base != "localhost") return false
    if (labels.any { it.length > 63 || !hostLabel.matches(it) }) return false

    return true
}

/**
 * `example.com` matches example.com and all of its subdomains, `*.example.com` only its subdomains.
 * A leading "www." on either side is ignored when it is the only difference.
 */
internal fun matchesHost(pattern: String, host: String): Boolean {
    val wildcard = pattern.startsWith("*.")
    val base = pattern.removePrefix("*.")

    val normalizedHost = host.lowercase().removeSuffix(".")
    if (base == normalizedHost) return !wildcard
    if (normalizedHost.endsWith(".$base")) return true

    // A leading "www." typed in the pattern by mistake does not exclude the bare domain
    if (base.startsWith("www.") && normalizedHost == base.removePrefix("www.")) return !wildcard

    return false
}

/**
 * All rules matching [host], most specific (longest normalized pattern) first.
 */
internal fun List<DomainRule>.matching(host: String): List<DomainRule> {
    if (host.isBlank()) return emptyList()
    val normalized = host.lowercase().removeSuffix(".")

    return filter { matchesHost(it.pattern.trim().lowercase(), normalized) }
        .sortedByDescending { it.normalizedPattern().length }
}

/**
 * Parses the persisted form: one rule per line, "pattern|packageName".
 */
internal fun parseDomainRules(raw: String?): List<DomainRule> {
    if (raw.isNullOrBlank()) return emptyList()

    return raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size < 2) return@mapNotNull null
            val pattern = parts[0].trim()
            val packageName = parts[1].trim()
            if (pattern.isEmpty() || packageName.isEmpty()) return@mapNotNull null
            DomainRule(pattern, packageName)
        }
        .toList()
}

/** Serializes rules as "pattern|packageName", one per line. */
internal fun serializeDomainRules(rules: List<DomainRule>): String {
    return rules.joinToString(separator = "\n") { "${it.pattern}|${it.packageName}" }
}