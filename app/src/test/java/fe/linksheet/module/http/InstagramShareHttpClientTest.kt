package fe.linksheet.module.http

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isNull
import io.ktor.client.engine.okhttp.OkHttpEngine
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.pluginOrNull
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class InstagramShareHttpClientTest : BaseUnitTest {
    @Test
    fun `dedicated share client has no persistent cache or logging interceptors`() {
        createInstagramShareHttpClient().use { client ->
            val engine = client.engine as OkHttpEngine
            val okHttpClient = requireNotNull(engine.config.preconfigured)

            assertThat(client.pluginOrNull(Logging)).isNull()
            assertThat(okHttpClient.cache).isNull()
            assertThat(okHttpClient.interceptors).isEmpty()
            assertThat(okHttpClient.networkInterceptors).isEmpty()
        }
    }
}
