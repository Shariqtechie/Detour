package fe.linksheet.module.resolver

import app.linksheet.feature.engine.core.step.EngineStepId

/** Decides whether the undo chip is shown under the url in the bottom sheet. */
object UrlUndoPolicy {
    /** Which URL-changing features the user allows to be undone. */
    data class UndoSwitches(
        val clearUrls: Boolean = true,
        val instagramShareLinkCleaner: Boolean = true,
        val fastForward: Boolean = true,
        val followRedirects: Boolean = true,
        val amp2Html: Boolean = true,
        val resolveEmbeds: Boolean = true,
        val libRedirect: Boolean = true,
    )

    fun shouldShowUndo(
        edited: Boolean,
        urlChanged: Boolean,
        masterEnabled: Boolean,
        changedFeatures: Set<EngineStepId>,
        switches: UndoSwitches,
    ): Boolean {
        if (edited) return true
        if (!urlChanged) return false
        if (!masterEnabled) return false
        return changedFeatures.any { isUndoEnabled(it, switches) }
    }

    @Suppress("REDUNDANT_ELSE_IN_WHEN")
    fun isUndoEnabled(feature: EngineStepId, switches: UndoSwitches): Boolean = when (feature) {
        EngineStepId.ClearURLs -> switches.clearUrls
        EngineStepId.InstagramShare -> switches.instagramShareLinkCleaner
        EngineStepId.FastForward -> switches.fastForward
        EngineStepId.FollowRedirects -> switches.followRedirects
        EngineStepId.Amp2Html -> switches.amp2Html
        EngineStepId.Embed -> switches.resolveEmbeds
        EngineStepId.LibRedirect -> switches.libRedirect
        else -> false
    }
}
