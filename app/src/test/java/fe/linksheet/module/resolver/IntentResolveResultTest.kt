package fe.linksheet.module.resolver

import android.content.Intent
import android.content.pm.ComponentInfo
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.AppInfo
import app.linksheet.feature.downloader.core.DownloadCheckResult
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The results of a resolve and the metadata updates which follow them.
 *
 * A metadata update only carries the answers which took time. The app the sheet opens - the app of
 * an "always" choice or the fallback browser of the bypass - belongs to the result itself, so a
 * late answer can never turn the sheet back into the ordinary app list.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class IntentResolveResultTest : BaseUnitTest {

    @Test
    fun `a metadata update keeps the bypass target`() {
        val bypassTarget = appInfo("com.browser")
        val base = result(filteredItem = bypassTarget, isRegularPreferredApp = true)

        val update = base.withMetadata(
            downloadable = DownloadCheckResult.NonDownloadable,
            unfurlResult = null,
            isDownloadCheckRunning = false,
        )

        assertThat(update.filteredItem).isEqualTo(bypassTarget)
        assertThat(update.isRegularPreferredApp).isTrue()
        assertThat(update.app).isEqualTo(bypassTarget)
        assertThat(update.hasAutoLaunchApp).isTrue()
    }

    @Test
    fun `a metadata update keeps the app of an always choice`() {
        val always = appInfo("com.always")
        val base = result(filteredItem = always, isRegularPreferredApp = true)

        val update = base.withMetadata(
            downloadable = DownloadCheckResult.Downloadable("file.pdf"),
            unfurlResult = null,
            isDownloadCheckRunning = false,
        )

        assertThat(update.filteredItem).isEqualTo(always)
        assertThat(update.isRegularPreferredApp).isTrue()
        assertThat(update.hasAutoLaunchApp).isTrue()
    }

    @Test
    fun `a metadata update only changes the answers which took time`() {
        val base = result(filteredItem = appInfo("com.browser"), isRegularPreferredApp = true)

        val update = base.withMetadata(
            downloadable = DownloadCheckResult.Downloadable("file.pdf"),
            unfurlResult = null,
            isDownloadCheckRunning = false,
        )

        val downloadable = update.downloadable as DownloadCheckResult.Downloadable
        assertThat(downloadable.fileName).isEqualTo("file.pdf")
        assertThat(update.isDownloadCheckRunning).isFalse()
        assertThat(update.uri).isEqualTo(base.uri)
        assertThat(update.resolved).isEqualTo(base.resolved)
        assertThat(update.intent).isEqualTo(base.intent)
    }

    @Test
    fun `a result without a preferred app does not launch anything`() {
        val result = result(filteredItem = null, isRegularPreferredApp = false)

        assertThat(result.hasAutoLaunchApp).isFalse()
    }

    private fun result(
        filteredItem: ActivityAppInfo?,
        isRegularPreferredApp: Boolean,
    ) = IntentResolveResult.Default(
        intent = Intent(),
        uri = Uri.parse("https://example.com"),
        referrer = null,
        unfurlResult = null,
        referringPackageName = null,
        resolved = listOfNotNull(filteredItem),
        filteredItem = filteredItem,
        isRegularPreferredApp = isRegularPreferredApp,
        resolveModuleStatus = ResolveModuleStatus(),
    )

    private fun appInfo(packageName: String) = ActivityAppInfo(
        appInfo = AppInfo(packageName = packageName, label = packageName, flags = 0),
        componentInfo = ComponentInfo().apply {
            this.packageName = packageName
            name = "$packageName.MainActivity"
        },
        componentLabel = null,
    )
}
