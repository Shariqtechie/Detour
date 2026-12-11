@file:OptIn(ExperimentalTime::class)

package fe.linksheet.module.resolver.util

import android.content.ComponentName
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

    private fun plainFactsOf(vararg apps: ActivityAppInfo): Map<ComponentName, PlainActivityFact> =
        apps.associate {
            it.componentName to PlainActivityFact(
                schemes = setOf("https"),
                hasDataTypeFilter = false,
                browsable = true,
            )
        }

    private fun components(apps: List<ActivityAppInfo>): List<String> =
        apps.map { it.componentName.flattenToString() }

    @org.junit.Test
    fun `package with both roles keeps the open activity in open with`() {
        val browser = target("p", "Same", "p.Browser")
        val download = target("p", "Same", "p.Download")

        val result = openWithTargets(
            apps = listOf(browser, download),
            plainFacts = plainFactsOf(browser, download),
            typedComponents = setOf(download.componentName),
        )

        assertThat(components(result)).isEqualTo(listOf("p/p.Browser"))
    }

    @org.junit.Test
    fun `1DM style swap keeps the launcher browser and hides the download activity`() {
        val browser = target("idm", "1DM", "idm.BrowserActivity")
        val download = target("idm", "1DM", "idm.DownloadActivity")

        val result = openWithTargets(
            apps = listOf(download, browser),
            plainFacts = plainFactsOf(browser, download),
            typedComponents = setOf(browser.componentName, download.componentName),
            launcherSet = setOf(browser.componentName),
        )

        assertThat(components(result)).isEqualTo(listOf("idm/idm.BrowserActivity"))
    }

    @org.junit.Test
    fun `package with a single role is unchanged`() {
        val only = target("p", "Same", "p.Only")

        assertThat(components(openWithTargets(listOf(only), plainFactsOf(only), setOf(only.componentName))))
            .isEqualTo(listOf("p/p.Only"))
        assertThat(components(openWithTargets(listOf(only), plainFactsOf(only), emptySet())))
            .isEqualTo(listOf("p/p.Only"))
    }

    @org.junit.Test
    fun `identical component is collapsed`() {
        val first = target("p", "Same", "p.First")
        val duplicate = target("p", "Same", "p.First")

        val result = openWithTargets(listOf(first, duplicate), plainFacts = null, typedComponents = null)

        assertThat(components(result)).isEqualTo(listOf("p/p.First"))
    }

    @org.junit.Test
    fun `same package role and label is collapsed`() {
        val first = target("p", "Same", "p.First")
        val second = target("p", "Same", "p.Second")

        val result = openWithTargets(
            apps = listOf(first, second),
            plainFacts = plainFactsOf(first, second),
            typedComponents = emptySet(),
        )

        assertThat(components(result)).isEqualTo(listOf("p/p.First"))
    }

    @org.junit.Test
    fun `same package with different roles is not collapsed`() {
        val browser = target("p", "Same", "p.Browser")
        val download = target("p", "Same", "p.Download")
        val plainFacts = plainFactsOf(browser, download)
        val typed = setOf(download.componentName)

        fun roleOf(app: ActivityAppInfo) = classifyRole(
            activityComponent = app.componentName,
            plainFacts = plainFacts,
            typedResolvedSet = typed,
            launcherSet = emptySet(),
        )

        val result = dedupeAppTargets(listOf(browser, download), ::roleOf)

        assertThat(components(result)).isEqualTo(listOf("p/p.Browser", "p/p.Download"))
        assertThat(roleOf(browser)).isEqualTo(ActivityRole.OPEN)
        assertThat(roleOf(download)).isEqualTo(ActivityRole.DOWNLOAD)
    }

    @org.junit.Test
    fun `unknown evidence keeps both rows without splitting`() {
        val browser = target("p", "Same", "p.Browser")
        val download = target("p", "Same", "p.Download")

        val result = openWithTargets(listOf(browser, download), plainFacts = null, typedComponents = null)

        assertThat(components(result)).isEqualTo(listOf("p/p.Browser", "p/p.Download"))
    }

    @org.junit.Test
    fun `chosen single activity downloader is hidden only when two stage picker is on`() {
        val only = target("p", "Same", "p.Download")
        val plainFacts = plainFactsOf(only)
        val typed = setOf(only.componentName)

        val on = openWithTargets(
            apps = listOf(only),
            plainFacts = plainFacts,
            typedComponents = typed,
            chosenDownloaders = setOf("p"),
            twoStagePicker = true,
        )
        assertThat(on).isEqualTo(emptyList<ActivityAppInfo>())

        val off = openWithTargets(
            apps = listOf(only),
            plainFacts = plainFacts,
            typedComponents = typed,
            chosenDownloaders = setOf("p"),
            twoStagePicker = false,
        )
        assertThat(components(off)).isEqualTo(listOf("p/p.Download"))
    }

    @org.junit.Test
    fun `unchosen single activity downloader stays in open with`() {
        val only = target("p", "Same", "p.Download")

        val result = openWithTargets(
            apps = listOf(only),
            plainFacts = plainFactsOf(only),
            typedComponents = setOf(only.componentName),
            chosenDownloaders = setOf("q"),
            twoStagePicker = true,
        )

        assertThat(components(result)).isEqualTo(listOf("p/p.Download"))
    }

    @org.junit.Test
    fun `chosen launcher activity is never hidden`() {
        val only = target("p", "Same", "p.Browser")

        val result = openWithTargets(
            apps = listOf(only),
            plainFacts = plainFactsOf(only),
            typedComponents = setOf(only.componentName),
            launcherSet = setOf(only.componentName),
            chosenDownloaders = setOf("p"),
            twoStagePicker = true,
        )

        assertThat(components(result)).isEqualTo(listOf("p/p.Browser"))
    }
}
