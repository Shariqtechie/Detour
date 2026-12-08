package app.linksheet.feature.downloader.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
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
    fun `browser packages are excluded`() {
        val browsers = setOf("com.android.chrome", "org.mozilla.firefox")

        assertThat(isExcludedBrowserPackage("com.android.chrome", browsers)).isTrue()
        assertThat(isExcludedBrowserPackage("org.mozilla.firefox", browsers)).isTrue()
        assertThat(isExcludedBrowserPackage("com.example.downloader", browsers)).isFalse()
    }

    @Test
    fun `known download managers are kept even when they open web links`() {
        val browsers = setOf("idm.internet.download.manager", "com.dv.adm")

        assertThat(isExcludedBrowserPackage("idm.internet.download.manager", browsers)).isFalse()
        assertThat(isExcludedBrowserPackage("com.dv.adm", browsers)).isFalse()
    }

    @Test
    fun `system and installer packages are excluded`() {
        assertThat(isExcludedBrowserPackage("android", emptySet())).isTrue()
        assertThat(isExcludedBrowserPackage("com.android.bluetooth", emptySet())).isTrue()
        assertThat(isExcludedBrowserPackage("com.android.packageinstaller", emptySet())).isTrue()
        assertThat(isExcludedBrowserPackage("com.google.android.packageinstaller", emptySet())).isTrue()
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
