package fe.linksheet.module.resolver.domainrule

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import fe.linksheet.module.resolver.domainrule.RuleFallback.DownloadState
import fe.std.test.tableTest
import org.junit.jupiter.api.Test

/**
 * The fallback matrix of the global fallback browser.
 *
 * The fallback only replaces the target of a rule that matched but whose app is gone. It never turns
 * into an always-on bypass for links no rule applies to, and it never fires for a link the fallback
 * browser cannot open.
 */
class RuleFallbackTest {

    private fun evaluateRules(
        host: String?,
        sourcePackage: String? = null,
        viablePackages: Set<String> = emptySet(),
        rules: List<DomainRule>,
        fallbackBrowser: String? = null,
    ): Evaluation = evaluate(
        query = RuleQuery(
            host = host,
            sourcePackage = sourcePackage,
            viablePackages = viablePackages,
            fallbackBrowser = fallbackBrowser,
        ),
        rules = rules,
        targets = emptyList(),
    )

    @Test
    fun `fallback does not fire when no rule matches`() {
        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.fallback"),
            rules = listOf(DomainRule("other.com", "com.target")),
            fallbackBrowser = "com.fallback",
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered).containsExactly(RuleOutcome.NoMatch)
    }

    @Test
    fun `fallback does not fire for rule scoped to another app`() {
        val rule = DomainRule("example.com", "com.gone", sourcePackage = "com.other")

        val evaluation = evaluateRules(
            host = "example.com",
            sourcePackage = "com.sender",
            viablePackages = setOf("com.fallback"),
            rules = listOf(rule),
            fallbackBrowser = "com.fallback",
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(rule, SkipReason.ScopedToOtherSource))
    }

    @Test
    fun `fallback is used when the rule target is unavailable`() {
        val rule = DomainRule("example.com", "com.gone")

        val evaluation = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.fallback"),
            rules = listOf(rule),
            fallbackBrowser = "com.fallback",
        )

        val applied = evaluation.applied
        assertThat(applied).isNotNull()
        assertThat(applied?.effectivePackage).isEqualTo("com.fallback")
        assertThat(applied?.target).isNull()
        assertThat(applied?.rule).isEqualTo(rule)
        assertThat(applied?.reason.orEmpty().contains("fallback browser (rule target unavailable")).isTrue()
        assertThat(applied?.reason.orEmpty().contains("example.com")).isTrue()
        assertThat(evaluation.hasMatchedRule).isTrue()
        assertThat(evaluation.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(rule, SkipReason.TargetNotViable))
    }

    private data class FallbackCase(val fallbackBrowser: String?)

    @Test
    fun `an unset or unusable fallback keeps the normal candidate list`() =
        tableTest<FallbackCase, Boolean>("case", "applied")
            .row(FallbackCase(null), false)
            .row(FallbackCase(""), false)
            .row(FallbackCase("   "), false)
            .row(FallbackCase("com.not.installed"), false)
            .test2<FallbackCase, Boolean> { case ->
                evaluateRules(
                    host = "example.com",
                    viablePackages = setOf("com.fallback"),
                    rules = listOf(DomainRule("example.com", "com.gone")),
                    fallbackBrowser = case.fallbackBrowser,
                ).applied != null
            }
            .forAll { case, expected ->
                assertThat(runTest(case)).isEqualTo(expected)
            }

    @Test
    fun `fallback never applies to a link without a host`() {
        val evaluation = evaluateRules(
            host = null,
            viablePackages = setOf("com.fallback"),
            rules = listOf(DomainRule("example.com", "com.gone")),
            fallbackBrowser = "com.fallback",
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isFalse()
        assertThat(evaluation.considered).containsExactly(RuleOutcome.NoMatch)
    }

    @Test
    fun `fallback is not applied when the source app is the fallback`() {
        val evaluation = evaluateRules(
            host = "example.com",
            sourcePackage = "com.fallback",
            viablePackages = setOf("com.fallback"),
            rules = listOf(DomainRule("example.com", "com.gone")),
            fallbackBrowser = "com.fallback",
        )

        assertThat(evaluation.applied).isNull()
        assertThat(evaluation.hasMatchedRule).isTrue()
    }

    @Test
    fun `a second viable rule beats the fallback`() {
        val unviable = DomainRule("a.example.com", "com.gone")
        val viable = DomainRule("example.com", "com.viable")

        val evaluation = evaluateRules(
            host = "a.example.com",
            viablePackages = setOf("com.viable", "com.fallback"),
            rules = listOf(viable, unviable),
            fallbackBrowser = "com.fallback",
        )

        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.viable")
        assertThat(evaluation.applied?.rule).isEqualTo(viable)
        assertThat(evaluation.hasMatchedRule).isTrue()
    }

    /**
     * The bypass of the sheet: a link no rule applies to can open straight in the fallback browser.
     */
    private data class BypassCase(
        val enabled: Boolean = true,
        val fallbackPackage: String? = "com.fallback",
        val scheme: String? = "https",
        val sourcePackage: String? = "com.sender",
        val hasAlways: Boolean = false,
        val hasMatchedRule: Boolean = false,
        val downloadState: DownloadState = DownloadState.FinishedNotDownloadable,
        val viablePackages: Set<String> = setOf("com.fallback"),
    )

    private fun shouldBypass(case: BypassCase): Boolean = RuleFallback.shouldBypassSheet(
        enabled = case.enabled,
        fallbackPackage = case.fallbackPackage,
        scheme = case.scheme,
        sourcePackage = case.sourcePackage,
        hasAlways = case.hasAlways,
        hasMatchedRule = case.hasMatchedRule,
        downloadState = case.downloadState,
        viablePackages = case.viablePackages,
    )

    @Test
    fun `every guard has to pass before the sheet is skipped`() =
        tableTest<BypassCase, Boolean>("case", "bypasses")
            .row(BypassCase(), true)
            .row(BypassCase(scheme = "http"), true)
            .row(BypassCase(sourcePackage = null), true)
            .row(BypassCase(enabled = false), false)
            .row(BypassCase(fallbackPackage = null), false)
            .row(BypassCase(fallbackPackage = ""), false)
            .row(BypassCase(fallbackPackage = "   "), false)
            .row(BypassCase(viablePackages = emptySet()), false)
            .row(BypassCase(viablePackages = setOf("com.other")), false)
            .row(BypassCase(sourcePackage = "com.fallback"), false)
            .row(BypassCase(hasAlways = true), false)
            .row(BypassCase(hasMatchedRule = true), false)
            .row(BypassCase(downloadState = DownloadState.Pending), false)
            .row(BypassCase(downloadState = DownloadState.FinishedDownloadable), false)
            .row(BypassCase(scheme = null), false)
            .row(BypassCase(scheme = "ftp"), false)
            .row(BypassCase(scheme = "content"), false)
            .test2<BypassCase, Boolean> { case -> shouldBypass(case) }
            .forAll { case, expected ->
                assertThat(runTest(case)).isEqualTo(expected)
            }

    @Test
    fun `download check still running keeps the sheet`() {
        assertThat(shouldBypass(BypassCase(downloadState = DownloadState.Pending))).isFalse()
        assertThat(shouldBypass(BypassCase(downloadState = DownloadState.FinishedNotDownloadable))).isTrue()
    }

    @Test
    fun `a downloadable link keeps the sheet`() {
        assertThat(shouldBypass(BypassCase(downloadState = DownloadState.FinishedDownloadable))).isFalse()
    }

    @Test
    fun `an always choice keeps the sheet`() {
        assertThat(shouldBypass(BypassCase(hasAlways = true))).isFalse()
    }

    @Test
    fun `the bypass is off unless it is switched on`() {
        assertThat(shouldBypass(BypassCase(enabled = false))).isFalse()
    }

    @Test
    fun `an unusable fallback keeps the sheet`() {
        assertThat(shouldBypass(BypassCase(fallbackPackage = null))).isFalse()
        assertThat(shouldBypass(BypassCase(fallbackPackage = "  "))).isFalse()
        assertThat(shouldBypass(BypassCase(viablePackages = emptySet()))).isFalse()
        assertThat(shouldBypass(BypassCase(sourcePackage = "com.fallback"))).isFalse()
    }

    @Test
    fun `a link which is not a web link keeps the sheet`() {
        assertThat(shouldBypass(BypassCase(scheme = null))).isFalse()
        assertThat(shouldBypass(BypassCase(scheme = "ftp"))).isFalse()
        assertThat(shouldBypass(BypassCase(scheme = "content"))).isFalse()
    }

    @Test
    fun `matched but unviable rule suppresses bypass`() {
        val rule = DomainRule("example.com", "com.gone")

        val matched = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.fallback"),
            rules = listOf(rule),
        )

        assertThat(matched.applied).isNull()
        assertThat(matched.hasMatchedRule).isTrue()
        assertThat(matched.considered.filterIsInstance<RuleOutcome.Skipped>())
            .containsExactly(RuleOutcome.Skipped(rule, SkipReason.TargetNotViable))

        assertThat(shouldBypass(BypassCase(hasMatchedRule = matched.hasMatchedRule))).isFalse()

        val unmatched = evaluateRules(
            host = "example.com",
            viablePackages = setOf("com.fallback"),
            rules = listOf(DomainRule("other.com", "com.gone")),
        )

        assertThat(unmatched.hasMatchedRule).isFalse()
        assertThat(shouldBypass(BypassCase(hasMatchedRule = unmatched.hasMatchedRule))).isTrue()
    }
}
