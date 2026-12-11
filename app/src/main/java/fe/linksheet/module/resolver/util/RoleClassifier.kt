package fe.linksheet.module.resolver.util

import android.content.ComponentName

enum class ActivityRole {
    OPEN,
    DOWNLOAD,
    BOTH_UNKNOWN,
}

/**
 * Classifies a resolved activity for one link.
 *
 * - [ActivityRole.OPEN] when the activity resolves the plain untyped web link.
 * - [ActivityRole.DOWNLOAD] when it only resolves the typed link, or when it
 *   declares a data type filter and shares its package with an open-role
 *   activity (a download-manager package exposing both roles).
 * - [ActivityRole.BOTH_UNKNOWN] when there is not enough evidence; callers
 *   must treat this as [ActivityRole.OPEN] so nothing disappears.
 */
fun classifyRole(
    activityComponent: ComponentName,
    plainResolvedSet: Set<ComponentName>,
    typedResolvedSet: Set<ComponentName>,
    hasDataTypeFilter: Boolean,
): ActivityRole {
    val inPlain = activityComponent in plainResolvedSet
    val inTyped = activityComponent in typedResolvedSet

    return when {
        !inPlain && (inTyped || hasDataTypeFilter) -> ActivityRole.DOWNLOAD
        inPlain && inTyped && hasDataTypeFilter &&
            hasOpenSibling(activityComponent, plainResolvedSet, typedResolvedSet) -> ActivityRole.DOWNLOAD
        inPlain -> ActivityRole.OPEN
        else -> ActivityRole.BOTH_UNKNOWN
    }
}

private fun hasOpenSibling(
    activityComponent: ComponentName,
    plainResolvedSet: Set<ComponentName>,
    typedResolvedSet: Set<ComponentName>,
): Boolean = plainResolvedSet.any {
    it.packageName == activityComponent.packageName &&
        it != activityComponent &&
        it !in typedResolvedSet
}
