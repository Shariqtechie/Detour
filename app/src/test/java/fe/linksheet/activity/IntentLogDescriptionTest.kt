package fe.linksheet.activity

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.downloader.core.DownloadCheckResult
import fe.linksheet.module.resolver.IntentResolveResult
import fe.linksheet.module.resolver.ResolveModuleStatus
import fe.linksheet.module.viewmodel.BottomSheetState
import fe.linksheet.module.viewmodel.PrivateBrowsingInfoState
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class IntentLogDescriptionTest : BaseUnitTest {
    @Test
    fun `intent description excludes the tokenized data uri`() {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.instagram.com/share/SecretShareToken"),
        )

        val description = intent.safeLogDescription()

        assertTrue(description.contains("www.instagram.com"))
        assertFalse(description.contains("SecretShareToken"))
        assertFalse(description.contains("/share/"))
    }

    @Test
    fun `default state description excludes the tokenized data uri`() {
        val description = BottomSheetState.Default(
            result = defaultResult("https://www.instagram.com/share/SecretShareToken"),
            privateBrowsingInfoState = PrivateBrowsingInfoState(emptyMap()),
        ).safeLogDescription()

        assertTrue(description.contains("www.instagram.com"))
        assertFalse(description.contains("SecretShareToken"))
        assertFalse(description.contains("/share/"))
    }

    @Test
    fun `download picker state description excludes the tokenized uri`() {
        val description = BottomSheetState.DownloadPicker(
            result = defaultResult("https://www.instagram.com/share/SecretShareToken"),
            privateBrowsingInfoState = PrivateBrowsingInfoState(emptyMap()),
            uri = "https://www.instagram.com/share/SecretShareToken",
            downloadable = DownloadCheckResult.Downloadable("video.mp4"),
            managers = emptyList(),
        ).safeLogDescription()

        assertTrue(description.contains("www.instagram.com"))
        assertFalse(description.contains("SecretShareToken"))
        assertFalse(description.contains("/share/"))
    }

    private fun defaultResult(url: String) = IntentResolveResult.Default(
        intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)),
        uri = Uri.parse(url),
        referrer = null,
        unfurlResult = null,
        referringPackageName = null,
        resolved = emptyList(),
        filteredItem = null,
        isRegularPreferredApp = false,
        resolveModuleStatus = ResolveModuleStatus(),
    )
}
