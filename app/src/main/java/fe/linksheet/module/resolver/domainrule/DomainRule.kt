package fe.linksheet.module.resolver.domainrule

/**
 * A persisted "domain rule": open every link of [pattern] (and its subdomains) in [packageName].
 *
 * [kind], [sourcePackage] and [targetId] are optional extensions of the original v1 rule and are only
 * serialized when they differ from their defaults, so existing rules keep their exact bytes.
 */
data class DomainRule(
    val pattern: String,
    val packageName: String,
    val kind: RuleKind = RuleKind.Domain,
    val sourcePackage: String? = null,
    val targetId: String? = null,
)

/** The kind of host pattern a [DomainRule] matches with. */
enum class RuleKind {
    /** A host name, optionally with a leading "*." for subdomains only. */
    Domain,

    /** A regular expression matched against the host name. */
    Regex,
}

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
 * All rules matching [host], most specific (longest normalized pattern) first. Rules of the same length
 * are ordered by the shared rule order, so a wildcard wins over a bare domain.
 */
internal fun List<DomainRule>.matching(host: String): List<DomainRule> {
    if (host.isBlank()) return emptyList()
    val normalized = host.lowercase().removeSuffix(".")

    return filter { matchesHost(it.pattern.trim().lowercase(), normalized) }
        .sortedWith(compareRulePatterns)
}

/** The maximum number of rules read from a single preference value. */
private const val MaxRules = 2000

/** The maximum length of a rule pattern. Longer patterns are dropped. */
private const val MaxPatternLength = 200

/** A source package name is only accepted when it looks like a package name. */
private val sourcePackagePattern = Regex("^[A-Za-z0-9_.]+$")

/**
 * Parses the persisted form: one rule per line, "pattern|packageName" optionally followed by
 * "kind=...", "source=..." and "target=..." tokens.
 *
 * The first two fields are always the pattern and the package name, so rules written by older builds
 * (and rules read by older builds) stay valid. Unknown tokens are ignored, malformed lines are dropped
 * and the parser never throws.
 *
 * The pattern of a rule is validated as well, so a restored rule is always one the user could have
 * created: a host name the user interface would refuse and a regular expression outside the safe
 * subset are dropped instead of reaching the evaluator.
 */
internal fun parseDomainRules(raw: String?): List<DomainRule> {
    if (raw.isNullOrBlank()) return emptyList()

    val rules = mutableListOf<DomainRule>()
    for (line in raw.lineSequence()) {
        if (rules.size >= MaxRules) break

        val parts = line.trim().split('|')
        if (parts.size < 2) continue

        val pattern = parts[0].trim()
        val packageName = parts[1].trim()
        if (pattern.isEmpty() || packageName.isEmpty()) continue
        if (pattern.length > MaxPatternLength) continue

        var kind = RuleKind.Domain
        var sourcePackage: String? = null
        var targetId: String? = null

        for (token in parts.drop(2)) {
            val separator = token.indexOf('=')
            if (separator <= 0) continue

            val key = token.substring(0, separator).trim()
            val value = token.substring(separator + 1).trim()
            when (key) {
                "kind" -> kind = if (value == "regex") RuleKind.Regex else RuleKind.Domain
                "source" -> if (sourcePackagePattern.matches(value)) sourcePackage = value
                "target" -> if (value.isNotEmpty() && !value.contains('=')) targetId = value
            }
        }

        // A restored rule has to be one the user could have created: the pattern is checked the same
        // way the user interface checks it, so a crafted backup cannot install a rule that matches
        // every host or a pattern the matcher cannot run in linear time.
        val valid = when (kind) {
            RuleKind.Domain -> isDomainRulePatternValid(pattern)
            RuleKind.Regex -> validateHostRegex(pattern)
        }
        if (!valid) continue

        rules.add(
            DomainRule(
                pattern = pattern,
                packageName = packageName,
                kind = kind,
                sourcePackage = sourcePackage,
                targetId = targetId,
            )
        )
    }

    return rules
}

/**
 * Serializes rules as "pattern|packageName", one per line, appending the optional tokens only when they
 * are not the default. Rules without any token keep their original bytes.
 */
internal fun serializeDomainRules(rules: List<DomainRule>): String {
    return rules.joinToString(separator = "\n") { rule ->
        buildString {
            append(rule.pattern)
            append('|')
            append(rule.packageName)
            if (rule.kind == RuleKind.Regex) {
                append("|kind=regex")
            }
            rule.sourcePackage?.takeIf { it.isNotBlank() }?.let {
                append("|source=")
                append(it)
            }
            rule.targetId?.takeIf { it.isNotBlank() }?.let {
                append("|target=")
                append(it)
            }
        }
    }
}