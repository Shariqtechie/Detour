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
    private val plain = setOf(browser, download)
    private val typed = setOf(download)

    @org.junit.Test
    fun `plain only is open`() {
        assertThat(classifyRole(browser, plain, typed, hasDataTypeFilter = false))
            .isEqualTo(ActivityRole.OPEN)
    }

    @org.junit.Test
    fun `typed only is download`() {
        assertThat(classifyRole(download, setOf(browser), typed, hasDataTypeFilter = true))
            .isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `plain and typed with an open sibling is download`() {
        assertThat(classifyRole(download, plain, typed, hasDataTypeFilter = true))
            .isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `plain and typed without an open sibling is open`() {
        assertThat(classifyRole(download, setOf(download), typed, hasDataTypeFilter = true))
            .isEqualTo(ActivityRole.OPEN)
    }

    @org.junit.Test
    fun `data type filter without plain or typed is download`() {
        val component = ComponentName("q", "q.Download")
        assertThat(classifyRole(component, emptySet(), emptySet(), hasDataTypeFilter = true))
            .isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `unknown component is both unknown`() {
        val component = ComponentName("q", "q.Unknown")
        assertThat(classifyRole(component, emptySet(), emptySet(), hasDataTypeFilter = false))
            .isEqualTo(ActivityRole.BOTH_UNKNOWN)
    }
}
