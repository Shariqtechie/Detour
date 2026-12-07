package fe.linksheet.module.resolver.util

import app.linksheet.feature.app.core.ActivityAppInfo

internal fun filterHiddenApps(
    apps: List<ActivityAppInfo>,
    hiddenPackages: Set<String>,
    preferredPackageName: String?,
): List<ActivityAppInfo> {
    if (hiddenPackages.isEmpty()) return apps

    val visible = apps.filter { app ->
        app.packageName !in hiddenPackages || app.packageName == preferredPackageName
    }

    return visible.ifEmpty { apps }
}
