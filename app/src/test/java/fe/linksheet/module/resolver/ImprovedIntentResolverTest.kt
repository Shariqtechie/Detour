package fe.linksheet.module.resolver

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.downloader.core.DownloaderMode
import assertk.assertThat
import assertk.assertions.isEqualTo
import fe.linksheet.testlib.core.BaseUnitTest
import fe.linksheet.util.privacy.InstagramShareTokenPolicy
import fe.std.test.Table2Builder
import fe.std.test.TestFunction
import fe.std.test.tableTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class ImprovedIntentResolverTest : BaseUnitTest {
    private data class Input(
        val enabled: Boolean,
        val mode: FollowRedirectsMode,
        val skipBrowser: Boolean,
        val isReferrerBrowser: Boolean,
        val hasManualFlag: Boolean
    )

    @Test
    fun `unresolved share token suppresses automatic network stages`() {
        listOf(
            "https://www.instagram.com/share/SecretShareToken",
            "https://www.instagram.com./share/SecretShareToken",
            "https://www.instagram.com%2e/share/SecretShareToken",
        ).forEach { url ->
            val sensitive = InstagramShareTokenPolicy.containsToken(url)

            assertThat(sensitive).isEqualTo(true)
            assertThat(
                ImprovedIntentResolver.shouldFollowRedirects(
                    enabled = true,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = false,
                    isReferrerBrowser = false,
                    hasManualFlag = false,
                    sensitiveShareToken = sensitive,
                )
            ).isEqualTo(false)
            assertThat(
                ImprovedIntentResolver.shouldRunDownloader(
                    enabled = true,
                    mode = DownloaderMode.Auto,
                    isRegularPreferredApp = false,
                    hasManualFlag = false,
                    sensitiveShareToken = sensitive,
                )
            ).isEqualTo(false)
            assertThat(
                ImprovedIntentResolver.shouldRunPreviewUrl(
                    enabled = true,
                    previewUrlSkipBrowser = false,
                    isReferrerBrowser = false,
                    isRegularPreferredApp = false,
                    sensitiveShareToken = sensitive,
                )
            ).isEqualTo(false)
        }
    }

    @Test
    fun `canonical Instagram URL remains eligible for automatic network stages`() {
        listOf(
            "https://www.instagram.com/p/DhC0eW9ASqH/",
            "https://www.instagram.com/reel/DhC0eW9ASqH/",
        ).forEach { url ->
            val sensitive = InstagramShareTokenPolicy.containsToken(url)

            assertThat(sensitive).isEqualTo(false)
            assertThat(
                ImprovedIntentResolver.shouldFollowRedirects(
                    enabled = true,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = false,
                    isReferrerBrowser = false,
                    hasManualFlag = false,
                    sensitiveShareToken = sensitive,
                )
            ).isEqualTo(true)
            assertThat(
                ImprovedIntentResolver.shouldRunDownloader(
                    enabled = true,
                    mode = DownloaderMode.Auto,
                    isRegularPreferredApp = false,
                    hasManualFlag = false,
                    sensitiveShareToken = sensitive,
                )
            ).isEqualTo(true)
            assertThat(
                ImprovedIntentResolver.shouldRunPreviewUrl(
                    enabled = true,
                    previewUrlSkipBrowser = false,
                    isReferrerBrowser = false,
                    isRegularPreferredApp = false,
                    sensitiveShareToken = sensitive,
                )
            ).isEqualTo(true)
        }
    }

    @Test
    fun `test shouldFollowRedirects`() = dataTest(
        data = tableTest<Input, Boolean>("input", "result")
            .row(
                column1 = Input(
                    enabled = true,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = false,
                    isReferrerBrowser = false,
                    hasManualFlag = false
                ),
                column2 = true
            )
            .row(
                column1 = Input(
                    enabled = false,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = false,
                    isReferrerBrowser = false,
                    hasManualFlag = false
                ),
                column2 = false
            )
            .row(
                column1 = Input(
                    enabled = true,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = true,
                    isReferrerBrowser = false,
                    hasManualFlag = false
                ),
                column2 = true
            )
            .row(
                column1 = Input(
                    enabled = true,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = true,
                    isReferrerBrowser = true,
                    hasManualFlag = false
                ),
                column2 = false
            )
            .row(
                column1 = Input(
                    enabled = true,
                    mode = FollowRedirectsMode.Auto,
                    skipBrowser = true,
                    isReferrerBrowser = true,
                    hasManualFlag = true
                ),
                column2 = false
            ),
        test = { (enabled, mode, skipBrowser, isReferrerBrowser, hasManualFlag) ->
            ImprovedIntentResolver.shouldFollowRedirects(enabled, mode, skipBrowser, isReferrerBrowser, hasManualFlag)
        },
        assert = { result, expected ->
            assertThat(result).isEqualTo(expected)
        }
    )
}

fun <I, R> dataTest(
    data: Table2Builder<I, R>,
    test: TestFunction<I, R>,
    assert: (R, R) -> Unit
) {
    val wrapper = data.test2(test)
    wrapper.forAll { input, expected ->
        val result = runTest(input)
        assert(result, expected)
    }
}
