package app.linksheet.feature.downloader.core

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import fe.linksheet.util.mime.MimeType
import fe.std.uri.toStdUrlOrThrow
import org.junit.Test

class DownloadDetectionTest {

    @Test
    fun `file urls are detected from their extension`() {
        assertThat(isDownloadUrlPath("https://example.com/file.zip".toStdUrlOrThrow())).isTrue()
        assertThat(isDownloadUrlPath("https://example.com/file.apk".toStdUrlOrThrow())).isTrue()
        assertThat(isDownloadUrlPath("https://example.com/photo.JPG".toStdUrlOrThrow())).isTrue()
        assertThat(isDownloadUrlPath("https://example.com/download?file=a.zip".toStdUrlOrThrow())).isTrue()
        assertThat(isDownloadUrlPath("https://example.com/a/b/movie.mkv#t=10".toStdUrlOrThrow())).isTrue()
    }

    @Test
    fun `page urls are not detected as downloads`() {
        assertThat(isDownloadUrlPath("https://example.com/".toStdUrlOrThrow())).isFalse()
        assertThat(isDownloadUrlPath("https://example.com/index.html".toStdUrlOrThrow())).isFalse()
        assertThat(isDownloadUrlPath("https://example.com/page.php".toStdUrlOrThrow())).isFalse()
        assertThat(isDownloadUrlPath("https://example.com/download".toStdUrlOrThrow())).isFalse()
    }

    @Test
    fun `attachment disposition is always a download`() {
        assertThat(isDownloadHeaders(true, MimeType.TEXT_HTML, null)).isTrue()
        assertThat(isDownloadHeaders(false, MimeType.TEXT_HTML, null)).isFalse()
    }

    @Test
    fun `non page content types are downloads`() {
        assertThat(isDownloadHeaders(false, "application/pdf", 1000)).isTrue()
        assertThat(isDownloadHeaders(false, "video/mp4; codecs=avc1", 1000)).isTrue()
        assertThat(isDownloadHeaders(false, "application/octet-stream", null)).isTrue()
        assertThat(isDownloadHeaders(false, "text/html; charset=utf-8", 1000)).isFalse()
        assertThat(isDownloadHeaders(false, "application/json", 1000)).isFalse()
        assertThat(isDownloadHeaders(false, null, 1000)).isFalse()
    }

    @Test
    fun `file name prefers the disposition`() {
        val url = "https://example.com/download.php".toStdUrlOrThrow()

        assertThat(fileNameFromHeaders("report.pdf", "application/pdf", url))
            .isEqualTo("report.pdf")
        assertThat(fileNameFromHeaders(null, "application/pdf", url))
            .isEqualTo("download.php.pdf")
        assertThat(fileNameFromHeaders(null, MimeType.TEXT_HTML, url))
            .isEqualTo("download.php")
    }

    @Test
    fun `download mime type never stays a page type`() {
        assertThat(downloadMimeType("application/pdf; q=1")).isEqualTo("application/pdf")
        assertThat(downloadMimeType(MimeType.TEXT_HTML)).isEqualTo("application/octet-stream")
        assertThat(downloadMimeType(null)).isEqualTo("application/octet-stream")
    }

    @Test
    fun `download mime type is derived from the file name`() {
        assertThat(downloadMimeTypeForFileName("report.pdf")).isEqualTo("application/pdf")
        assertThat(downloadMimeTypeForFileName("archive.zip")).isEqualTo("application/zip")
        assertThat(downloadMimeTypeForFileName("page.html")).isEqualTo("application/octet-stream")
        assertThat(downloadMimeTypeForFileName("file.unknown-ext")).isEqualTo("application/octet-stream")
        assertThat(downloadMimeTypeForFileName(null)).isEqualTo("application/octet-stream")
    }

    @Test
    fun `extension extraction ignores query and fragment`() {
        assertThat("https://example.com/a.zip?token=x".toStdUrlOrThrow().fileExtension())
            .isEqualTo("zip")
        assertThat("https://example.com/a.zip#frag".toStdUrlOrThrow().fileExtension())
            .isEqualTo("zip")
        assertThat("https://example.com/download".toStdUrlOrThrow().fileExtension())
            .isNull()
    }
}