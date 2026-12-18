package fe.linksheet.module.preference

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.preference.app.DefaultAppPreferenceRepository
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class ClearURLsPreferencesTest : BaseUnitTest {
    @Test
    fun `generic ClearURLs stays disabled when its key is absent`() {
        val repository = DefaultAppPreferenceRepository(applicationContext)
        val preference = AppPreferences.useClearUrls

        assertThat(repository.hasStoredValue(preference)).isFalse()
        assertThat(repository.get(preference)).isFalse()

        repository.put(preference, true)

        assertThat(repository.get(preference)).isTrue()
    }
}
