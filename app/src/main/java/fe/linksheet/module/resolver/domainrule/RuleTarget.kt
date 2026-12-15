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
