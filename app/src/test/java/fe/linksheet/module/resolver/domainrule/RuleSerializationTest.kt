package fe.linksheet.module.resolver.domainrule

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.Test

class RuleSerializationTest {

    @Test
    fun `v1 rules round-trip byte-identically`() {
        val v1 = "example.com|com.android.chrome\n*.youtube.com|com.google.android.youtube"

        val parsed = parseDomainRules(v1)

        assertThat(parsed).containsExactly(
            DomainRule("example.com", "com.android.chrome"),
            DomainRule("*.youtube.com", "com.google.android.youtube"),
        )
        assertThat(serializeDomainRules(parsed)).isEqualTo(v1)
    }

    @Test
    fun `a regex rule is parsed and round-trips`() {
        val parsed = parseDomainRules("example.com|com.android.chrome|kind=regex")

        assertThat(parsed).containsExactly(
            DomainRule("example.com", "com.android.chrome", kind = RuleKind.Regex),
        )
        assertThat(serializeDomainRules(parsed))
            .isEqualTo("example.com|com.android.chrome|kind=regex")
    }

    @Test
    fun `a source scoped rule is parsed and round-trips`() {
        val parsed = parseDomainRules("example.com|com.android.chrome|source=com.whatsapp")

        assertThat(parsed).containsExactly(
            DomainRule("example.com", "com.android.chrome", sourcePackage = "com.whatsapp"),
        )
        assertThat(serializeDomainRules(parsed))
            .isEqualTo("example.com|com.android.chrome|source=com.whatsapp")
    }

    @Test
    fun `a targeted rule is parsed and round-trips`() {
        val parsed = parseDomainRules("example.com|com.android.chrome|target=t7fq2a9c")

        assertThat(parsed).containsExactly(
            DomainRule("example.com", "com.android.chrome", targetId = "t7fq2a9c"),
        )
        assertThat(serializeDomainRules(parsed))
            .isEqualTo("example.com|com.android.chrome|target=t7fq2a9c")
    }

    @Test
    fun `all tokens are parsed and round-trip in a fixed order`() {
        val line = "example.com|com.android.chrome|kind=regex|source=com.whatsapp|target=t7fq2a9c"

        val parsed = parseDomainRules(line)

        assertThat(parsed).containsExactly(
            DomainRule(
                pattern = "example.com",
                packageName = "com.android.chrome",
                kind = RuleKind.Regex,
                sourcePackage = "com.whatsapp",
                targetId = "t7fq2a9c",
            ),
        )
        assertThat(serializeDomainRules(parsed)).isEqualTo(line)
    }

    @Test
    fun `an unknown token is ignored`() {
        val parsed = parseDomainRules("example.com|com.a|foo=bar")

        assertThat(parsed).containsExactly(DomainRule("example.com", "com.a"))
        assertThat(serializeDomainRules(parsed)).isEqualTo("example.com|com.a")
    }

    @Test
    fun `an unknown kind falls back to domain`() {
        val parsed = parseDomainRules("example.com|com.a|kind=unknown")

        assertThat(parsed).containsExactly(DomainRule("example.com", "com.a"))
        assertThat(serializeDomainRules(parsed)).isEqualTo("example.com|com.a")
    }

    @Test
    fun `an illegal source is ignored without dropping the rule`() {
        val withSpace = parseDomainRules("example.com|com.a|source=com.whats app")
        val withSlash = parseDomainRules("example.com|com.a|source=com/whatsapp")

        assertThat(withSpace).containsExactly(DomainRule("example.com", "com.a"))
        assertThat(withSpace.first().sourcePackage).isNull()
        assertThat(withSlash).containsExactly(DomainRule("example.com", "com.a"))
        assertThat(withSlash.first().sourcePackage).isNull()
    }

    @Test
    fun `a pipe in a source value ends the token without dropping the rule`() {
        val parsed = parseDomainRules("example.com|com.a|source=com.whats|app")

        assertThat(parsed).hasSize(1)
        assertThat(parsed.first().packageName).isEqualTo("com.a")
    }

    @Test
    fun `a target containing an equals sign is ignored`() {
        val parsed = parseDomainRules("example.com|com.a|target=t7fq=2a9c")

        assertThat(parsed).containsExactly(DomainRule("example.com", "com.a"))
        assertThat(parsed.first().targetId).isNull()
    }

    @Test
    fun `malformed lines are dropped`() {
        val raw = """
            no-pipe
            |com.a
            example.com|
            |com.b
            example.com|com.a

        """.trimIndent()

        val parsed = parseDomainRules(raw)

        assertThat(parsed).containsExactly(DomainRule("example.com", "com.a"))
    }

    @Test
    fun `a domain pattern the user interface would refuse is dropped`() {
        // A single label matches every host of that suffix, so it is not a rule the user can create.
        val parsed = parseDomainRules("com|com.evil.app\nexample.com|com.a")

        assertThat(parsed).containsExactly(DomainRule("example.com", "com.a"))
    }

    @Test
    fun `an unsafe regex pattern is dropped`() {
        val parsed = parseDomainRules("a*a*a*a*a*b|com.a|kind=regex\nexample.com|com.b|kind=regex")

        assertThat(parsed).containsExactly(DomainRule("example.com", "com.b", kind = RuleKind.Regex))
    }

    @Test
    fun `a regex pattern outside the safe subset is dropped`() {
        val parsed = parseDomainRules("(a+)+$|com.a|kind=regex")

        assertThat(parsed).isEmpty()
    }

    @Test
    fun `a pattern the validator cannot even read is dropped instead of thrown`() {
        val parsed = parseDomainRules("a{99999999999999999999}|com.a|kind=regex")

        assertThat(parsed).isEmpty()
    }

    @Test
    fun `an empty value parses to no rules`() {
        assertThat(parseDomainRules(null)).isEmpty()
        assertThat(parseDomainRules("")).isEmpty()
        assertThat(parseDomainRules("\n\n")).isEmpty()
    }

    @Test
    fun `more than 2000 rules are truncated`() {
        val raw = (0..2000).joinToString("\n") { "example$it.com|com.a" }

        val parsed = parseDomainRules(raw)

        assertThat(parsed).hasSize(2000)
        assertThat(parsed.first().pattern).isEqualTo("example0.com")
        assertThat(parsed.last().pattern).isEqualTo("example1999.com")
    }

    @Test
    fun `a pattern longer than 200 characters is dropped`() {
        // A host name of the maximum length: four labels of at most 63 characters each.
        val atLimit = listOf("a".repeat(63), "b".repeat(63), "c".repeat(63), "d".repeat(8))
            .joinToString(".")
        val tooLong = "e$atLimit"

        val parsed = parseDomainRules("$tooLong|com.a\n$atLimit|com.b")

        assertThat(parsed).containsExactly(DomainRule(atLimit, "com.b"))
    }

    @Test
    fun `a plain domain rule keeps the default fields`() {
        val rule = DomainRule("example.com", "com.a")

        assertThat(rule.kind).isEqualTo(RuleKind.Domain)
        assertThat(rule.sourcePackage).isNull()
        assertThat(rule.targetId).isNull()
    }

    @Test
    fun `targets round-trip`() {
        val serialized = "t7fq2a9c|Work browser|com.android.chrome"

        val parsed = parseRuleTargets(serialized)

        assertThat(parsed).containsExactly(
            RuleTarget("t7fq2a9c", "Work browser", "com.android.chrome"),
        )
        assertThat(serializeRuleTargets(parsed)).isEqualTo(serialized)
    }

    @Test
    fun `several targets round-trip one per line`() {
        val serialized = "t7fq2a9c|Work browser|com.android.chrome\nt8grb3bd|YouTube|com.google.android.youtube"

        val parsed = parseRuleTargets(serialized)

        assertThat(parsed).containsExactly(
            RuleTarget("t7fq2a9c", "Work browser", "com.android.chrome"),
            RuleTarget("t8grb3bd", "YouTube", "com.google.android.youtube"),
        )
        assertThat(serializeRuleTargets(parsed)).isEqualTo(serialized)
    }

    @Test
    fun `malformed target lines are dropped`() {
        val raw = """
            only-one-field
            id||com.android.chrome
            |Work browser|com.android.chrome
            t7fq2a9c|Work browser|
            t8grb3bd|YouTube|com.google.android.youtube

        """.trimIndent()

        val parsed = parseRuleTargets(raw)

        assertThat(parsed).containsExactly(
            RuleTarget("t8grb3bd", "YouTube", "com.google.android.youtube"),
        )
    }

    @Test
    fun `an empty target value parses to no targets`() {
        assertThat(parseRuleTargets(null)).isEmpty()
        assertThat(parseRuleTargets("")).isEmpty()
        assertThat(parseRuleTargets("\n\n")).isEmpty()
    }

    @Test
    fun `more than 2000 targets are truncated`() {
        val raw = (0..2000).joinToString("\n") { "t$it|Target $it|com.a" }

        val parsed = parseRuleTargets(raw)

        assertThat(parsed).hasSize(2000)
        assertThat(parsed.first().id).isEqualTo("t0")
        assertThat(parsed.last().id).isEqualTo("t1999")
    }
}
