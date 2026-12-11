package fe.linksheet.module.resolver.util

import android.content.ComponentName

enum class ActivityRole {
    OPEN,
    DOWNLOAD,
    BOTH_UNKNOWN,
}

/**
 * Classifies one activity from its resolution facts for a link, in order:
 *
 * 1. Typed-only activity (not a plain web handler) -> [ActivityRole.DOWNLOAD].
 * 2. A plain handler that is the package launcher -> [ActivityRole.OPEN], always: the launcher
 *    entry is never hidden from "Open with" and is never the download target of a two-role package.
 * 3. A plain, non-launcher handler that also matches the typed probe is [ActivityRole.DOWNLOAD]
 *    when the package exposes another open activity.
 * 4. Everything else, including no evidence, -> [ActivityRole.OPEN].
 */
fun classifyRole(
    activityComponent: ComponentName,
    plainFacts: Map<ComponentName, PlainActivityFact>,
    typedResolvedSet: Set<ComponentName>,
    launcherSet: Set<ComponentName>,
): ActivityRole {
    val inPlain = activityComponent in plainFacts
    val inTyped = activityComponent in typedResolvedSet

    return when {
        !inPlain && inTyped -> ActivityRole.DOWNLOAD
        inPlain && activityComponent in launcherSet -> ActivityRole.OPEN
        inPlain && inTyped && hasAnotherOpenActivity(
            activityComponent,
            plainFacts.keys,
            typedResolvedSet,
            launcherSet,
        ) -> ActivityRole.DOWNLOAD
        else -> ActivityRole.OPEN
    }
}

private fun hasAnotherOpenActivity(
    activityComponent: ComponentName,
    plainComponents: Set<ComponentName>,
    typedResolvedSet: Set<ComponentName>,
    launcherSet: Set<ComponentName>,
): Boolean = plainComponents.any {
    it.packageName == activityComponent.packageName &&
        it != activityComponent &&
        (it in launcherSet || it !in typedResolvedSet)
}
