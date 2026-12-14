package fe.linksheet.module.resolver.util

import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.mozilla.components.support.utils.toSafeIntent
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import fe.composekit.flag.IntentFlags
import fe.composekit.intent.buildIntent
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class IntentSanitizerTest : BaseUnitTest {
    @org.junit.Test
    fun test() {
        val flags = (Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                or Intent.FLAG_ACTIVITY_FORWARD_RESULT
                or Intent.FLAG_ACTIVITY_CLEAR_TOP
                or Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
        val intent = buildIntent { this@buildIntent.flags = flags }.toSafeIntent()
        val sanitized = IntentSanitizer.sanitize(intent, Intent.ACTION_VIEW, null, null)

        assertThat(sanitized.flags)
            .transform { !IntentFlags.ACTIVITY_EXCLUDE_FROM_RECENTS.contains(it) }
            .isTrue()
        assertThat(sanitized.flags)
            .transform { !IntentFlags.ACTIVITY_FORWARD_RESULT.contains(it) }
            .isTrue()
    }

    @org.junit.Test
    fun `extras are forwarded and filtered when a drop list is provided`() {
        val intent = buildIntent(Intent.ACTION_VIEW, "https://example.com".toUri()) {
            putExtra("app.extra", "kept")
            putExtra("android.support.customtabs.extra.SESSION", null as String?)
        }.toSafeIntent()

        val sanitized = IntentSanitizer.sanitize(
            intent = intent,
            action = Intent.ACTION_VIEW,
            uri = null,
            dropExtras = listOf("android.support.customtabs.extra.SESSION")
        )

        assertThat(sanitized.hasExtra("app.extra")).isTrue()
        assertThat(sanitized.hasExtra("android.support.customtabs.extra.SESSION")).isFalse()
    }

    @org.junit.Test
    fun `extras are dropped when no drop list is provided`() {
        val intent = buildIntent(Intent.ACTION_VIEW, "https://example.com".toUri()) {
            putExtra("app.extra", "dropped")
        }.toSafeIntent()

        val sanitized = IntentSanitizer.sanitize(
            intent = intent,
            action = Intent.ACTION_VIEW,
            uri = null,
            dropExtras = null
        )

        assertThat(sanitized.hasExtra("app.extra")).isFalse()
    }
}
