package fe.linksheet.module.resolver.util

import android.content.ComponentName
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
class RoleClassifierTest : BaseUnitTest {
    private val browser = ComponentName("p", "p.Browser")
    private val download = ComponentName("p", "p.Download")

    private fun facts(vararg components: ComponentName): Map<ComponentName, PlainActivityFact> =
        components.associateWith {
            PlainActivityFact(schemes = setOf("https"), hasDataTypeFilter = false, browsable = true)
        }

    @org.junit.Test
    fun `plain only is open`() {
        assertThat(classifyRole(browser, facts(browser, download), setOf(download), emptySet()))
            .isEqualTo(ActivityRole.OPEN)
    }

    @org.junit.Test
    fun `typed only is download`() {
        assertThat(classifyRole(download, facts(browser), setOf(download), emptySet()))
            .isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `launcher in plain is open even when it matches the typed probe`() {
        assertThat(classifyRole(browser, facts(browser, download), setOf(browser, download), setOf(browser)))
            .isEqualTo(ActivityRole.OPEN)
    }

    @org.junit.Test
    fun `1DM style download activity is download when the launcher is the open sibling`() {
        assertThat(classifyRole(download, facts(browser, download), setOf(browser, download), setOf(browser)))
            .isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `non launcher typed with an open sibling is download`() {
        assertThat(classifyRole(download, facts(browser, download), setOf(download), emptySet()))
            .isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `single role non launcher stays open`() {
        assertThat(classifyRole(download, facts(download), setOf(download), emptySet()))
            .isEqualTo(ActivityRole.OPEN)
    }

    @org.junit.Test
    fun `unknown component falls back to open`() {
        val component = ComponentName("q", "q.Unknown")
        assertThat(classifyRole(component, emptyMap(), emptySet(), emptySet()))
            .isEqualTo(ActivityRole.OPEN)
    }
}
