package fe.linksheet.module.resolver

import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.backup.model.Amp2HtmlMappingExportModelV1
import app.linksheet.feature.backup.model.ResolvedRedirectExportModelV1
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import app.linksheet.feature.engine.core.resolver.InstagramShareLinkResolver
import app.linksheet.feature.engine.database.repository.CacheRepository
import fe.composekit.mozilla.components.support.base.log.Log
import fe.composekit.mozilla.components.support.base.log.sink.LogSink
import fe.linksheet.module.database.dao.resolver.Amp2HtmlMappingDao
import fe.linksheet.module.database.dao.resolver.ResolvedRedirectDao
import fe.linksheet.module.database.entity.resolver.Amp2HtmlMapping
import fe.linksheet.module.database.entity.resolver.ResolvedRedirect
import fe.linksheet.module.http.KtorLoggerAdapter
import fe.linksheet.module.repository.resolver.Amp2HtmlRepository
import fe.linksheet.module.repository.resolver.ResolvedRedirectRepository
import fe.linksheet.module.resolver.urlresolver.RemoteResolver
import fe.linksheet.module.resolver.urlresolver.RemoteTask
import fe.linksheet.module.resolver.urlresolver.base.LocalResolveRequest
import fe.linksheet.module.resolver.urlresolver.base.LocalTask
import fe.linksheet.module.resolver.urlresolver.base.UrlResolver
import fe.linksheet.testlib.core.BaseUnitTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondBadRequest
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class InstagramShareTokenPrivacyTest : BaseUnitTest {
    companion object {
        private const val TRAILING_DOT_SHARE_URL =
            "https://www.instagram.com./share/SecretShareToken"
        private const val ENCODED_TRAILING_DOT_SHARE_URL =
            "https://www.instagram.com%2e/share/SecretShareToken"
    }

    @Test
    fun `failed share resolution does not enter generic resolution or external service`() = runTest {
        val shareClient = HttpClient(MockEngine { respondBadRequest() }) {
            install(HttpTimeout) {
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
        }
        val instagramResolver = InstagramShareLinkResolver(shareClient)

        var localRequestCount = 0
        var cacheLookupCount = 0
        var cacheInsertCount = 0
        var remoteRequestCount = 0
        val localRequest = object : LocalResolveRequest {
            override suspend fun resolveLocal(
                url: String,
                timeout: Int,
            ): Result<fe.linksheet.module.resolver.urlresolver.ResolveResultType> {
                localRequestCount++
                return Result.failure(IllegalStateException("unexpected request"))
            }
        }
        val redirectTask = LocalTask.Redirector(
            request = localRequest,
            getForInputUrl = {
                cacheLookupCount++
                null
            },
            insert = { _, _ ->
                cacheInsertCount++
                null
            },
        )
        val ampTask = LocalTask.Amp2Html(
            request = localRequest,
            getForInputUrl = {
                cacheLookupCount++
                null
            },
            insert = { _, _ ->
                cacheInsertCount++
                null
            },
        )
        val remoteClient = HttpClient(MockEngine {
            remoteRequestCount++
            respondOk()
        })
        val cacheRepository = mockk<CacheRepository>(relaxed = true)
        val resolver = UrlResolver(
            redirectorTask = redirectTask,
            aggressiveRedirectorTask = redirectTask,
            amp2HtmlTask = ampTask,
            remoteResolver = RemoteResolver(
                apiHost = "https://resolver.example",
                token = "token",
                httpClient = remoteClient,
            ),
            cacheRepository = cacheRepository,
        )

        listOf(
            "https://www.instagram.com/share/SecretShareToken",
            "https://www.instagram.com/share/./SecretShareToken",
            "http://www.instagram.com/share/SecretShareToken",
            TRAILING_DOT_SHARE_URL,
            ENCODED_TRAILING_DOT_SHARE_URL,
        ).forEach { shareUrl ->
            val unresolvedUrl = instagramResolver.resolve(shareUrl)
            assertThat(unresolvedUrl).isEqualTo(shareUrl)

            val result = resolver.resolveRedirect(
                uri = Uri.parse(unresolvedUrl),
                localCache = true,
                resolvePredicate = null,
                aggressive = false,
                externalService = true,
                connectTimeout = 1_000,
                canAccessInternet = true,
                allowDarknets = true,
                allowLocalNetwork = true,
            )

            assertThat(result).isNull()
        }

        assertThat(localRequestCount).isEqualTo(0)
        assertThat(cacheLookupCount).isEqualTo(0)
        assertThat(cacheInsertCount).isEqualTo(0)
        assertThat(remoteRequestCount).isEqualTo(0)
        coVerify(exactly = 0) { cacheRepository.checkCache(any(), any()) }
    }

    @Test
    fun `external resolver refuses a share token before making a request`() = runTest {
        var requestCount = 0
        val client = HttpClient(MockEngine {
            requestCount++
            respondOk()
        })
        val resolver = RemoteResolver(
            apiHost = "https://resolver.example",
            token = "token",
            httpClient = client,
        )

        listOf(
            "http://www.instagram.com/share/SecretShareToken",
            "https://www.instagram.com/share/./SecretShareToken",
            TRAILING_DOT_SHARE_URL,
            ENCODED_TRAILING_DOT_SHARE_URL,
        ).forEach { shareUrl ->
            val result = resolver.resolveRemote(
                task = RemoteTask.Redirector,
                url = shareUrl,
                timeout = 1_000,
                remoteResolveUrlField = "resolvedUrl",
            )

            assertThat(result.isFailure).isEqualTo(true)
        }
        assertThat(requestCount).isEqualTo(0)
    }

    @Test
    fun `redirect cache does not persist or export a share token`() = runTest {
        val dao = mockk<ResolvedRedirectDao>()
        val sensitive = ResolvedRedirect(
            shortUrl = "https://www.instagram.com/share/SecretShareToken",
            resolvedUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val canonicalizedSensitive = ResolvedRedirect(
            shortUrl = "https://www.instagram.com/share/./SecretShareToken",
            resolvedUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val trailingDotSensitive = ResolvedRedirect(
            shortUrl = TRAILING_DOT_SHARE_URL,
            resolvedUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val encodedTrailingDotSensitive = ResolvedRedirect(
            shortUrl = ENCODED_TRAILING_DOT_SHARE_URL,
            resolvedUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val safe = ResolvedRedirect(
            shortUrl = "https://t.co/JvpSaTXZDi",
            resolvedUrl = "https://linksheet.app/",
        )
        every { dao.getAll() } returns flowOf(
            listOf(
                sensitive,
                canonicalizedSensitive,
                trailingDotSensitive,
                encodedTrailingDotSensitive,
                safe,
            )
        )
        coEvery { dao.insertReplace(any<ResolvedRedirect>()) } returns 1L
        val repository = ResolvedRedirectRepository(dao = dao, incognitoMode = { false })

        assertThat(repository.insert(sensitive.shortUrl, sensitive.resolvedUrl!!)).isNull()
        assertThat(
            repository.insert(canonicalizedSensitive.shortUrl, canonicalizedSensitive.resolvedUrl!!)
        ).isNull()
        assertThat(
            repository.insert(trailingDotSensitive.shortUrl, trailingDotSensitive.resolvedUrl!!)
        ).isNull()
        assertThat(
            repository.insert(
                encodedTrailingDotSensitive.shortUrl,
                encodedTrailingDotSensitive.resolvedUrl!!,
            )
        ).isNull()
        coVerify(exactly = 0) { dao.insertReplace(any<ResolvedRedirect>()) }

        assertThat(repository.exportAll()).isEqualTo(
            listOf(
                ResolvedRedirectExportModelV1(
                    shortUrl = safe.shortUrl,
                    resolvedUrl = safe.resolvedUrl,
                )
            )
        )
    }

    @Test
    fun `amp cache does not persist or export a share token`() = runTest {
        val dao = mockk<Amp2HtmlMappingDao>()
        val sensitive = Amp2HtmlMapping(
            ampUrl = "https://www.instagram.com/share/SecretShareToken",
            canonicalUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val canonicalizedSensitive = Amp2HtmlMapping(
            ampUrl = "https://www.instagram.com/share/./SecretShareToken",
            canonicalUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val trailingDotSensitive = Amp2HtmlMapping(
            ampUrl = TRAILING_DOT_SHARE_URL,
            canonicalUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val encodedTrailingDotSensitive = Amp2HtmlMapping(
            ampUrl = ENCODED_TRAILING_DOT_SHARE_URL,
            canonicalUrl = "https://www.instagram.com/p/DhC0eW9ASqH/",
        )
        val safe = Amp2HtmlMapping(
            ampUrl = "https://example.com/amp/article",
            canonicalUrl = "https://example.com/article",
        )
        every { dao.getAll() } returns flowOf(
            listOf(
                sensitive,
                canonicalizedSensitive,
                trailingDotSensitive,
                encodedTrailingDotSensitive,
                safe,
            )
        )
        coEvery { dao.insertReplace(any<Amp2HtmlMapping>()) } returns 1L
        val repository = Amp2HtmlRepository(dao = dao, incognitoMode = { false })

        assertThat(repository.insert(sensitive.ampUrl, sensitive.canonicalUrl!!)).isNull()
        assertThat(
            repository.insert(canonicalizedSensitive.ampUrl, canonicalizedSensitive.canonicalUrl!!)
        ).isNull()
        assertThat(
            repository.insert(trailingDotSensitive.ampUrl, trailingDotSensitive.canonicalUrl!!)
        ).isNull()
        assertThat(
            repository.insert(
                encodedTrailingDotSensitive.ampUrl,
                encodedTrailingDotSensitive.canonicalUrl!!,
            )
        ).isNull()
        coVerify(exactly = 0) { dao.insertReplace(any<Amp2HtmlMapping>()) }

        assertThat(repository.exportAll()).isEqualTo(
            listOf(
                Amp2HtmlMappingExportModelV1(
                    ampUrl = safe.ampUrl,
                    canonicalUrl = safe.canonicalUrl,
                    isCacheHit = true,
                )
            )
        )
    }

    @Test
    fun `generic Ktor logging redacts trailing root label share tokens`() {
        val loggedMessages = mutableListOf<String>()
        val sink = object : LogSink {
            override fun log(
                priority: Log.Priority,
                tag: String?,
                throwable: Throwable?,
                message: String,
            ) {
                loggedMessages += message
            }
        }

        Log.reset()
        try {
            Log.addSink(sink)
            KtorLoggerAdapter.log("Request URL: $TRAILING_DOT_SHARE_URL")
            KtorLoggerAdapter.log("Request URL: $ENCODED_TRAILING_DOT_SHARE_URL")
        } finally {
            Log.reset()
        }

        assertThat(loggedMessages).isEqualTo(
            listOf(
                "Request URL: https://www.instagram.com/share/<redacted>",
                "Request URL: https://www.instagram.com/share/<redacted>",
            )
        )
    }
}
