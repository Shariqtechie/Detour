package fe.linksheet.util.privacy

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

internal class InstagramShareTokenPolicyTest {
    @Test
    fun `share token paths are sensitive over HTTP and HTTPS`() {
        listOf(
            "http://instagram.com/share/SecretShareToken",
            "https://instagram.com/share/SecretShareToken",
            "https://www.instagram.com/share/SecretShareToken",
            "https://m.instagram.com/share/SecretShareToken",
            "https://www.instagram.com/share/SecretShareToken/",
            "https://www.instagram.com/share/p/SecretShareToken",
            "https://www.instagram.com/share/reel/SecretShareToken",
        ).forEach { url ->
            assertThat(InstagramShareTokenPolicy.containsToken(url)).isTrue()
        }
    }

    @Test
    fun `canonicalized dot segment share paths are sensitive and redacted`() {
        listOf(
            "https://www.instagram.com/share/./SecretShareToken",
            "https://www.instagram.com/share/p/../SecretShareToken",
            "https://www.instagram.com/share/%2e/SecretShareToken",
            "https://www.instagram.com/share/%2e%2e/share/SecretShareToken",
        ).forEach { url ->
            assertThat(InstagramShareTokenPolicy.containsToken(url)).isTrue()
            assertThat(InstagramShareTokenPolicy.redactUrl(url)).isEqualTo(
                "https://www.instagram.com/share/<redacted>"
            )

            val redactedText = InstagramShareTokenPolicy.redactText(
                "Request URL: $url, status=200"
            )
            assertThat(redactedText).isEqualTo(
                "Request URL: https://www.instagram.com/share/<redacted>, status=200"
            )
            assertThat(redactedText.contains("SecretShareToken")).isFalse()
        }
    }

    @Test
    fun `trailing root label hosts are sensitive and redacted`() {
        listOf(
            "https://www.instagram.com./share/SecretShareToken",
            "https://www.instagram.com%2e/share/SecretShareToken",
        ).forEach { url ->
            assertThat(InstagramShareTokenPolicy.containsToken(url)).isTrue()
            assertThat(InstagramShareTokenPolicy.redactUrl(url)).isEqualTo(
                "https://www.instagram.com/share/<redacted>"
            )

            val redactedText = InstagramShareTokenPolicy.redactText(
                "Request URL: $url, status=200"
            )
            assertThat(redactedText).isEqualTo(
                "Request URL: https://www.instagram.com/share/<redacted>, status=200"
            )
            assertThat(redactedText.contains("SecretShareToken")).isFalse()
        }
    }

    @Test
    fun `canonical and unrelated Instagram paths are not sensitive`() {
        listOf(
            "https://www.instagram.com/p/DhC0eW9ASqH/",
            "https://www.instagram.com/reel/DhC0eW9ASqH/",
            "https://www.instagram.com./p/DhC0eW9ASqH/",
            "https://www.instagram.com./reel/DhC0eW9ASqH/",
            "https://www.instagram.com/share/",
            "https://www.instagram.com/share/p/",
            "https://www.instagram.com/share/reel/",
            "https://www.instagram.com/share/v/SecretShareToken",
            "https://www.instagram.com/share/tv/SecretShareToken",
            "https://www.instagram.com/s/SecretShareToken",
            "https://instagr.am/share/SecretShareToken",
            "https://l.instagram.com./share/SecretShareToken",
            "https://www.instagram.com../share/SecretShareToken",
            "https://www.instagram.com.evil.example/share/SecretShareToken",
            "https://www.instagram.com.evil.example./share/SecretShareToken",
            "ftp://www.instagram.com./share/SecretShareToken",
            "not a url",
        ).forEach { url ->
            assertThat(InstagramShareTokenPolicy.containsToken(url)).isFalse()
            assertThat(InstagramShareTokenPolicy.redactUrl(url)).isEqualTo(url)
        }
    }

    @Test
    fun `redaction removes the token and query data`() {
        assertThat(
            InstagramShareTokenPolicy.redactUrl(
                "https://www.instagram.com/share/SecretShareToken?igsh=tracking#fragment"
            )
        ).isEqualTo("https://www.instagram.com/share/<redacted>")
        assertThat(
            InstagramShareTokenPolicy.redactUrl(
                "http://m.instagram.com/share/reel/SecretShareToken/"
            )
        ).isEqualTo("http://m.instagram.com/share/reel/<redacted>")
        assertThat(
            InstagramShareTokenPolicy.redactUrl(
                "https://www.instagram.com/p/DhC0eW9ASqH/?img_index=2"
            )
        ).isEqualTo("https://www.instagram.com/p/DhC0eW9ASqH/?img_index=2")
    }

    @Test
    fun `log text redaction keeps surrounding diagnostics but removes tokens`() {
        val message = "Request URL: https://www.instagram.com/share/SecretShareToken, status=200"

        val redacted = InstagramShareTokenPolicy.redactText(message)

        assertThat(redacted).isEqualTo(
            "Request URL: https://www.instagram.com/share/<redacted>, status=200"
        )
        assertThat(redacted.contains("SecretShareToken")).isFalse()
    }
}
