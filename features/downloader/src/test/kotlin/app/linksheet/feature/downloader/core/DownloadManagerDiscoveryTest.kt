package app.linksheet.feature.downloader.core

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

class DownloadManagerDiscoveryTest {

    private fun activity(packageName: String, activityName: String, label: String? = null) =
        DownloadManagerActivity(packageName, activityName, label)

    @Test
    fun `system and bluetooth packages are excluded`() {
        val selected = selectDownloadManagerActivities(
            activities = listOf(
                activity("android", "com.android.internal.app.ResolverActivity"),
                activity("com.android.bluetooth", "com.android.bluetooth.opp.BluetoothOppLauncherActivity"),
                activity("com.android.packageinstaller", "com.android.packageinstaller.InstallStart"),
                activity("com.google.android.packageinstaller", "com.google.android.packageinstaller.InstallStart"),
            ),
            browserPackages = emptySet(),
        )

        assertThat(selected).isEmpty()
    }

    @Test
    fun `pure browsers are excluded`() {
        val selected = selectDownloadManagerActivities(
            activities = listOf(
                activity("com.android.chrome", "org.chromium.chrome.browser.ChromeActivity", "Chrome"),
            ),
            browserPackages = setOf("com.android.chrome"),
        )

        assertThat(selected).isEmpty()
    }

    @Test
    fun `known download manager keeps its download activity and drops the browser activity`() {
        val selected = selectDownloadManagerActivities(
            activities = listOf(
                activity("idm.internet.download.manager", "idm.internet.download.manager.BrowserActivity", "1DM"),
                activity("idm.internet.download.manager", "idm.internet.download.manager.DownloadActivity", "1DM"),
            ),
            browserPackages = setOf("idm.internet.download.manager"),
        )

        assertThat(selected.map { it.activityName })
            .containsExactly("idm.internet.download.manager.DownloadActivity")
    }

    @Test
    fun `only one activity is kept per package`() {
        val selected = selectDownloadManagerActivities(
            activities = listOf(
                activity("com.abdownloadmanager", "com.abdownloadmanager.MainActivity", "AB DM"),
                activity("com.abdownloadmanager", "com.abdownloadmanager.AddDownloadActivity", "AB DM"),
                activity("com.abdownloadmanager", "com.abdownloadmanager.download.DownloadServiceActivity", "AB DM"),
            ),
            browserPackages = emptySet(),
        )

        assertThat(selected.map { it.packageName }).containsExactly("com.abdownloadmanager")
        assertThat(selected.size).isEqualTo(1)
    }

    @Test
    fun `a browser package with a download activity is kept when it is a known download manager`() {
        val selected = selectDownloadManagerActivities(
            activities = listOf(
                activity("com.dv.adm", "com.dv.adm.BrowserActivity", "ADM"),
                activity("com.dv.adm", "com.dv.adm.DownloadActivity", "ADM"),
            ),
            browserPackages = setOf("com.dv.adm"),
        )

        assertThat(selected.single().activityName).isEqualTo("com.dv.adm.DownloadActivity")
    }

    @Test
    fun `unknown browser packages are dropped even if they handle downloads`() {
        val selected = selectDownloadManagerActivities(
            activities = listOf(
                activity("com.example.shop", "com.example.shop.MainActivity", "Shop"),
            ),
            browserPackages = setOf("com.example.shop"),
        )

        assertThat(selected).isEmpty()
    }

    @Test
    fun `download activities are preferred over add and main activities`() {
        val best = pickDownloadActivity(
            packageName = "com.example.dm",
            activities = listOf(
                activity("com.example.dm", "com.example.dm.MainActivity", "DM"),
                activity("com.example.dm", "com.example.dm.AddActivity", "DM"),
                activity("com.example.dm", "com.example.dm.DownloadActivity", "DM"),
            ),
            browserPackages = emptySet(),
        )

        assertThat(best?.activityName).isEqualTo("com.example.dm.DownloadActivity")
    }

    @Test
    fun `legacy package selection picks a non browser activity`() {
        val best = pickDownloadActivity(
            listOf(
                activity("com.example.dm", "com.example.dm.BrowserActivity", "DM"),
                activity("com.example.dm", "com.example.dm.HandlerActivity", "DM"),
            )
        )

        assertThat(best?.activityName).isEqualTo("com.example.dm.HandlerActivity")
    }

    @Test
    fun `browser and webview activity names are recognised case insensitively`() {
        assertThat(isBrowserActivity("com.example.WebViewActivity", null)).isTrue()
        assertThat(isBrowserActivity("com.example.BrowserActivity", null)).isTrue()
        assertThat(isBrowserActivity("com.example.DownloadActivity", "Downloader")).isFalse()
    }
}
