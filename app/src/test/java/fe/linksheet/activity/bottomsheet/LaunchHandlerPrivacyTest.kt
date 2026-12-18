package fe.linksheet.activity.bottomsheet

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import fe.composekit.mozilla.components.support.base.log.Log
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.composekit.mozilla.components.support.base.log.sink.LogSink
import fe.linksheet.testlib.core.BaseUnitTest
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class LaunchHandlerPrivacyTest : BaseUnitTest {
    @Test
    fun `failed launch log omits share token and raw intent`() {
        var loggedMessage: String? = null
        var loggedThrowable: Throwable? = null
        val sink = object : LogSink {
            override fun log(
                priority: Log.Priority,
                tag: String?,
                throwable: Throwable?,
                message: String,
            ) {
                loggedMessage = message
                loggedThrowable = throwable
            }
        }

        Log.reset()
        try {
            Log.addSink(sink)
            val intent = Intent(
                Intent.ACTION_VIEW,
                "https://www.instagram.com/share/./SecretShareToken".toUri(),
            )
            val exception = ActivityNotFoundException("No Activity found to handle $intent")
            val failure = LaunchHandler(mockk()).handleException(exception)

            logLaunchFailure(Logger("LaunchHandlerPrivacyTest"), failure)

            assertThat(loggedMessage).isEqualTo("Launch failed (ActivityNotFoundException)")
            assertThat(loggedThrowable).isNull()
            assertThat(loggedMessage.orEmpty().contains("SecretShareToken")).isFalse()
            assertThat(loggedMessage.orEmpty().contains(intent.toString())).isFalse()
        } finally {
            Log.reset()
        }
    }
}
