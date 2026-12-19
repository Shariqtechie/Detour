package app.linksheet.feature.engine.core

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.downloader.core.Downloader
import app.linksheet.feature.engine.core.EngineDatabaseTestRule
import app.linksheet.feature.engine.core.context.DefaultEngineRunContext
import app.linksheet.feature.engine.core.context.SkipUrlModifiersExtra
import app.linksheet.feature.engine.core.fetcher.DownloadLinkFetcher
import app.linksheet.feature.engine.core.fetcher.preview.PreviewFetchResult
import app.linksheet.feature.engine.core.fetcher.preview.PreviewLinkFetcher
import app.linksheet.feature.engine.core.fetcher.preview.PreviewSource
import app.linksheet.feature.engine.core.modifier.InstagramShareLinkModifier
import app.linksheet.feature.engine.core.modifier.LibRedirectLinkModifier
import app.linksheet.feature.engine.core.resolver.InstagramShareLinkResolver
import app.linksheet.feature.engine.core.resolver.amp2html.Amp2HtmlLinkResolver
import app.linksheet.feature.engine.core.resolver.amp2html.Amp2HtmlResult
import app.linksheet.feature.engine.core.resolver.amp2html.Amp2HtmlSource
import app.linksheet.feature.engine.core.resolver.followredirects.FollowRedirectsLinkResolver
import app.linksheet.feature.engine.core.resolver.followredirects.FollowRedirectsResult
import app.linksheet.feature.engine.core.resolver.followredirects.FollowRedirectsSource
import app.linksheet.feature.engine.database.repository.CacheRepository
import app.linksheet.feature.libredirect.LibRedirectResolver
import app.linksheet.feature.libredirect.LibRedirectResult
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import fe.linksheet.testlib.core.BaseUnitTest
import fe.std.result.IResult
import fe.std.result.success
import fe.std.uri.StdUrl
import fe.std.uri.toStdUrlOrThrow
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondBadRequest
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.engine.mock.respondRedirect
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.time.Clock

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class LinkEnginePrivacyTest : BaseUnitTest {
    companion object {
        private const val SHARE_URL = "https://www.instagram.com/share/SecretShareToken"
        private const val CANONICALIZED_SHARE_URL =
            "https://www.instagram.com/share/./SecretShareToken"
        private const val TRAILING_DOT_SHARE_URL =
            "https://www.instagram.com./share/SecretShareToken"
        private const val ENCODED_TRAILING_DOT_SHARE_URL =
            "https://www.instagram.com%2e/share/SecretShareToken"
        private const val CLEAR_TEXT_SHARE_URL = "http://www.instagram.com/share/SecretShareToken"
        private const val CANONICAL_URL = "https://www.instagram.com/p/DhC0eW9ASqH/"
    }

    @get:Rule
    private val rule = EngineDatabaseTestRule(applicationContext)

    private val dispatcher = StandardTestDispatcher()

    private val cacheRepository by lazy {
        CacheRepository(
            rule.database.htmlCacheDao(),
            rule.database.previewCacheDao(),
            rule.database.resolvedUrlCacheDao(),
            rule.database.resolveTypeDao(),
            rule.database.urlEntryDao(),
            clock = Clock.System,
            incognitoMode = { false },
        )
    }

    @Test
    fun `unresolved share tokens skip automatic engine stages and persistence`() = runTest(dispatcher) {
        var dedicatedRequestCount = 0
        var followRequestCount = 0
        var ampRequestCount = 0
        var previewRequestCount = 0
        var downloadRequestCount = 0
        val libRedirectResolver = mockk<LibRedirectResolver>()
        coEvery {
            libRedirectResolver.resolve(any<String>(), any<Boolean>())
        } returns LibRedirectResult.NotRedirected
        val dedicatedClient = HttpClient(MockEngine {
            dedicatedRequestCount++
            respondBadRequest()
        })
        val downloadClient = HttpClient(MockEngine {
            downloadRequestCount++
            respondOk()
        })
        val followSource = FollowRedirectsSource {
            followRequestCount++
            FollowRedirectsResult.LocationHeader(CANONICAL_URL).success
        }
        val ampSource = countingAmpSource { ampRequestCount++ }
        val previewSource = countingPreviewSource { previewRequestCount++ }
        val engine = createEngine(
            dedicatedClient = dedicatedClient,
            downloadClient = downloadClient,
            followSource = followSource,
            ampSource = ampSource,
            previewSource = previewSource,
            libRedirectResolver = libRedirectResolver,
        )

        listOf(
            SHARE_URL,
            CANONICALIZED_SHARE_URL,
            TRAILING_DOT_SHARE_URL,
            ENCODED_TRAILING_DOT_SHARE_URL,
            CLEAR_TEXT_SHARE_URL,
        ).forEach { url ->
            val (_, result) = engine.process(url.toStdUrlOrThrow())
            assertThat(result)
                .isInstanceOf<UrlEngineResult>()
                .prop(UrlEngineResult::url)
                .isEqualTo(url.toStdUrlOrThrow())

            engine.fetch(url.toStdUrlOrThrow(), DefaultEngineRunContext()).collect {}

            assertThat(rule.database.urlEntryDao().getUrlEntry(url)).isNull()
        }

        assertThat(dedicatedRequestCount).isEqualTo(2)
        assertThat(followRequestCount).isEqualTo(0)
        assertThat(ampRequestCount).isEqualTo(0)
        assertThat(previewRequestCount).isEqualTo(0)
        assertThat(downloadRequestCount).isEqualTo(0)
        coVerify(exactly = 0) {
            libRedirectResolver.resolve(any<String>(), any<Boolean>())
        }
        assertThat(
            rule.database.urlEntryDao().getAll().first()
                .none { it.url.contains("SecretShareToken") }
        ).isTrue()
    }

    @Test
    fun `undo restoration does not fetch an unresolved share token`() = runTest(dispatcher) {
        var dedicatedRequestCount = 0
        var previewRequestCount = 0
        var downloadRequestCount = 0
        val libRedirectResolver = mockk<LibRedirectResolver>()
        coEvery {
            libRedirectResolver.resolve(any<String>(), any<Boolean>())
        } returns LibRedirectResult.NotRedirected
        val dedicatedClient = HttpClient(MockEngine {
            dedicatedRequestCount++
            respondBadRequest()
        })
        val downloadClient = HttpClient(MockEngine {
            downloadRequestCount++
            respondOk()
        })
        val engine = createEngine(
            dedicatedClient = dedicatedClient,
            downloadClient = downloadClient,
            followSource = FollowRedirectsSource {
                FollowRedirectsResult.LocationHeader(CANONICAL_URL).success
            },
            ampSource = countingAmpSource {},
            previewSource = countingPreviewSource { previewRequestCount++ },
            libRedirectResolver = libRedirectResolver,
        )
        val context = DefaultEngineRunContext(SkipUrlModifiersExtra)

        listOf(
            SHARE_URL,
            TRAILING_DOT_SHARE_URL,
            ENCODED_TRAILING_DOT_SHARE_URL,
        ).forEach { url ->
            val originalUrl = url.toStdUrlOrThrow()
            val (_, result) = engine.process(originalUrl, context)
            val restoredUrl = (result as UrlEngineResult).url
            engine.fetch(restoredUrl, context).collect {}

            assertThat(restoredUrl).isEqualTo(originalUrl)
            assertThat(rule.database.urlEntryDao().getUrlEntry(url)).isNull()
        }

        assertThat(dedicatedRequestCount).isEqualTo(0)
        assertThat(previewRequestCount).isEqualTo(0)
        assertThat(downloadRequestCount).isEqualTo(0)
        coVerify(exactly = 0) {
            libRedirectResolver.resolve(any<String>(), any<Boolean>())
        }
    }

    @Test
    fun `canonical share resolution keeps downstream engine stages eligible`() = runTest(dispatcher) {
        var followRequestCount = 0
        var ampRequestCount = 0
        var previewRequestCount = 0
        var downloadRequestCount = 0
        val libRedirectResolver = mockk<LibRedirectResolver>()
        coEvery {
            libRedirectResolver.resolve(any<String>(), any<Boolean>())
        } returns LibRedirectResult.NotRedirected
        val dedicatedClient = HttpClient(MockEngine { request ->
            if (request.url.toString() == SHARE_URL) {
                respondRedirect(CANONICAL_URL)
            } else {
                respondOk()
            }
        })
        val downloadClient = HttpClient(MockEngine {
            downloadRequestCount++
            respondOk()
        })
        val engine = createEngine(
            dedicatedClient = dedicatedClient,
            downloadClient = downloadClient,
            followSource = FollowRedirectsSource {
                followRequestCount++
                FollowRedirectsResult.LocationHeader(CANONICAL_URL).success
            },
            ampSource = countingAmpSource { ampRequestCount++ },
            previewSource = countingPreviewSource { previewRequestCount++ },
            libRedirectResolver = libRedirectResolver,
        )

        val (_, result) = engine.process(SHARE_URL.toStdUrlOrThrow())
        val canonicalUrl = (result as UrlEngineResult).url
        engine.fetch(canonicalUrl, DefaultEngineRunContext()).collect {}

        assertThat(canonicalUrl).isEqualTo(CANONICAL_URL.toStdUrlOrThrow())
        assertThat(followRequestCount).isEqualTo(1)
        assertThat(ampRequestCount).isEqualTo(1)
        assertThat(previewRequestCount).isEqualTo(1)
        assertThat(downloadRequestCount).isEqualTo(1)
        coVerify(exactly = 1) {
            libRedirectResolver.resolve(any<String>(), any<Boolean>())
        }
        assertThat(rule.database.urlEntryDao().getUrlEntry(SHARE_URL)).isNull()
        assertThat(rule.database.urlEntryDao().getUrlEntry(CANONICAL_URL)).isNotNull()
    }

    private fun createEngine(
        dedicatedClient: HttpClient,
        downloadClient: HttpClient,
        followSource: FollowRedirectsSource,
        ampSource: Amp2HtmlSource,
        previewSource: PreviewSource,
        libRedirectResolver: LibRedirectResolver,
    ): LinkEngine {
        return LinkEngine(
            steps = listOf(
                InstagramShareLinkModifier(
                    resolver = InstagramShareLinkResolver(dedicatedClient),
                    ioDispatcher = dispatcher,
                    enabled = { true },
                ),
                FollowRedirectsLinkResolver(
                    enabled = { true },
                    ioDispatcher = dispatcher,
                    source = followSource,
                    cacheRepository = cacheRepository,
                    allowDarknets = { false },
                    allowNonPublic = { false },
                    followOnlyKnownTrackers = { false },
                    useLocalCache = { true },
                ),
                Amp2HtmlLinkResolver(
                    enabled = { true },
                    ioDispatcher = dispatcher,
                    source = ampSource,
                    cacheRepository = cacheRepository,
                    allowDarknets = { false },
                    allowNonPublic = { false },
                    useLocalCache = { true },
                ),
                LibRedirectLinkModifier(
                    resolver = libRedirectResolver,
                    ioDispatcher = dispatcher,
                    enabled = { true },
                ),
            ),
            fetchers = listOf(
                DownloadLinkFetcher(
                    enabled = { true },
                    ioDispatcher = dispatcher,
                    downloader = Downloader(downloadClient),
                ),
                PreviewLinkFetcher(
                    enabled = { true },
                    source = previewSource,
                    cacheRepository = cacheRepository,
                    useLocalCache = { true },
                ),
            ),
            dispatcher = dispatcher,
        )
    }

    private fun countingAmpSource(onRequest: () -> Unit): Amp2HtmlSource {
        return object : Amp2HtmlSource {
            override suspend fun resolve(url: StdUrl): IResult<Amp2HtmlResult> {
                onRequest()
                return Amp2HtmlResult.NothingToResolve(url).success
            }

            override suspend fun parseHtml(
                htmlText: String,
                url: StdUrl,
            ): IResult<Amp2HtmlResult> {
                onRequest()
                return Amp2HtmlResult.NothingToResolve(url).success
            }
        }
    }

    private fun countingPreviewSource(onRequest: () -> Unit): PreviewSource {
        return object : PreviewSource {
            override suspend fun fetch(urlString: String): IResult<PreviewFetchResult> {
                onRequest()
                return PreviewFetchResult.NonHtmlPage(urlString).success
            }

            override suspend fun parseHtml(
                htmlText: String,
                urlString: String,
            ): IResult<PreviewFetchResult> {
                onRequest()
                return PreviewFetchResult.NonHtmlPage(urlString).success
            }
        }
    }
}
