package fe.linksheet.module.resolver.domainrule

/**
 * The guards of the "open unruled links directly" bypass.
 *
 * The bypass lets a link no rule applies to open straight in the fallback browser instead of the
 * app sheet. It is opt-in and it is deliberately strict: every guard has to pass, otherwise the
 * sheet is shown. A guard that fails never leaves the user without a surface - the sheet is always
 * the fallback.
 */
object RuleFallback {

    /**
     * The state of the download check of the link being resolved.
     *
     * The check is only allowed to keep the bypass away from a link which turns out to be a
     * download, so a check which is still running means "no decision yet": the sheet is shown.
     */
    enum class DownloadState {
        /** The check is done and the link is not a download. */
        FinishedNotDownloadable,

        /** The check is done and the link is a download. */
        FinishedDownloadable,

        /** The check is still running. */
        Pending,
    }

    /**
     * Decides whether the sheet can be skipped for this link.
     *
     * The bypass only happens when all of these are true:
     * - the user switched it on,
     * - a fallback browser is set and it can open this very link ([viablePackages]),
     * - the link is a web link,
     * - the app which sent the link is not the fallback browser itself,
     * - no exact "Always" choice exists for the link,
     * - no rule matched the link - not even a rule whose target is gone,
     * - the download check is done and the link is not a download.
     *
     * @param fallbackPackage the package of the fallback browser, null when no fallback is set
     * @param scheme the scheme of the link
     * @param sourcePackage the package of the app which sent the link, null when it is unknown
     * @param hasAlways whether an exact "Always" choice exists for the link
     * @param hasMatchedRule whether a rule matched the link, even if its target was not usable
     * @param downloadState the state of the download check
     * @param viablePackages the packages which can open this very link
     */
    fun shouldBypassSheet(
        enabled: Boolean,
        fallbackPackage: String?,
        scheme: String?,
        sourcePackage: String?,
        hasAlways: Boolean,
        hasMatchedRule: Boolean,
        downloadState: DownloadState,
        viablePackages: Set<String>,
    ): Boolean {
        return enabled &&
            !fallbackPackage.isNullOrBlank() &&
            fallbackPackage in viablePackages &&
            isWebScheme(scheme) &&
            sourcePackage != fallbackPackage &&
            !hasAlways &&
            !hasMatchedRule &&
            downloadState == DownloadState.FinishedNotDownloadable
    }

    /** Only web links are opened directly, everything else keeps the sheet. */
    private fun isWebScheme(scheme: String?): Boolean =
        scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)
}
