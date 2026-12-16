package fe.linksheet.module.resolver.domainrule

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.Test

class DomainRuleTest {

    @Test
    fun `valid patterns are accepted`() {
        assertThat(isDomainRulePatternValid("example.com")).isTrue()
        assertThat(isDomainRulePatternValid("*.example.com")).isTrue()
        assertThat(isDomainRulePatternValid("www.example.com")).isTrue()
        assertThat(isDomainRulePatternValid("localhost")).isTrue()
        assertThat(isDomainRulePatternValid("m.example.co.uk")).isTrue()
        assertThat(isDomainRulePatternValid("EXample.COM")).isTrue()
    }

    @Test
    fun `invalid patterns are rejected`() {
        assertThat(isDomainRulePatternValid("")).isFalse()
        assertThat(isDomainRulePatternValid("   ")).isFalse()
        assertThat(isDomainRulePatternValid("*.")).isFalse()
        assertThat(isDomainRulePatternValid("*.a")).isFalse()
        assertThat(isDomainRulePatternValid("https://example.com")).isFalse()
        assertThat(isDomainRulePatternValid("example.com/path")).isFalse()
        assertThat(isDomainRulePatternValid("example.com:8080")).isFalse()
        assertThat(isDomainRulePatternValid("a*.example.com")).isFalse()
        assertThat(isDomainRulePatternValid("-example.com")).isFalse()
        assertThat(isDomainRulePatternValid("example..com")).isFalse()
    }

    @Test
    fun `a domain matches itself and all subdomains`() {
        assertThat(matchesHost("example.com", "example.com")).isTrue()
        assertThat(matchesHost("example.com", "www.example.com")).isTrue()
        assertThat(matchesHost("example.com", "a.b.example.com")).isTrue()
        assertThat(matchesHost("example.com", "other.com")).isFalse()
        assertThat(matchesHost("example.com", "notexample.com")).isFalse()
    }

    @Test
    fun `a wildcard matches only subdomains`() {
        assertThat(matchesHost("*.example.com", "example.com")).isFalse()
        assertThat(matchesHost("*.example.com", "www.example.com")).isTrue()
        assertThat(matchesHost("*.example.com", "a.b.example.com")).isTrue()
    }

    @Test
    fun `a wildcard rule does not match the bare domain`() {
        assertThat(listOf(DomainRule("*.example.com", "a")).matching("example.com")).isEmpty()
    }

    @Test
    fun `a www rule matches that host and its subdomains`() {
        assertThat(matchesHost("www.example.com", "www.example.com")).isTrue()
        assertThat(matchesHost("www.example.com", "a.www.example.com")).isTrue()
        assertThat(matchesHost("www.example.com", "example.com")).isTrue()
        assertThat(matchesHost("www.example.com", "a.example.com")).isFalse()
    }

    @Test
    fun `matching rules are ordered most specific first`() {
        val rules = listOf(
            DomainRule("example.com", "a"),
            DomainRule("a.b.example.com", "b"),
            DomainRule("*.example.com", "c")
        )

        assertThat(rules.matching("a.b.example.com").map { it.packageName })
            .containsExactly("b", "c", "a")
    }

    @Test
    fun `rules are serialized and parsed back`() {
        val rules = listOf(
            DomainRule("example.com", "com.a"),
            DomainRule("*.b.com", "com.b")
        )

        val parsed = parseDomainRules(serializeDomainRules(rules))

        assertThat(parsed).isEqualTo(rules)
    }

    @Test
    fun `parse tolerates broken input`() {
        assertThat(parseDomainRules(null)).isEmpty()
        assertThat(parseDomainRules("")).isEmpty()
        assertThat(parseDomainRules("\n\n")).isEmpty()
        assertThat(parseDomainRules("example.com")).isEmpty()
        assertThat(parseDomainRules("|com.a")).isEmpty()
        assertThat(parseDomainRules("example.com|com.a\n\n*.b.com|com.b"))
            .isEqualTo(listOf(DomainRule("example.com", "com.a"), DomainRule("*.b.com", "com.b")))
    }

    @Test
    fun `a plain domain rule uses the default kind and has no scope or target`() {
        val rule = DomainRule("example.com", "com.a")

        assertThat(rule.kind).isEqualTo(RuleKind.Domain)
        assertThat(rule.sourcePackage).isNull()
        assertThat(rule.targetId).isNull()
    }
}