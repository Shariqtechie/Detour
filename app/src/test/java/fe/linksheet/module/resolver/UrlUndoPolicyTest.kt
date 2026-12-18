package fe.linksheet.module.resolver

import app.linksheet.feature.engine.core.step.EngineStepId
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUndoPolicyTest {
    @Test
    fun `manual edit always shows undo`() {
        assertTrue(
            UrlUndoPolicy.shouldShowUndo(
                edited = true,
                masterEnabled = false,
                changedFeatures = emptySet(),
                switches = UndoSwitches(),
            )
        )
    }

    @Test
    fun `automatic change shows undo when master and changed feature are enabled`() {
        assertTrue(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                masterEnabled = true,
                changedFeatures = setOf(EngineStepId.InstagramShare),
                switches = UndoSwitches(),
            )
        )
    }

    @Test
    fun `automatic change hides undo when changed feature is disabled`() {
        assertFalse(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                masterEnabled = true,
                changedFeatures = setOf(EngineStepId.ClearURLs),
                switches = UndoSwitches(clearUrls = false),
            )
        )
    }

    @Test
    fun `mixed changed features show undo when any changed feature is enabled`() {
        val switches = UndoSwitches(
            clearUrls = false,
            instagramShareLinkCleaner = true,
            fastForward = false,
            followRedirects = false,
            amp2Html = false,
            resolveEmbeds = false,
            libRedirect = false,
        )

        assertTrue(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                masterEnabled = true,
                changedFeatures = setOf(EngineStepId.ClearURLs, EngineStepId.InstagramShare),
                switches = switches,
            )
        )

        assertFalse(UrlUndoPolicy.isUndoEnabled(EngineStepId.ClearURLs, switches))
        assertTrue(UrlUndoPolicy.isUndoEnabled(EngineStepId.InstagramShare, switches))
        assertFalse(UrlUndoPolicy.isUndoEnabled(EngineStepId.FastForward, switches))
        assertFalse(UrlUndoPolicy.isUndoEnabled(EngineStepId.FollowRedirects, switches))
        assertFalse(UrlUndoPolicy.isUndoEnabled(EngineStepId.Amp2Html, switches))
        assertFalse(UrlUndoPolicy.isUndoEnabled(EngineStepId.Embed, switches))
        assertFalse(UrlUndoPolicy.isUndoEnabled(EngineStepId.LibRedirect, switches))
    }

    @Test
    fun `master disabled hides automatic undo even when feature switches are enabled`() {
        assertFalse(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                masterEnabled = false,
                changedFeatures = EngineStepId.entries.toSet(),
                switches = UndoSwitches(),
            )
        )
    }

    @Test
    fun `empty or unknown changed features never show automatic undo`() {
        assertFalse(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                masterEnabled = true,
                changedFeatures = emptySet(),
                switches = UndoSwitches(),
            )
        )

        val unknownFeature = mockk<EngineStepId>()
        assertFalse(UrlUndoPolicy.isUndoEnabled(unknownFeature, UndoSwitches()))
    }
}
