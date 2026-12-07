package fe.linksheet.composable.page.settings.bottomsheet.hiddenapps

import app.linksheet.feature.app.core.IAppInfo
import fe.linksheet.R
import fe.linksheet.extension.android.SYSTEM_APP_FLAGS

internal enum class HiddenAppsFilter(val labelRes: Int) {
    All(R.string.hidden_apps_filter_all),
    Installed(R.string.hidden_apps_filter_installed),
    System(R.string.hidden_apps_filter_system),
}

internal fun <T : IAppInfo> filterHiddenAppsByType(
    apps: List<T>,
    filter: HiddenAppsFilter,
): List<T> {
    if (filter == HiddenAppsFilter.All) return apps
    return apps.filter { app -> filter.matches(app) }
}

private fun HiddenAppsFilter.matches(app: IAppInfo): Boolean {
    return when (this) {
        HiddenAppsFilter.All -> true
        HiddenAppsFilter.Installed -> app.flags !in SYSTEM_APP_FLAGS
        HiddenAppsFilter.System -> app.flags in SYSTEM_APP_FLAGS
    }
}

internal fun <T : IAppInfo> hiddenAppsFirst(
    apps: List<T>,
    hiddenAtOpen: Set<String>,
): List<T> {
    if (hiddenAtOpen.isEmpty()) return apps.sortedWith(IAppInfo.Label.comparator)

    val (hidden, visible) = apps.partition { it.packageName in hiddenAtOpen }
    return hidden.sortedWith(IAppInfo.Label.comparator) + visible.sortedWith(IAppInfo.Label.comparator)
}
