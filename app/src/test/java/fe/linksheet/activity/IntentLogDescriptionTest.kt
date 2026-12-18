package fe.linksheet.activity

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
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
}
