package fe.linksheet.module.resolver.domainrule

import java.net.IDN

/**
 * The longest host a regular expression is matched against. A host name is at most 253 characters
 * long, so a longer host is never matched by a regular expression.
 */
private const val MaxRegexHostLength = 253

/**
 * A routing query: the host of the link, the app that sent it and the packages that can handle it.
 *
 * [sourcePackage] is null when the source is unknown (share sheet, clipboard tile or Detour itself).
 * [viablePackages] holds the packages that can actually handle this exact link, which is what makes a
 * rule "viable" - a rule pointing at an app that is not installed or cannot open the link never wins.
 *
 * [fallbackBrowser] is the global fallback browser. It is only used when a rule matched but none of
 * the matched rules had a usable target; it never applies to a link no rule applies to.
 */
data class RuleQuery(
    val host: String?,
    val sourcePackage: String?,
    val viablePackages: Set<String>,
    val fallbackBrowser: String? = null,
)

/** What happened to a single rule while the rules were evaluated. */
sealed interface RuleOutcome {
    /** The rule that won. */
    data class Applied(
        val rule: DomainRule,
        val target: RuleTarget?,
        val effectivePackage: String,
        val specificity: Int,
        val reason: String,
    ) : RuleOutcome

    /** The rule was considered but did not win. */
    data class Skipped(val rule: DomainRule, val reason: SkipReason) : RuleOutcome

    /** No rule matched the link. */
    data object NoMatch : RuleOutcome
}

/** Why a rule was skipped. */
enum class SkipReason {
    /** The rule matched, but its target is not installed or cannot handle this link. */
    TargetNotViable,

    /** The rule only applies to another source app. */
    ScopedToOtherSource,

    /** The rule is a regular expression that is not safe to use, so it is never compiled. */
    InvalidRegex,

    /** The rule is a regular expression and the host does not match it. */
    NoMatch,

    /** The link is not a web link, so no rule can apply to it. */
    NotViableScheme,
}

/**
 * The result of evaluating every rule against a [RuleQuery].
 *
 * [considered] keeps every step that was taken, in the order the steps were taken, so the decision can
 * be explained later. [hasMatchedRule] is true when a rule matched the host and the source app, even
 * when its target was not viable - that is the difference between "no rule applies" and "the rule
 * applies but its app is gone".
 */
data class Evaluation(
    val applied: RuleOutcome.Applied?,
    val considered: List<RuleOutcome>,
    val hasMatchedRule: Boolean,
)

/**
 * Decides which rule wins for [query].
 *
 * The order is fixed so that the same link and source always produce the same decision: a rule scoped
 * to the source app beats an unscoped rule, domain rules beat regex rules, the longest pattern wins, a
 * wildcard beats a bare domain of the same length, and the raw pattern and then the target key break
 * the remaining ties. The first viable rule wins; a rule whose target is not viable is skipped and the
 * next rule is tried, so a missing app never ends in a dead end. When every matched rule had an
 * unusable target, the global fallback browser takes over - but only for a link a rule applies to.
 *
 * A regular expression is matched against the normalized host only, and only when it belongs to the
 * safe subset of [validateHostRegex]. A pattern outside that subset is skipped instead of compiled, so
 * it can neither hang nor throw while the sheet waits.
 *
 * [RuleQuery.sourcePackage] comes from the intent referrer, which any app can spoof. It is therefore
 * only used to rank rules, never to widen what a rule may do.
 */
fun evaluate(query: RuleQuery, rules: List<DomainRule>, targets: List<RuleTarget>): Evaluation {
    val host = query.host?.let { normalizeHost(it) }
    if (host.isNullOrBlank() || rules.isEmpty()) {
        return Evaluation(
            applied = null,
            considered = listOf(RuleOutcome.NoMatch),
            hasMatchedRule = false,
        )
    }

    // A regular expression is only matched against a host of a valid length, so no link can make the
    // matcher work on an unbounded input.
    val regexHost = host.takeIf { it.length <= MaxRegexHostLength }

    val targetsById = targets.associateBy { it.id }
    val considered = mutableListOf<RuleOutcome>()
    var applied: RuleOutcome.Applied? = null
    var hasMatchedRule = false
    var firstUnviableRule: DomainRule? = null

    for (rule in rules.sortedWith(ruleComparator(query.sourcePackage))) {
        if (rule.kind == RuleKind.Domain && !matchesHost(rule.pattern.trim().lowercase(), host)) continue

        if (!scopeMatches(rule, query.sourcePackage)) {
            considered += RuleOutcome.Skipped(rule, SkipReason.ScopedToOtherSource)
            continue
        }

        if (rule.kind == RuleKind.Regex) {
            // The pattern is only compiled when it is safe to use, so an invalid pattern is skipped
            // instead of reaching the matcher.
            val pattern = compileHostRegex(rule.pattern)
            when {
                pattern == null -> {
                    considered += RuleOutcome.Skipped(rule, SkipReason.InvalidRegex)
                    continue
                }
                regexHost == null || !pattern.matcher(regexHost).matches() -> {
                    considered += RuleOutcome.Skipped(rule, SkipReason.NoMatch)
                    continue
                }
            }
        }

        val target = rule.targetId?.let { targetsById[it] }
        val effectivePackage = target?.packageName ?: rule.packageName
        if (effectivePackage !in query.viablePackages) {
            considered += RuleOutcome.Skipped(rule, SkipReason.TargetNotViable)
            if (firstUnviableRule == null) firstUnviableRule = rule
            hasMatchedRule = true
            continue
        }

        val winner = RuleOutcome.Applied(
            rule = rule,
            target = target,
            effectivePackage = effectivePackage,
            specificity = ruleSpecificity(rule),
            reason = appliedReason(rule, target),
        )
        considered += winner
        applied = winner
        hasMatchedRule = true
        break
    }

    if (considered.isEmpty()) {
        return Evaluation(
            applied = null,
            considered = listOf(RuleOutcome.NoMatch),
            hasMatchedRule = false,
        )
    }

    // The cascade is rule -> fallback browser -> normal candidate list. The fallback only replaces the
    // target of a rule that matched but whose app is gone: a link no rule applies to is never handed to
    // the fallback, and the fallback never fires when it cannot open the link itself.
    if (applied == null && hasMatchedRule) {
        val fallback = query.fallbackBrowser?.takeIf { it.isNotBlank() }
        val unavailableRule = firstUnviableRule
        if (fallback != null &&
            unavailableRule != null &&
            fallback != query.sourcePackage &&
            fallback in query.viablePackages
        ) {
            val winner = RuleOutcome.Applied(
                rule = unavailableRule,
                target = null,
                effectivePackage = fallback,
                specificity = ruleSpecificity(unavailableRule),
                reason = "fallback browser (rule target unavailable: ${unavailableRule.pattern})",
            )
            considered += winner
            applied = winner
        }
    }

    return Evaluation(applied = applied, considered = considered, hasMatchedRule = hasMatchedRule)
}

/**
 * Orders rules by pattern specificity. The source scope is not part of it, because the scope depends on
 * the link being resolved.
 */
internal val compareRulePatterns: Comparator<DomainRule> = compareBy<DomainRule> { kindRank(it) }
    .thenByDescending { patternSpecificity(it) }
    .thenBy { wildcardRank(it) }
    .thenBy { it.pattern }
    .thenBy { it.targetId ?: it.packageName }

private fun ruleComparator(sourcePackage: String?): Comparator<DomainRule> {
    return compareBy<DomainRule> { scopeRank(it, sourcePackage) }.then(compareRulePatterns)
}

/** A rule scoped to the source app wins over an unscoped rule, which wins over another app's rule. */
private fun scopeRank(rule: DomainRule, sourcePackage: String?): Int = when {
    rule.sourcePackage == null -> 1
    rule.sourcePackage == sourcePackage -> 0
    else -> 2
}

/** An unscoped rule applies to every source, a scoped rule only to the app it was scoped to. */
private fun scopeMatches(rule: DomainRule, sourcePackage: String?): Boolean {
    return rule.sourcePackage == null || rule.sourcePackage == sourcePackage
}

private fun kindRank(rule: DomainRule): Int = when (rule.kind) {
    RuleKind.Domain -> 0
    RuleKind.Regex -> 1
}

/** The length of the pattern without the wildcard marker. Regex patterns have no meaningful length. */
private fun patternSpecificity(rule: DomainRule): Int = when (rule.kind) {
    RuleKind.Domain -> rule.normalizedPattern().length
    RuleKind.Regex -> 0
}

/** The specificity of a rule that was applied: the length of the pattern it matches with. */
private fun ruleSpecificity(rule: DomainRule): Int = when (rule.kind) {
    RuleKind.Domain -> rule.normalizedPattern().length
    RuleKind.Regex -> rule.pattern.length
}

/** A wildcard rule is more specific than a bare domain of the same length. */
private fun wildcardRank(rule: DomainRule): Int = when (rule.kind) {
    RuleKind.Domain -> if (rule.isWildcard) 0 else 1
    RuleKind.Regex -> 0
}

/** Lowercases the host, drops a trailing dot and converts an internationalized host to ASCII. */
private fun normalizeHost(host: String): String {
    val normalized = host.trim().lowercase().removeSuffix(".")
    if (normalized.isEmpty()) return normalized

    return try {
        IDN.toASCII(normalized)
    } catch (_: IllegalArgumentException) {
        normalized
    }
}

private fun appliedReason(rule: DomainRule, target: RuleTarget?): String {
    val kind = if (rule.kind == RuleKind.Regex) "regex rule" else "domain rule"
    val scope = rule.sourcePackage?.let { "from $it" } ?: "any source"
    val targetPart = target?.let { " via ${it.label}" } ?: ""
    return "$kind ${rule.pattern}$targetPart ($scope)"
}
