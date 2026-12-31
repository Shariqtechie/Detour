@file:OptIn(ExperimentalTime::class)

package fe.linksheet.module.resolver.util

import android.content.pm.ResolveInfo
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.testing.fake.PackageInfoFakes
import app.linksheet.testing.fake.asDescriptor
import app.linksheet.testing.fake.toActivityAppInfo
import app.linksheet.testing.util.listOfFirstActivityResolveInfo
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import fe.linksheet.module.resolver.FilteredBrowserList
import fe.linksheet.module.resolver.browser.BrowserMode
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.testlib.core.BaseUnitTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
class DomainRuleResolverTest : BaseUnitTest {
    companion object {
        private val chrome = listOfFirstActivityResolveInfo(PackageInfoFakes.ChromeBrowser).first()
        private val duckDuckGo = listOfFirstActivityResolveInfo(PackageInfoFakes.DuckDuckGoBrowser).first()

        /** Every app that can handle the link, before the browser mode filters the list. */
        private val unfiltered = listOf(chrome, duckDuckGo)

        private val allBrowsers = listOfFirstActivityResolveInfo(PackageInfoFakes.allBrowsers)

        /** The list the user sees: the browser mode dropped Chrome. */
        private val filtered = FilteredBrowserList(
            browserMode = BrowserMode.SelectedBrowser,
            browsers = listOf(duckDuckGo),
            apps = emptyList(),
        )

        private val sorter = AppSorter(
            queryAndAggregateUsageStats = { _, _ -> emptyMap() },
            toActivityAppInfo = { resolveInfo, _ -> resolveInfo.toActivityAppInfo() },
            clock = Clock.System,
        )
    }

    @Test
    fun `a rule target that the browser mode filtered out still wins`() {
        val rule = DomainRule("example.com", "com.android.chrome")

        val result = domainRulePreferredApp(
            scheme = "https",
            host = "example.com",
            sourcePackage = null,
            candidates = unfiltered,
            rules = listOf(rule),
            targets = emptyList(),
        )

        assertThat(result.preferredApp?.pkg).isEqualTo("com.android.chrome")
        assertThat(result.resolveInfo).isNotNull()
        assertThat(result.resolveInfo?.activityInfo?.packageName).isEqualTo("com.android.chrome")
        assertThat(result.hasMatchedRule).isTrue()

        val reInjected = filtered.reInjectRuleTarget(result.resolveInfo, allBrowsers)
        val (_, sorted) = sorter.sort(reInjected, result.preferredApp, emptyMap())

        assertThat(sorted).isNotNull()
        assertThat(sorted?.asDescriptor())
            .isEqualTo(PackageInfoFakes.ChromeBrowser.toActivityAppInfo().asDescriptor())
    }

    @Test
    fun `a rule target that cannot handle the link is not applied`() {
        val rule = DomainRule("example.com", "com.not.installed")

        val result = domainRulePreferredApp(
            scheme = "https",
            host = "example.com",
            sourcePackage = null,
            candidates = unfiltered,
            rules = listOf(rule),
            targets = emptyList(),
        )

        assertThat(result.preferredApp).isNull()
        assertThat(result.resolveInfo).isNull()
        assertThat(result.hasMatchedRule).isTrue()
    }

    @Test
    fun `a fallback browser is used when the rule target is gone`() {
        val rule = DomainRule("example.com", "com.not.installed")

        val result = domainRulePreferredApp(
            scheme = "https",
            host = "example.com",
            sourcePackage = null,
            candidates = unfiltered,
            rules = listOf(rule),
            targets = emptyList(),
            fallbackBrowser = "com.duckduckgo.mobile.android",
        )

        assertThat(result.preferredApp?.pkg).isEqualTo("com.duckduckgo.mobile.android")
        assertThat(result.resolveInfo?.activityInfo?.packageName).isEqualTo("com.duckduckgo.mobile.android")
        assertThat(result.hasMatchedRule).isTrue()
    }

    @Test
    fun `a fallback browser is not used when no rule matches`() {
        val rule = DomainRule("other.com", "com.not.installed")

        val result = domainRulePreferredApp(
            scheme = "https",
            host = "example.com",
            sourcePackage = null,
            candidates = unfiltered,
            rules = listOf(rule),
            targets = emptyList(),
            fallbackBrowser = "com.duckduckgo.mobile.android",
        )

        assertThat(result.preferredApp).isNull()
        assertThat(result.resolveInfo).isNull()
        assertThat(result.hasMatchedRule).isFalse()
    }

    @Test
    fun `a link that is not a web link never applies a rule`() {
        val rule = DomainRule("example.com", "com.android.chrome")

        val result = domainRulePreferredApp(
            scheme = "market",
            host = "details",
            sourcePackage = null,
            candidates = unfiltered,
            rules = listOf(rule),
            targets = emptyList(),
        )

        assertThat(result.preferredApp).isNull()
        assertThat(result.resolveInfo).isNull()
        assertThat(result.hasMatchedRule).isFalse()
    }

    @Test
    fun `a rule whose target is a browser wins when the browsers are in the candidate list`() {
        // The handler list holds only apps that declare this very host: a browser is missing from it.
        val handlers = emptyList<ResolveInfo>()
        val rule = DomainRule("amazon.in", "com.android.chrome")

        val withoutBrowsers = domainRulePreferredApp(
            scheme = "https",
            host = "www.amazon.in",
            sourcePackage = null,
            candidates = handlers,
            rules = listOf(rule),
            targets = emptyList(),
            fallbackBrowser = "com.duckduckgo.mobile.android",
        )
        assertThat(withoutBrowsers.preferredApp).isNull()
        assertThat(withoutBrowsers.hasMatchedRule).isTrue()

        val result = domainRulePreferredApp(
            scheme = "https",
            host = "www.amazon.in",
            sourcePackage = null,
            candidates = domainRuleCandidates(handlers, listOf(chrome)),
            rules = listOf(rule),
            targets = emptyList(),
            fallbackBrowser = "com.duckduckgo.mobile.android",
        )
        assertThat(result.preferredApp?.pkg).isEqualTo("com.android.chrome")
        assertThat(result.resolveInfo?.activityInfo?.packageName).isEqualTo("com.android.chrome")
        assertThat(result.hasMatchedRule).isTrue()
    }

    @Test
    fun `detour itself is not a source app`() {
        val rule = DomainRule("example.com", "com.android.chrome", sourcePackage = "com.android.chrome")

        val result = domainRulePreferredApp(
            scheme = "https",
            host = "example.com",
            sourcePackage = knownSourcePackage("com.android.chrome", "com.android.chrome"),
            candidates = unfiltered,
            rules = listOf(rule),
            targets = emptyList(),
        )

        assertThat(result.preferredApp).isNull()
        assertThat(result.hasMatchedRule).isFalse()
    }
}
