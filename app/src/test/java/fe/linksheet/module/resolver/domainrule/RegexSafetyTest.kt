package fe.linksheet.module.resolver.domainrule

import assertk.assertThat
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
    fun `realistic host patterns are accepted`() {
        assertThat(validateHostRegex("^(.+\\.)?youtu\\.be$")).isTrue()
        assertThat(validateHostRegex("^(.+\\.)?example\\.com$")).isTrue()
        assertThat(validateHostRegex("^.*\\.example\\.com$")).isTrue()
        assertThat(validateHostRegex("^m\\.(twitter|x)\\.com$")).isTrue()
        assertThat(validateHostRegex("^localhost$")).isTrue()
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
        val patterns = listOf(
            "^(.+\\.)?youtu\\.be$",
            "^(.+\\.)?example\\.com$",
            "^.*\\.example\\.com$",
            "^m\\.(twitter|x)\\.com$",
            "^localhost$",
        )

        val start = System.nanoTime()
        patterns.forEach { pattern ->
            val compiled = compileHostRegex(pattern)
            assertThat(compiled).isNotNull()
            compiled!!.matcher(host).matches()
        }
        val elapsedMillis = (System.nanoTime() - start) / 1_000_000

        assertThat(elapsedMillis < 50).isTrue()
    }
}
