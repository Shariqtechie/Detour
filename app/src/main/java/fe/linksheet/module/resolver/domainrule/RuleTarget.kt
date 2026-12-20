package fe.linksheet.module.resolver.domainrule

/**
 * A named routing target: a label shown to the user and the package a rule routes to.
 *
 * Targets are stored separately from the rules and referenced by [DomainRule.targetId], so renaming a
 * target changes every rule using it without touching the rules themselves.
 */
data class RuleTarget(
    val id: String,
    val label: String,
    val packageName: String,
)

/** The maximum number of targets read from a single preference value. */
private const val MaxTargets = 2000

/**
 * Parses the persisted form of named targets: one "id|label|packageName" per line.
 *
 * The label may contain spaces but not a pipe or a newline. Malformed lines are dropped and the parser
 * never throws.
 */
internal fun parseRuleTargets(raw: String?): List<RuleTarget> {
    if (raw.isNullOrBlank()) return emptyList()

    val targets = mutableListOf<RuleTarget>()
    for (line in raw.lineSequence()) {
        if (targets.size >= MaxTargets) break

        val parts = line.trim().split('|')
        if (parts.size < 3) continue

        val id = parts[0].trim()
        val label = parts[1].trim()
        val packageName = parts[2].trim()
        if (id.isEmpty() || label.isEmpty() || packageName.isEmpty()) continue

        targets.add(RuleTarget(id, label, packageName))
    }

    return targets
}

/** Serializes named targets as "id|label|packageName", one per line. */
internal fun serializeRuleTargets(targets: List<RuleTarget>): String {
    return targets.joinToString(separator = "\n") { "${it.id}|${it.label}|${it.packageName}" }
}
