package app.linksheet.feature.downloader.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import fe.std.uri.toStdUrlOrThrow
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test

internal class DownloaderInstagramShareTokenTest {
    @Test
    fun `sensitive share URL never reaches the network or download cache`() = runTest {
        var requestCount = 0
        val client = HttpClient(MockEngine {
            requestCount++
            respondOk()
        })
        val downloader = Downloader(client)
        val shareUrl = "https://www.instagram.com/share/SecretShareToken".toStdUrlOrThrow()

        assertThat(downloader.checkIsDownloadable(shareUrl))
            .isEqualTo(DownloadCheckResult.NonDownloadable)
        assertThat(downloader.isNonHtmlContentUri(shareUrl, 15))
            .isEqualTo(DownloadCheckResult.NonDownloadable)
        assertThat(downloader.cachedDownloadCheck(shareUrl)).isNull()
        assertThat(requestCount).isEqualTo(0)
    }

    @Test
    fun `canonical Instagram URL remains eligible for a download check`() = runBlocking {
        var requestCount = 0
        val client = HttpClient(MockEngine {
            requestCount++
            respondOk()
        })
        val downloader = Downloader(client)
        val canonicalUrl = "https://www.instagram.com/p/DhC0eW9ASqH/".toStdUrlOrThrow()

        downloader.checkIsDownloadable(canonicalUrl)

        assertThat(requestCount).isEqualTo(1)
    }
}
