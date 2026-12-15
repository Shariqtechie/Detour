package fe.linksheet.module.resolver.domainrule

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import fe.std.test.tableTest
import org.junit.jupiter.api.Test

class RuleEvaluatorTest {

    private fun evaluateRules(
        host: String?,
        sourcePackage: String? = null,
        viablePackages: Set<String> = emptySet(),
        rules: List<DomainRule>,
        targets: List<RuleTarget> = emptyList(),
    ): Evaluation = evaluate(RuleQuery(host, sourcePackage, viablePackages), rules, targets)

    @Test
    fun `no matching rule produces no match`() {
        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.a"),
            rules = listOf(DomainRule("other.com", "com.a")),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered).containsExactly(RuleOutcome.NoMatch)
    }

    @Test
    fun `a matching viable rule is applied`() {
        val rule = DomainRule("example.com", "com.a")

        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.a"),
            rules = listOf(rule),
        )

        val applied = evaluation.applied
        assertThat(applied).isNotNull()
        assertThat(applied?.rule).isEqualTo(rule)
        assertThat(applied?.target).isNull()
        assertThat(applied?.effectivePackage).isEqualTo("com.a")
        assertThat(applied?.specificity).isEqualTo("example.com".length)
        assertThat(evaluation.hasMatchedRule).isTrue()
    }

    @Test
    fun `the applied reason names the pattern and the source`() {
        val scoped = DomainRule("example.com", "com.a", sourcePackage = "com.sender")

        val scopedEvaluation = evaluateRules(
            host = "example.com",
            sourcePackage = "com.sender",
            viablePackages = setOf("com.a"),
            rules = listOf(scoped),
        )

        val reason = scopedEvaluation.applied?.reason
        assertThat(reason).isNotNull()
        assertThat(reason.orEmpty().isNotBlank()).isTrue()
        assertThat(reason.orEmpty().contains("example.com")).isTrue()
        assertThat(reason.orEmpty().contains("com.sender")).isTrue()

        val unscoped = DomainRule("other.com", "com.a")
        val unscopedEvaluation = evaluateRules(
            host = "other.com",
            viablePackages = setOf("com.a"),
            rules = listOf(unscoped),
        )

        assertThat(unscopedEvaluation.applied?.reason.orEmpty().isNotBlank()).isTrue()
        assertThat(unscopedEvaluation.applied?.reason.orEmpty().contains("other.com")).isTrue()
    }

    @Test
    fun `the most specific viable rule wins`() = tableTest<List<DomainRule>, String?>("rules", "expected")
        .row(listOf(DomainRule("example.com", "com.a")), "com.a")
        .row(
            listOf(
                DomainRule("example.com", "com.a"),
                DomainRule("a.b.example.com", "com.b"),
            ),
            "com.b",
        )
        .row(
            listOf(
                DomainRule("example.com", "com.a"),
                DomainRule("*.example.com", "com.c"),
            ),
            "com.c",
        )
        .row(
            listOf(
                DomainRule("b.example.com", "com.x"),
                DomainRule("a.example.com", "com.x"),
            ),
            "com.x",
        )
        .row(
            listOf(
                DomainRule("^(.+\\.)?example\\.com$", "com.a", kind = RuleKind.Regex),
                DomainRule("example.com", "com.b"),
            ),
            "com.b",
        )
        .test2<List<DomainRule>, String?> { rules ->
            evaluateRules(
                host = "a.b.example.com",
                viablePackages = setOf("com.a", "com.b", "com.c", "com.x"),
                rules = rules,
            ).applied?.effectivePackage
        }
        .forAll { rules, expected ->
            assertThat(runTest(rules)).isEqualTo(expected)
        }

    @Test
    fun `equal length rules are ordered by wildcard, then pattern, then target`() {
        val wildcard = DomainRule("*.example.com", "com.wildcard")
        val bare = DomainRule("example.com", "com.bare")

        val wildcardFirst = evaluateRules(
            host = "www.example.com",
            viablePackages = setOf("com.wildcard", "com.bare"),
            rules = listOf(bare, wildcard),
        )
        assertThat(wildcardFirst.applied?.effectivePackage).isEqualTo("com.wildcard")

        val firstPattern = DomainRule("a.example.com", "com.same")
        val secondPattern = DomainRule("b.example.com", "com.same")
        val patternFirst = evaluateRules(
            host = "a.example.com",
            viablePackages = setOf("com.same"),
            rules = listOf(secondPattern, firstPattern),
        )
        assertThat(patternFirst.applied?.rule).isEqualTo(firstPattern)

        val firstTarget = DomainRule("example.com", "com.z")
        val secondTarget = DomainRule("example.com", "com.a")
        val targetFirst = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.z", "com.a"),
            rules = listOf(firstTarget, secondTarget),
        )
        assertThat(targetFirst.applied?.rule).isEqualTo(secondTarget)
    }

    @Test
    fun `a source scoped rule beats an unscoped rule`() {
        val scoped = DomainRule("example.com", "com.scoped", sourcePackage = "com.sender")
        val unscoped = DomainRule("example.com", "com.unscoped")

        val evaluation = evaluateRules(
            host = "example.com",
            sourcePackage = "com.sender",
            viablePackages = setOf("com.scoped", "com.unscoped"),
            rules = listOf(unscoped, scoped),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.scoped")
    }

    @Test
    fun `a rule scoped to another app never applies`() {
        val rule = DomainRule("example.com", "com.a", sourcePackage = "com.other")

        val evaluation = evaluateRules(
            host = "example.com",
            sourcePackage = "com.sender",
            viablePackages = setOf("com.a"),
            rules = listOf(rule),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(rule, SkipReason.ScopedToOtherSource))
    }

    @Test
    fun `an unknown source only matches unscoped rules`() {
        val scoped = DomainRule("example.com", "com.scoped", sourcePackage = "com.sender")
        val unscoped = DomainRule("example.com", "com.unscoped")

        val evaluation = evaluateRules(
            host = "example.com",
            sourcePackage = null,
            viablePackages = setOf("com.scoped", "com.unscoped"),
            rules = listOf(scoped, unscoped),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.unscoped")
        assertThat(evaluation.hasMatchedRule).isTrue()
    }

    @Test
    fun `a named target resolves to its current package`() {
        val rule = DomainRule("example.com", "com.old", targetId = "target-1")
        val target = RuleTarget("target-1", "My Browser", "com.new")

        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.new"),
            rules = listOf(rule),
            targets = listOf(target),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.new")
        assertThat(evaluation.applied?.target).isEqualTo(target)
    }

    @Test
    fun `a dangling named target falls back to the package hint`() {
        val rule = DomainRule("example.com", "com.hint", targetId = "gone")

        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.hint"),
            rules = listOf(rule),
            targets = emptyList(),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.hint")
        assertThat(evaluation.applied?.target).isNull()
    }

    @Test
    fun `every rule using a named target follows that target's current app`() {
        val first = DomainRule("one.example.com", "com.old", targetId = "shared")
        val second = DomainRule("two.example.com", "com.old", targetId = "shared")
        val target = RuleTarget("shared", "Work browser", "com.new")

        val firstEvaluation = evaluateRules(
            host = "one.example.com",
            viablePackages = setOf("com.new"),
            rules = listOf(first, second),
            targets = listOf(target),
        )
        val secondEvaluation = evaluateRules(
            host = "two.example.com",
            viablePackages = setOf("com.new"),
            rules = listOf(first, second),
            targets = listOf(target),
        )

        assertThat(firstEvaluation.applied?.effectivePackage).isEqualTo("com.new")
        assertThat(firstEvaluation.applied?.target).isEqualTo(target)
        assertThat(secondEvaluation.applied?.effectivePackage).isEqualTo("com.new")
        assertThat(secondEvaluation.applied?.target).isEqualTo(target)
    }

    @Test
    fun `an unviable rule is skipped and the next viable rule wins`() {
        val unviable = DomainRule("a.b.example.com", "com.gone")
        val viable = DomainRule("example.com", "com.here")

        val evaluation = evaluateRules(
            host = "a.b.example.com",
            viablePackages = setOf("com.here"),
            rules = listOf(viable, unviable),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.here")
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(unviable, SkipReason.TargetNotViable))
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Applied>()).hasSize(1)
        assertThat(evaluation.hasMatchedRule).isTrue()
    }

    @Test
    fun `a matched but unviable rule is recorded and nothing is applied`() {
        val rule = DomainRule("example.com", "com.gone")

        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = emptySet(),
            rules = listOf(rule),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isTrue()
        assertThat(evaluation.considered)
            .containsExactly(RuleOutcome.Skipped(rule, SkipReason.TargetNotViable))
    }

    @Test
    fun `a null host never matches`() {
        val evaluation = evaluateRules(
            host = null,
            viablePackages = setOf("com.a"),
            rules = listOf(DomainRule("example.com", "com.a")),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered).containsExactly(RuleOutcome.NoMatch)
    }

    private data class HostCase(val pattern: String, val host: String)

    @Test
    fun `the host is normalized before matching`() = tableTest<HostCase, Boolean>("case", "matches")
        .row(HostCase("example.com", "example.com"), true)
        .row(HostCase("example.com", "EXAMPLE.COM"), true)
        .row(HostCase("example.com", "example.com."), true)
        .row(HostCase("example.com", "www.example.com"), true)
        .row(HostCase("example.com", "other.com"), false)
        .row(HostCase("xn--r8jz45g.xn--zckzah", "例え.テスト"), true)
        .test2<HostCase, Boolean> { case ->
            evaluateRules(
                host = case.host,
                viablePackages = setOf("com.a"),
                rules = listOf(DomainRule(case.pattern, "com.a")),
            ).applied != null
        }
        .forAll { case, expected ->
            assertThat(runTest(case)).isEqualTo(expected)
        }

    @Test
    fun `a regex rule is applied when it matches the host`() {
        val regex = DomainRule("^(.+\\.)?example\\.com$", "com.a", kind = RuleKind.Regex)

        val evaluation = evaluateRules(
            host = "www.example.com",
            viablePackages = setOf("com.a"),
            rules = listOf(regex),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.a")
        assertThat(evaluation.applied?.specificity).isEqualTo(regex.pattern.length)
        assertThat(evaluation.hasMatchedRule).isTrue()
    }

    @Test
    fun `a domain rule wins over a matching regex rule`() {
        val regex = DomainRule("^(.+\\.)?example\\.com$", "com.a", kind = RuleKind.Regex)
        val domain = DomainRule("example.com", "com.b")

        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.a", "com.b"),
            rules = listOf(regex, domain),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.b")
        assertThat(evaluation.considered.none { outcome -> outcome.ruleOrNull()?.kind == RuleKind.Regex })
            .isTrue()
    }

    /** The rule of an outcome, when the outcome belongs to a rule. */
    private fun RuleOutcome.ruleOrNull(): DomainRule? = when (this) {
        is RuleOutcome.Applied -> rule
        is RuleOutcome.Skipped -> rule
        RuleOutcome.NoMatch -> null
    }
}
