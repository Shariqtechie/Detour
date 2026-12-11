package fe.linksheet.module.resolver.util

import android.app.usage.UsageStats
import android.content.ComponentName
import android.content.pm.ResolveInfo
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.app.core.IAppInfo
import app.linksheet.feature.app.extension.activityDescriptor
import fe.linksheet.module.database.entity.PreferredApp
import fe.linksheet.module.resolver.FilteredBrowserList
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class AppSorter(
    private val queryAndAggregateUsageStats: (beginTime: Long, endTime: Long) -> Map<String, UsageStats>,
    private val toActivityAppInfo: (ResolveInfo, installTime: Long?) -> ActivityAppInfo,
    private val clock: Clock,
    private val usageStatsPeriod: Duration = 14.days,
) {
    private val emptyComparator: Comparator<ActivityAppInfo> = Comparator { _, _ -> 0 }

    fun sort(
        appList: FilteredBrowserList,
        lastChosen: PreferredApp?,
        historyMap: Map<String, Long>,
        returnLastChosen: Boolean = true,
        typedComponents: Set<ComponentName>? = null,
        plainFacts: Map<ComponentName, PlainActivityFact>? = null,
        launcherSet: Set<ComponentName> = emptySet(),
        chosenDownloaders: Set<String> = emptySet(),
        twoStagePicker: Boolean = false,
    ): Pair<List<ActivityAppInfo>, ActivityAppInfo?> {
        val infos = toDisplay(appList.apps, appList.browsers)
        val filtered = when {
            lastChosen?.alwaysPreferred == true || returnLastChosen -> maybeGetAndRemoveLastChosen(infos, lastChosen)
            else -> null
        }

        val comparator = listOfNotNull(
            createHistoryComparator(historyMap),
            createUsageStatComparator(),
            IAppInfo.Label.comparator
        ).fold(emptyComparator) { current, next -> current.then(next) }

        val sorted = infos.values.sortedWith(comparator)
        return openWithTargets(
            apps = sorted,
            plainFacts = plainFacts,
            typedComponents = typedComponents,
            launcherSet = launcherSet,
            chosenDownloaders = chosenDownloaders,
            twoStagePicker = twoStagePicker,
        ) to filtered
    }

    private fun maybeGetAndRemoveLastChosen(
        infos: MutableMap<String, ActivityAppInfo>,
        lastChosen: PreferredApp?,
    ): ActivityAppInfo? {
        if (lastChosen == null) return null

        val lastChosenEntry = infos.entries
            .firstOrNull { it.value.componentName == lastChosen.cmp }

        return infos.remove(lastChosenEntry?.key)
    }

    private fun createHistoryComparator(historyMap: Map<String, Long>?): Comparator<IAppInfo>? {
        if (historyMap == null) return null
        return compareByDescending { app -> historyMap[app.packageName] ?: -1L }
    }

    @OptIn(ExperimentalTime::class)
    private fun createUsageStatComparator(): Comparator<IAppInfo> {
        val now = clock.now()
        val sinceTime = now - usageStatsPeriod
        val usageStatsMap = queryAndAggregateUsageStats(sinceTime.toEpochMilliseconds(), now.toEpochMilliseconds())

        return compareByDescending { app -> usageStatsMap[app.packageName]?.totalTimeInForeground ?: -1L }
    }

    private fun toDisplay(
        apps: List<ResolveInfo>,
        browsers: List<ResolveInfo>,
    ): MutableMap<String, ActivityAppInfo> {
        val map = mutableMapOf<String, ActivityAppInfo>()

        for (app in apps) {
            val info = toActivityAppInfo(app, null)
            map[app.activityInfo.activityDescriptor] = info
        }

        for (browser in browsers) {
            val info = toActivityAppInfo(browser, null)
            map[browser.activityInfo.activityDescriptor] = info
        }

        return map
    }
}

/**
 * Resolves the "Open with" rows for one link from per-activity facts.
 * Download-role activities of two-role packages are removed; a chosen downloader with exactly one
 * matching activity is removed too when the two-stage picker is on (empty selection = no rule).
 * Launcher activities are never hidden. Null facts disable splitting and collapse components only.
 */
internal fun openWithTargets(
    apps: List<ActivityAppInfo>,
    plainFacts: Map<ComponentName, PlainActivityFact>?,
    typedComponents: Set<ComponentName>?,
    launcherSet: Set<ComponentName> = emptySet(),
    chosenDownloaders: Set<String> = emptySet(),
    twoStagePicker: Boolean = false,
): List<ActivityAppInfo> {
    if (plainFacts == null || typedComponents == null) return dedupeAppTargets(apps)

    fun roleOf(app: ActivityAppInfo): ActivityRole = classifyRole(
        activityComponent = app.componentName,
        plainFacts = plainFacts,
        typedResolvedSet = typedComponents,
        launcherSet = launcherSet,
    )

    val chosenHidden = if (twoStagePicker && chosenDownloaders.isNotEmpty()) {
        apps.filter { app ->
            app.packageName in chosenDownloaders &&
                plainFacts.keys.count { it.packageName == app.packageName } == 1 &&
                app.componentName in typedComponents &&
                app.componentName !in launcherSet
        }.mapTo(HashSet()) { it.componentName }
    } else {
        emptySet()
    }

    return dedupeAppTargets(apps, ::roleOf)
        .filter { roleOf(it) != ActivityRole.DOWNLOAD && it.componentName !in chosenHidden }
}

/**
 * Collapses only true duplicates: identical components, or rows with the same
 * package, role and label. Different roles of the same package are kept.
 * Without a [roleOf] all rows are treated as unknown and only identical
 * components collapse.
 */
internal fun dedupeAppTargets(
    apps: List<ActivityAppInfo>,
    roleOf: ((ActivityAppInfo) -> ActivityRole)? = null,
): List<ActivityAppInfo> {
    if (roleOf == null) {
        val seen = HashSet<String>()
        return apps.filter { seen.add(it.componentName.flattenToString()) }
    }

    val seen = HashSet<Triple<String, ActivityRole, String>>()
    return apps.filter { seen.add(Triple(it.packageName, roleOf(it), it.label)) }
}
