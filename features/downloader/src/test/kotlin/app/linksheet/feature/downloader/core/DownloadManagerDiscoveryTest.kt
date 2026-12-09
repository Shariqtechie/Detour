package app.linksheet.feature.downloader.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Test

class DownloadManagerDiscoveryTest {

    @Test
    fun `missing content type falls back to octet stream`() {
        assertThat(downloadIntentMimeType(null)).isEqualTo("application/octet-stream")
        assertThat(downloadIntentMimeType("")).isEqualTo("application/octet-stream")
        assertThat(downloadIntentMimeType("   ")).isEqualTo("application/octet-stream")
    }

    @Test
    fun `wildcard content type falls back to octet stream`() {
        assertThat(downloadIntentMimeType("*/*")).isEqualTo("application/octet-stream")
    }

    @Test
    fun `concrete content types are kept and parameters stripped`() {
        assertThat(downloadIntentMimeType("application/zip")).isEqualTo("application/zip")
        assertThat(downloadIntentMimeType("application/pdf; charset=binary")).isEqualTo("application/pdf")
        assertThat(downloadIntentMimeType("APPLICATION/PDF")).isEqualTo("application/pdf")
    }

    @Test
    fun `legacy selection prefers download activities over browser activities`() {
        val best = pickDownloadActivity(
            listOf(
                DownloadManagerActivity("com.example.dm", "com.example.dm.BrowserActivity", "DM"),
                DownloadManagerActivity("com.example.dm", "com.example.dm.DownloadActivity", "DM"),
                DownloadManagerActivity("com.example.dm", "com.example.dm.MainActivity", "DM"),
            )
        )

        assertThat(best?.activityName).isEqualTo("com.example.dm.DownloadActivity")
    }

    @Test
    fun `legacy selection falls back to the only available activity`() {
        val best = pickDownloadActivity(
            listOf(DownloadManagerActivity("com.example.dm", "com.example.dm.LauncherActivity", "DM"))
        )

        assertThat(best?.activityName).isEqualTo("com.example.dm.LauncherActivity")
    }
}
