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
    ): Pair<List<ActivityAppInfo>, ActivityAppInfo?> {
        val infos = toDisplay(appList.apps, appList.browsers)
        val plainComponents = infos.values.map { it.componentName }.toSet()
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
        return openWithTargets(sorted, typedComponents, plainComponents) to filtered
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
 * Resolves the "Open with" rows for one link. When the link's MIME type is
 * known, download-role activities of packages that also expose an open-role
 * activity are removed here: those packages belong in the downloader picker.
 * A null [typedComponents] means the MIME type is unknown, so no splitting
 * happens and only identical components are collapsed.
 */
internal fun openWithTargets(
    apps: List<ActivityAppInfo>,
    typedComponents: Set<ComponentName>?,
    plainComponents: Set<ComponentName> = apps.map { it.componentName }.toSet(),
): List<ActivityAppInfo> {
    if (typedComponents == null) return dedupeAppTargets(apps)

    fun roleOf(app: ActivityAppInfo): ActivityRole = classifyRole(
        activityComponent = app.componentName,
        plainResolvedSet = plainComponents,
        typedResolvedSet = typedComponents,
        hasDataTypeFilter = app.componentName in typedComponents,
    )

    return dedupeAppTargets(apps, ::roleOf)
        .filter { roleOf(it) != ActivityRole.DOWNLOAD }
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
