package fe.linksheet.module.resolver.domainrule

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

/**
 * The safety corpus of the host regular expressions.
 *
 * `java.util.regex.Pattern` has no match timeout on Android, so a pattern that backtracks
 * exponentially would freeze the sheet while it waits for the resolver. The safety of a pattern is
 * therefore a property of the pattern: only a small, linear-time subset is accepted, and every
 * pattern outside that subset is rejected - at save time and again at load time.
 */
class RegexSafetyTest {

    /** The patterns of the safe subset: the corpus every change of the validator has to keep. */
    private val acceptedPatterns = listOf(
        "^(.+\\.)?youtu\\.be$",
        "^(.+\\.)?example\\.com$",
        "^.*\\.example\\.com$",
        "^m\\.(twitter|x)\\.com$",
        "^localhost$",
        "(a+)?",
        "(a{2,3})?",
        "^a?b$",
    )

    @Test
    fun `a group with a quantifier inside is rejected`() {
        assertThat(validateHostRegex("(a+)+$")).isFalse()
        assertThat(validateHostRegex("^(a|aa)+$")).isFalse()
        assertThat(validateHostRegex("^(a|a?)+$")).isFalse()
        assertThat(validateHostRegex("(a*)*b")).isFalse()
        assertThat(validateHostRegex("(\\w+\\s?)+$")).isFalse()
        assertThat(validateHostRegex("^(.+\\.)*youtu\\.be$")).isFalse()
    }

    @Test
    fun `an optional group with an alternation or several quantifiers is rejected`() {
        assertThat(validateHostRegex("(a|b)?")).isFalse()
        assertThat(validateHostRegex("(a+b+)?")).isFalse()
        assertThat(validateHostRegex("(\\w+\\s?)?")).isFalse()
        assertThat(validateHostRegex("((a)+)?")).isFalse()
    }

    @Test
    fun `backreferences lookarounds atomic groups and inline flags are rejected`() {
        assertThat(validateHostRegex("(a)\\1")).isFalse()
        assertThat(validateHostRegex("(?=a)")).isFalse()
        assertThat(validateHostRegex("(?!a)")).isFalse()
        assertThat(validateHostRegex("(?<=a)")).isFalse()
        assertThat(validateHostRegex("(?<!a)")).isFalse()
        assertThat(validateHostRegex("(?>a)")).isFalse()
        assertThat(validateHostRegex("(?i)a")).isFalse()
        assertThat(validateHostRegex("(?i:a)")).isFalse()
    }

    @Test
    fun `possessive and stacked quantifiers are rejected`() {
        assertThat(validateHostRegex("a++")).isFalse()
        assertThat(validateHostRegex("a*+")).isFalse()
        assertThat(validateHostRegex("a?+")).isFalse()
        assertThat(validateHostRegex("a{2,3}+")).isFalse()
        assertThat(validateHostRegex("a**")).isFalse()
        assertThat(validateHostRegex("a+*")).isFalse()
    }

    @Test
    fun `a unicode property outside the ascii whitelist is rejected`() {
        assertThat(validateHostRegex("\\p{L}")).isFalse()
        assertThat(validateHostRegex("\\p{Alpha}")).isFalse()
        assertThat(validateHostRegex("\\P{Lu}")).isFalse()
        assertThat(validateHostRegex("\\p{Lu}")).isTrue()
    }

    @Test
    fun `a pattern that is too long too deep or uncompilable is rejected`() {
        assertThat(validateHostRegex("")).isFalse()
        assertThat(validateHostRegex("   ")).isFalse()
        assertThat(validateHostRegex("a".repeat(201))).isFalse()
        assertThat(validateHostRegex("((((a))))")).isFalse()
        assertThat(validateHostRegex("a{")).isFalse()
        assertThat(validateHostRegex("(a")).isFalse()
        assertThat(validateHostRegex("[a")).isFalse()
        assertThat(validateHostRegex("*a")).isFalse()
    }

    @Test
    fun `a count which does not fit into an int is rejected instead of thrown`() {
        assertThat(validateHostRegex("a{99999999999999999999}")).isFalse()
        assertThat(validateHostRegex("a{1,99999999999999999999}")).isFalse()
    }

    @Test
    fun `realistic host patterns are accepted`() {
        assertThat(validateHostRegex("^(.+\\.)?youtu\\.be$")).isTrue()
        assertThat(validateHostRegex("^(.+\\.)?example\\.com$")).isTrue()
        assertThat(validateHostRegex("^.*\\.example\\.com$")).isTrue()
        assertThat(validateHostRegex("^m\\.(twitter|x)\\.com$")).isTrue()
        assertThat(validateHostRegex("^localhost$")).isTrue()
    }

    @Test
    fun `a sequence of unbounded quantifiers is rejected`() {
        // Two repeating quantifiers in the same sequence can match the same text in more than one
        // way, so the matcher backtracks over every combination of them.
        assertThat(validateHostRegex("a*a*a*a*a*b")).isFalse()
        assertThat(validateHostRegex(".*.*.*.*.*z")).isFalse()
        assertThat(validateHostRegex("[a-z]*[a-z]*[a-z]*z")).isFalse()
        assertThat(validateHostRegex("a+?a+?a+?b")).isFalse()
        assertThat(validateHostRegex("(a*)(a*)")).isFalse()
        assertThat(validateHostRegex("^(a*)(b*)$")).isFalse()
    }

    @Test
    fun `a sequence of optional quantifiers is rejected`() {
        // An optional quantifier may or may not consume the text in front of it, so two of them in
        // the same sequence match the same text in more than one way. That is the exponential shape:
        // a chain of optional quantifiers needs more than a second to match a host of the maximum
        // length, so it must never reach the matcher.
        assertThat(validateHostRegex("a?a?a?a?a?b")).isFalse()
        assertThat(validateHostRegex("a{0,1}a{0,1}b")).isFalse()
        assertThat(validateHostRegex("a?a*b")).isFalse()
        assertThat(validateHostRegex("a*a?b")).isFalse()
        assertThat(validateHostRegex("a?a?b")).isFalse()
    }

    @Test
    fun `an optional chain never reaches the matcher`() {
        // A chain of optional quantifiers needs more than a second to match a host of the maximum
        // length, so it must never reach the matcher. A single optional quantifier stays part of
        // the safe subset, so the chain starts with two of them.
        (2..40).forEach { count ->
            val pattern = "a?".repeat(count) + "b"
            assertThat(validateHostRegex(pattern)).isFalse()
            assertThat(compileHostRegex(pattern)).isNull()
        }

        // The same chain inside a group is rejected as well.
        (2..40).forEach { count ->
            val pattern = "(" + "a?".repeat(count) + ")?b"
            assertThat(validateHostRegex(pattern)).isFalse()
            assertThat(compileHostRegex(pattern)).isNull()
        }

        // And the same chain inside a nested group.
        (2..40).forEach { count ->
            val pattern = "((" + "a?".repeat(count) + ")?)?b"
            assertThat(validateHostRegex(pattern)).isFalse()
            assertThat(compileHostRegex(pattern)).isNull()
        }
    }

    @Test
    fun `an optional group next to another optional quantifier is rejected`() {
        assertThat(validateHostRegex("(a?)?(b?)?")).isFalse()
        assertThat(validateHostRegex("(?:a?)?(?:b?)?")).isFalse()
        assertThat(validateHostRegex("(a?)?a?")).isFalse()
        assertThat(validateHostRegex("(a*)?(b*)?")).isFalse()
        assertThat(validateHostRegex("^(a?)?(b?)?c$")).isFalse()
    }

    @Test
    fun `a single optional quantifier is accepted`() {
        assertThat(validateHostRegex("^a?b$")).isTrue()
        assertThat(validateHostRegex("^a{0,1}b$")).isTrue()
        assertThat(validateHostRegex("(a?)?")).isTrue()
    }

    @Test
    fun `the accepted corpus is still accepted`() {
        acceptedPatterns.forEach { pattern ->
            assertThat(validateHostRegex(pattern)).isTrue()
        }
    }

    @Test
    fun `an optional group with a single quantifier on a plain atom is accepted`() {
        assertThat(validateHostRegex("(a+)?")).isTrue()
        assertThat(validateHostRegex("(a{2,3})?")).isTrue()
    }

    @Test
    fun `an invalid pattern is never compiled`() {
        assertThat(compileHostRegex("(a+)+$")).isNull()
        assertThat(compileHostRegex("^localhost$")).isNotNull()
    }

    @Test
    fun `matching the accepted patterns against a long host stays fast`() {
        val host = "a".repeat(253)

        val start = System.nanoTime()
        acceptedPatterns.forEach { pattern ->
            val compiled = compileHostRegex(pattern)
            assertThat(compiled).isNotNull()
            compiled!!.matcher(host).matches()
        }
        val elapsedMillis = (System.nanoTime() - start) / 1_000_000

        assertThat(elapsedMillis < 50).isTrue()
    }

    @Test
    fun `an invalid regex rule is skipped and never throws`() {
        val rule = DomainRule("(a+)+$", "com.a", kind = RuleKind.Regex)

        val evaluation = evaluate(
            RuleQuery(host = "example.com", sourcePackage = null, viablePackages = setOf("com.a")),
            listOf(rule),
            emptyList(),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(rule, SkipReason.InvalidRegex))
    }

    @Test
    fun `a matching regex rule is applied`() {
        val rule = DomainRule("^(.+\\.)?example\\.com$", "com.a", kind = RuleKind.Regex)

        val evaluation = evaluate(
            RuleQuery(host = "www.example.com", sourcePackage = null, viablePackages = setOf("com.a")),
            listOf(rule),
            emptyList(),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.a")
        assertThat(evaluation.applied?.specificity).isEqualTo(rule.pattern.length)
        assertThat(evaluation.applied?.reason.orEmpty().contains("regex")).isTrue()
    }

    @Test
    fun `a regex rule that does not match is skipped and the cascade continues`() {
        val regex = DomainRule("^(.+\\.)?other\\.com$", "com.a", kind = RuleKind.Regex)
        val domain = DomainRule("other.com", "com.b")

        val evaluation = evaluate(
            RuleQuery(host = "example.com", sourcePackage = null, viablePackages = setOf("com.a", "com.b")),
            listOf(regex, domain),
            emptyList(),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(regex, SkipReason.NoMatch))
    }

    @Test
    fun `a matching domain rule keeps the regex rules from being evaluated`() {
        val regex = DomainRule("^(.+\\.)?example\\.com$", "com.a", kind = RuleKind.Regex)
        val domain = DomainRule("example.com", "com.b")

        val evaluation = evaluate(
            RuleQuery(host = "example.com", sourcePackage = null, viablePackages = setOf("com.a", "com.b")),
            listOf(regex, domain),
            emptyList(),
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.b")
        assertThat(consideredRules(evaluation).none { it.kind == RuleKind.Regex }).isTrue()
    }

    @Test
    fun `a host that is too long never matches a regex rule`() {
        val rule = DomainRule("^.*$", "com.a", kind = RuleKind.Regex)

        val evaluation = evaluate(
            RuleQuery(host = "a".repeat(254), sourcePackage = null, viablePackages = setOf("com.a")),
            listOf(rule),
            emptyList(),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
    }

    @Test
    fun `a host that is missing never matches a regex rule`() {
        val rule = DomainRule("^.*$", "com.a", kind = RuleKind.Regex)

        val evaluation = evaluate(
            RuleQuery(host = null, sourcePackage = null, viablePackages = setOf("com.a")),
            listOf(rule),
            emptyList(),
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
    }

    /** The rules the evaluation looked at, in the order it looked at them. */
    private fun consideredRules(evaluation: Evaluation): List<DomainRule> =
        evaluation.considered.mapNotNull { outcome ->
            when (outcome) {
                is RuleOutcome.Applied -> outcome.rule
                is RuleOutcome.Skipped -> outcome.rule
                RuleOutcome.NoMatch -> null
            }
        }
}
