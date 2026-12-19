package app.linksheet.feature.engine.core.resolver

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import fe.linksheet.testlib.core.BaseUnitTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondBadRequest
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.engine.mock.respondRedirect
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class InstagramShareLinkResolverTest : BaseUnitTest {
    companion object {
        private const val SHARE_URL = "https://www.instagram.com/share/Gy2iCs7zC"
        private const val REEL_URL = "https://www.instagram.com/reel/DhC0eW9ASqH/"
    }

    @Test
    fun `only allow Instagram share link hosts and paths`() {
        listOf(
            "https://instagram.com/share/Gy2iCs7zC",
            "https://www.instagram.com/share/Gy2iCs7zC",
            "https://m.instagram.com/share/Gy2iCs7zC",
            "https://www.instagram.com/share/Gy2iCs7zC/",
            "https://www.instagram.com/share/p/Gy2iCs7zC",
            "https://www.instagram.com/share/reel/Gy2iCs7zC",
            "https://www.instagram.com/share/./Gy2iCs7zC",
            "https://www.instagram.com/share/p/../Gy2iCs7zC",
            "https://www.instagram.com/share/%2e/Gy2iCs7zC",
            "https://www.instagram.com/share/%2e%2e/share/Gy2iCs7zC",
        ).forEach { url ->
            assertThat(isInstagramShareLink(url)).isTrue()
        }

        listOf(
            "https://www.instagram.com/p/Gy2iCs7zC",
            "https://www.instagram.com/reel/Gy2iCs7zC",
            "https://www.instagram.com/share/",
            "https://www.instagram.com/share//",
            "https://www.instagram.com/share/p/",
            "https://www.instagram.com/share/v/Gy2iCs7zC",
            "https://www.instagram.com/share/tv/Gy2iCs7zC",
            "https://www.instagram.com/s/Gy2iCs7zC",
            "https://instagr.am/share/Gy2iCs7zC",
            "https://ig.me/share/Gy2iCs7zC",
            "https://l.instagram.com/share/Gy2iCs7zC",
            "https://www.instagram.com.evil.example/share/Gy2iCs7zC",
            "https://www.instagram.com./share/Gy2iCs7zC",
            "https://www.instagram.com%2e/share/Gy2iCs7zC",
            "http://www.instagram.com/share/Gy2iCs7zC",
            "ftp://www.instagram.com/share/Gy2iCs7zC",
            "https://user@www.instagram.com/share/Gy2iCs7zC",
            "https://www.instagram.com:443/share/Gy2iCs7zC",
            "not a url",
        ).forEach { url ->
            assertThat(isInstagramShareLink(url)).isFalse()
        }
    }

    @Test
    fun `resolve recognizes a canonicalized share path`() = runTest {
        var requestCount = 0
        val client = HttpClient(MockEngine {
            requestCount++
            respondBadRequest()
        })
        val url = "https://www.instagram.com/share/%2e%2e/share/Gy2iCs7zC"

        assertThat(isInstagramShareLink(url)).isTrue()
        assertThat(InstagramShareLinkResolver(client).resolve(url)).isEqualTo(url)
        assertThat(requestCount).isEqualTo(1)
    }

    @Test
    fun `canonical URL contains only an allowlisted post or reel path`() {
        assertThat(
            toCanonicalInstagramUrl("https://www.instagram.com/reel/DhC0eW9ASqH/?avpt=token#fragment")
        ).isEqualTo(REEL_URL)
        assertThat(
            toCanonicalInstagramUrl("https://instagram.com/p/DhC0eW9ASqH?igsh=tracking")
        ).isEqualTo("https://www.instagram.com/p/DhC0eW9ASqH/")
        assertThat(
            toCanonicalInstagramUrl("https://www.instagram.com/accounts/login/?next=/reel/abc/")
        ).isEqualTo(null)
        assertThat(
            toCanonicalInstagramUrl("https://evil.example/reel/DhC0eW9ASqH/")
        ).isEqualTo(null)
        assertThat(
            toCanonicalInstagramUrl("http://www.instagram.com/reel/DhC0eW9ASqH/")
        ).isEqualTo(null)
    }

    @Test
    fun `resolve follows redirects with HEAD and removes query and fragment`() = runTest {
        val methods = mutableListOf<HttpMethod>()
        val userAgents = mutableListOf<String?>()
        val client = HttpClient(MockEngine { request ->
            methods += request.method
            userAgents += request.headers[HttpHeaders.UserAgent]
            when (request.url.toString()) {
                SHARE_URL -> respondRedirect("$REEL_URL?avpt=tracking#fragment")
                else -> respondOk()
            }
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client)
        val resolved = resolver.resolve(SHARE_URL)

        assertThat(resolved).isEqualTo(REEL_URL)
        assertThat(methods).isEqualTo(listOf(HttpMethod.Head, HttpMethod.Head))
        assertThat(userAgents).isEqualTo(listOf(userAgents.first(), userAgents.first()))
    }

    @Test
    fun `resolve returns the original URL for unsuccessful responses`() = runTest {
        val client = HttpClient(MockEngine { request ->
            when (request.url.toString()) {
                SHARE_URL -> respondOk()
                "https://www.instagram.com/share/bad-token" -> respondBadRequest()
                else -> respondOk()
            }
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client)

        assertThat(resolver.resolve(SHARE_URL)).isEqualTo(SHARE_URL)
        assertThat(resolver.resolve("https://www.instagram.com/share/bad-token"))
            .isEqualTo("https://www.instagram.com/share/bad-token")
    }

    @Test
    fun `resolve rejects login and non-allowlisted redirect targets`() = runTest {
        val client = HttpClient(MockEngine { request ->
            when (request.url.toString()) {
                "https://www.instagram.com/share/login-token" -> respondRedirect(
                    "https://www.instagram.com/accounts/login/?next=/reel/abc/"
                )
                "https://www.instagram.com/share/evil-token" -> respondRedirect(
                    "https://evil.example/reel/DhC0eW9ASqH/"
                )
                else -> respondOk()
            }
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client)

        assertThat(resolver.resolve("https://www.instagram.com/share/login-token"))
            .isEqualTo("https://www.instagram.com/share/login-token")
        assertThat(resolver.resolve("https://www.instagram.com/share/evil-token"))
            .isEqualTo("https://www.instagram.com/share/evil-token")
    }

    @Test
    fun `resolve returns the original URL on network failure`() = runTest {
        val client = HttpClient(MockEngine { throw IOException("network failed") }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client)

        assertThat(resolver.resolve(SHARE_URL)).isEqualTo(SHARE_URL)
    }

    @Test
    fun `resolve applies the configured timeout and returns the original URL`() = runTest {
        val client = HttpClient(MockEngine {
            delay(1_000)
            respondOk()
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client, requestTimeoutMillis = { 10L })

        assertThat(resolver.resolve(SHARE_URL)).isEqualTo(SHARE_URL)
    }

    @Test
    fun `timeout preference is read for every share resolution`() = runTest {
        val client = HttpClient(MockEngine { respondOk() }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }
        var timeoutReads = 0
        val resolver = InstagramShareLinkResolver(client, requestTimeoutMillis = {
            timeoutReads++
            15_000L
        })

        resolver.resolve(SHARE_URL)
        resolver.resolve(SHARE_URL)

        assertThat(timeoutReads).isEqualTo(2)
    }

    @Test
    fun `cleartext share URL is rejected without a request`() = runTest {
        var requestCount = 0
        val client = HttpClient(MockEngine {
            requestCount++
            respondOk()
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client)
        val url = "http://www.instagram.com/share/Gy2iCs7zC"

        assertThat(resolver.resolve(url)).isEqualTo(url)
        assertThat(requestCount).isEqualTo(0)
    }

    @Test
    fun `cleartext redirect target is rejected without a request to it`() = runTest {
        val requestedUrls = mutableListOf<String>()
        val client = HttpClient(MockEngine { request ->
            requestedUrls += request.url.toString()
            if (request.url.toString() == SHARE_URL) {
                respondRedirect("http://www.instagram.com/reel/DhC0eW9ASqH/")
            } else {
                respondOk()
            }
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
            install(HttpRedirect) {
                allowHttpsDowngrade = false
            }
        }

        val resolver = InstagramShareLinkResolver(client)

        assertThat(resolver.resolve(SHARE_URL)).isEqualTo(SHARE_URL)
        assertThat(requestedUrls).isEqualTo(listOf(SHARE_URL))
    }

    @Test
    fun `non-positive timeout is treated as infinite and the request is made`() = runTest {
        listOf(0L, -1L).forEach { configuredTimeout ->
            var requestCount = 0
            val client = HttpClient(MockEngine {
                requestCount++
                respondOk()
            }) {
                install(HttpTimeout) {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                }
            }

            val resolver = InstagramShareLinkResolver(
                client = client,
                requestTimeoutMillis = { configuredTimeout },
            )

            assertThat(resolver.resolve(SHARE_URL)).isEqualTo(SHARE_URL)
            assertThat(requestCount).isEqualTo(1)
        }
    }

    @Test
    fun `non-share URL is returned unchanged without a request`() = runTest {
        var requestCount = 0
        val client = HttpClient(MockEngine {
            requestCount++
            respondOk()
        }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }

        val resolver = InstagramShareLinkResolver(client)
        val url = "https://www.instagram.com/p/DhC0eW9ASqH/?img_index=2"

        assertThat(resolver.resolve(url)).isEqualTo(url)
        assertThat(requestCount).isEqualTo(0)
    }
}
