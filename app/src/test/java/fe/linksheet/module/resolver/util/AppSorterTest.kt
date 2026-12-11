@file:OptIn(ExperimentalTime::class)

package fe.linksheet.module.resolver.util

import android.content.pm.ComponentInfo
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.app.core.AppInfo
import app.linksheet.testing.asPreferredApp
import app.linksheet.testing.fake.PackageInfoFakes
import app.linksheet.testing.fake.asDescriptor
import app.linksheet.testing.fake.toActivityAppInfo
import app.linksheet.testing.util.listOfFirstActivityResolveInfo
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import app.linksheet.feature.app.core.ActivityAppInfo
import fe.linksheet.module.resolver.FilteredBrowserList
import fe.linksheet.module.resolver.browser.BrowserMode
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
class AppSorterTest : BaseUnitTest {
    companion object {
        private val sorter = AppSorter(
            queryAndAggregateUsageStats = { _, _ -> emptyMap() },
            toActivityAppInfo = { resolveInfo, browser -> resolveInfo.toActivityAppInfo() },
            clock = Clock.System
        )
        private val allAppsInfoList = listOfFirstActivityResolveInfo(PackageInfoFakes.allApps)
        private val allBrowsersInfoList = listOfFirstActivityResolveInfo(PackageInfoFakes.allBrowsers)
        private val appList = FilteredBrowserList(
            browserMode = BrowserMode.AlwaysAsk,
            browsers = allBrowsersInfoList,
            apps = allAppsInfoList,
            isSingleOption = false,
            noBrowsersOnlySingleApp = false
        )
        private val appAlwaysPreferred = PackageInfoFakes.MiBrowser.asPreferredApp("google.com", true)
        private val app = PackageInfoFakes.MiBrowser.asPreferredApp("google.com", false)
    }

    @org.junit.Test
    fun `returnLastChosen true, alwaysPreferred false`() {
        val (_, filtered) = sorter.sort(appList, app, emptyMap(), false)
        assertThat(filtered).isNull()
    }

    @org.junit.Test
    fun `alwaysPreferred true`() {
        fun runTest(returnLastChosen: Boolean): ActivityAppInfo? {
            val (_, filtered) = sorter.sort(appList, appAlwaysPreferred, emptyMap(), returnLastChosen)
            return filtered
        }

        fun ActivityAppInfo?.assert() {
            assertThat(this)
                .isNotNull()
                .transform { it.asDescriptor() }
                .isEqualTo(PackageInfoFakes.MiBrowser.toActivityAppInfo().asDescriptor())
        }

        runTest(true).assert()
        runTest(false).assert()
    }

    private fun target(packageName: String, label: String, activity: String): ActivityAppInfo {
        val appInfo = AppInfo(packageName = packageName, label = label, flags = 0)
        val componentInfo = ComponentInfo().apply {
            this.packageName = packageName
            name = activity
        }
        return ActivityAppInfo(appInfo, componentInfo)
    }

    @org.junit.Test
    fun `package with both roles keeps the open activity in open with`() {
        val browser = target("p", "Same", "p.Browser")
        val download = target("p", "Same", "p.Download")

        val result = openWithTargets(
            apps = listOf(browser, download),
            typedComponents = setOf(download.componentName),
        )

        assertThat(result.map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.Browser"))
    }

    @org.junit.Test
    fun `package with a single role is unchanged`() {
        val only = target("p", "Same", "p.Only")

        assertThat(openWithTargets(listOf(only), setOf(only.componentName)).map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.Only"))
        assertThat(openWithTargets(listOf(only), emptySet()).map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.Only"))
    }

    @org.junit.Test
    fun `identical component is collapsed`() {
        val first = target("p", "Same", "p.First")
        val duplicate = target("p", "Same", "p.First")

        val result = openWithTargets(listOf(first, duplicate), typedComponents = null)

        assertThat(result.map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.First"))
    }

    @org.junit.Test
    fun `same package role and label is collapsed`() {
        val first = target("p", "Same", "p.First")
        val second = target("p", "Same", "p.Second")

        val result = openWithTargets(listOf(first, second), typedComponents = emptySet())

        assertThat(result.map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.First"))
    }

    @org.junit.Test
    fun `same package with different roles is not collapsed`() {
        val browser = target("p", "Same", "p.Browser")
        val download = target("p", "Same", "p.Download")
        val plain = setOf(browser.componentName, download.componentName)
        val typed = setOf(download.componentName)

        fun roleOf(app: ActivityAppInfo) = classifyRole(
            activityComponent = app.componentName,
            plainResolvedSet = plain,
            typedResolvedSet = typed,
            hasDataTypeFilter = app.componentName in typed,
        )

        val result = dedupeAppTargets(listOf(browser, download), ::roleOf)

        assertThat(result.map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.Browser", "p/p.Download"))
        assertThat(roleOf(browser)).isEqualTo(ActivityRole.OPEN)
        assertThat(roleOf(download)).isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `unknown mime disables splitting and label dedupe`() {
        val browser = target("p", "Same", "p.Browser")
        val download = target("p", "Same", "p.Download")

        val result = openWithTargets(listOf(browser, download), typedComponents = null)

        assertThat(result.map { it.componentName.flattenToString() })
            .isEqualTo(listOf("p/p.Browser", "p/p.Download"))
    }
}
