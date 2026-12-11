package fe.linksheet.module.update

/** The notification stage the updater is currently in, one notification id for all stages. */
enum class UpdateNotificationStage {
    None,
    Available,
    Downloading,
    Ready,
    Installing,
}

/**
 * An automatic check posts "Update available" only when the candidate is newer
 * than the installed build, is not ignored, was not already notified, the
 * updater is not busy in a later stage, notifications are allowed and the
 * update sheet is not visible.
 */
fun shouldPostUpdateAvailable(
    expectedVersionCode: Long,
    installedVersionCode: Long,
    ignoredVersionCode: Long,
    lastNotifiedVersionCode: Long,
    stage: UpdateNotificationStage,
    notificationsAllowed: Boolean,
    sheetVisible: Boolean,
): Boolean {
    if (expectedVersionCode <= installedVersionCode) return false
    if (expectedVersionCode == ignoredVersionCode) return false
    if (expectedVersionCode == lastNotifiedVersionCode) return false
    if (stage != UpdateNotificationStage.None && stage != UpdateNotificationStage.Available) return false
    return notificationsAllowed && !sheetVisible
}
