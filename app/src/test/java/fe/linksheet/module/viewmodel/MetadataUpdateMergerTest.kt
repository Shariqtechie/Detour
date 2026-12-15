package fe.linksheet.module.viewmodel

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.downloader.core.DownloadCheckResult
import fe.linksheet.module.resolver.IntentResolveResult
import fe.linksheet.module.resolver.ResolveModuleStatus
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class MetadataUpdateMergerTest : BaseUnitTest {
    private val merger = MetadataUpdateMerger()

    private fun result(
        url: String,
        downloadable: DownloadCheckResult? = null,
        isDownloadCheckRunning: Boolean = false,
    ) = IntentResolveResult.Default(
        intent = Intent(),
        uri = Uri.parse(url),
        referrer = null,
        unfurlResult = null,
        referringPackageName = null,
        resolved = emptyList(),
        filteredItem = null,
        isRegularPreferredApp = false,
        resolveModuleStatus = ResolveModuleStatus(),
        downloadable = downloadable,
        isDownloadCheckRunning = isDownloadCheckRunning,
    )

    @Test
    fun `test update which arrives before the result is kept`() {
        val update = result("https://example.com/file.pdf", DownloadCheckResult.Downloadable("file.pdf"))

        assertNull(merger.onUpdate(update, current = null))
        assertEquals(update, merger.onResult(result("https://example.com/file.pdf")))
    }

    @Test
    fun `test update for the shown link is applied right away`() {
        val current = result("https://example.com/file.pdf")
        val update = result("https://example.com/file.pdf", DownloadCheckResult.Downloadable("file.pdf"))

        assertEquals(update, merger.onUpdate(update, current))
    }

    @Test
    fun `test update for an older link is dropped`() {
        val current = result("https://example.com/other")
        val update = result("https://example.com/file.pdf", DownloadCheckResult.Downloadable("file.pdf"))

        assertNull(merger.onUpdate(update, current))
        assertNull(merger.onResult(result("https://example.com/other")))
    }

    @Test
    fun `test updates of different links do not overwrite each other`() {
        val first = result("https://example.com/first", DownloadCheckResult.Downloadable("first.pdf"))
        val second = result("https://example.com/second", DownloadCheckResult.Downloadable("second.pdf"))

        assertNull(merger.onUpdate(first, current = null))
        assertNull(merger.onUpdate(second, current = null))

        assertEquals(first, merger.onResult(result("https://example.com/first")))
        assertEquals(second, merger.onResult(result("https://example.com/second")))
    }

    @Test
    fun `test an update is only applied once`() {
        val update = result("https://example.com/file.pdf", DownloadCheckResult.Downloadable("file.pdf"))

        assertNull(merger.onUpdate(update, current = null))
        assertEquals(update, merger.onResult(result("https://example.com/file.pdf")))
        assertNull(merger.onResult(result("https://example.com/file.pdf")))
    }
}
