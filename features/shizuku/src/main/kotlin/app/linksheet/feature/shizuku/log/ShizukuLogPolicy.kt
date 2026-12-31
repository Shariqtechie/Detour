package app.linksheet.feature.shizuku.log

import kotlinx.coroutines.flow.StateFlow

/**
 * One gate used by every Shizuku log write.
 * The app module binds the implementation from the experiments and incognito settings.
 */
interface ShizukuLogPolicy {
    val enabled: StateFlow<Boolean>
}
