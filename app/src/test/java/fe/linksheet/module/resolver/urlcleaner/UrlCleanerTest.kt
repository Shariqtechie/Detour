package fe.linksheet.module.resolver.urlcleaner

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Test

class UrlCleanerTest {

    @Test
    fun `removes utm parameters`() {
        assertThat(cleanUrl("https://example.com/page?utm_source=news&utm_medium=mail&utm_campaign=x"))
            .isEqualTo("https://example.com/page")
        assertThat(cleanUrl("https://example.com/page?utm_term=a&utm_content=b&utm_id=c"))
            .isEqualTo("https://example.com/page")
    }

    @Test
    fun `removes click identifiers`() {
        assertThat(cleanUrl("https://example.com/?fbclid=abc"))
            .isEqualTo("https://example.com/")
        assertThat(cleanUrl("https://example.com/?gclid=1&dclid=2&gbraid=3&wbraid=4&msclkid=5&yclid=6"))
            .isEqualTo("https://example.com/")
        assertThat(cleanUrl("https://example.com/?twclid=1&ttclid=2&mc_cid=3&mc_eid=4&igshid=5"))
            .isEqualTo("https://example.com/")
        assertThat(cleanUrl("https://example.com/?_hsenc=1&_hsmi=2"))
            .isEqualTo("https://example.com/")
    }

    @Test
    fun `keeps other parameters in their original order and form`() {
        assertThat(cleanUrl("https://example.com/a?b=2&utm_source=x&a=1&c=%20d"))
            .isEqualTo("https://example.com/a?b=2&a=1&c=%20d")
    }

    @Test
    fun `removes the question mark when only tracking parameters are left`() {
        assertThat(cleanUrl("https://example.com/watch?v=EwpDg9hfZeY&utm_source=x"))
            .isEqualTo("https://example.com/watch?v=EwpDg9hfZeY")
        assertThat(cleanUrl("https://example.com/?utm_source=x"))
            .isEqualTo("https://example.com/")
    }

    @Test
    fun `keeps the fragment`() {
        assertThat(cleanUrl("https://example.com/page?utm_source=x#section-2"))
            .isEqualTo("https://example.com/page#section-2")
        assertThat(cleanUrl("https://example.com/page?a=1&fbclid=z#top"))
            .isEqualTo("https://example.com/page?a=1#top")
    }

    @Test
    fun `does nothing on a clean url`() {
        assertThat(cleanUrl("https://example.com/page?a=1&b=2"))
            .isEqualTo("https://example.com/page?a=1&b=2")
        assertThat(cleanUrl("https://example.com/page"))
            .isEqualTo("https://example.com/page")
        assertThat(cleanUrl("https://example.com/page#frag"))
            .isEqualTo("https://example.com/page#frag")
        assertThat(cleanUrl("https://example.com/page?"))
            .isEqualTo("https://example.com/page?")
    }

    @Test
    fun `matches parameter names case-insensitively`() {
        assertThat(cleanUrl("https://example.com/?UTM_Source=x&FBCLID=y&a=1"))
            .isEqualTo("https://example.com/?a=1")
    }

    @Test
    fun `does not touch the host or the path`() {
        assertThat(cleanUrl("https://utm_source.example.com/utm_source/x?utm_source=1"))
            .isEqualTo("https://utm_source.example.com/utm_source/x")
    }
}
