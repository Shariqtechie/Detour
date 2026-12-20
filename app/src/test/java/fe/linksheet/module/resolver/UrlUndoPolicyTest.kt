package fe.linksheet.module.resolver

import app.linksheet.feature.engine.core.step.EngineStepId
import fe.linksheet.module.resolver.UrlUndoPolicy.UndoSwitches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUndoPolicyTest {
    @Test
    fun `manual edit always shows undo`() {
        assertTrue(
            UrlUndoPolicy.shouldShowUndo(
                edited = true,
                urlChanged = false,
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
                urlChanged = true,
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
                urlChanged = true,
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
                urlChanged = true,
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
                urlChanged = true,
                masterEnabled = false,
                changedFeatures = EngineStepId.entries.toSet(),
                switches = UndoSwitches(),
            )
        )
    }

    @Test
    fun `automatic undo hides when the final url matches the original`() {
        assertFalse(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                urlChanged = false,
                masterEnabled = true,
                changedFeatures = setOf(EngineStepId.InstagramShare),
                switches = UndoSwitches(),
            )
        )
    }

    @Test
    fun `each changed feature maps to its own undo switch`() {
        EngineStepId.entries.forEach { feature ->
            assertTrue(
                "Expected $feature to map to its own enabled undo switch",
                UrlUndoPolicy.isUndoEnabled(feature, switchesFor(feature)),
            )
        }
    }

    @Test
    fun `empty changed feature set never shows automatic undo`() {
        assertFalse(
            UrlUndoPolicy.shouldShowUndo(
                edited = false,
                urlChanged = true,
                masterEnabled = true,
                changedFeatures = emptySet(),
                switches = UndoSwitches(),
            )
        )
    }

    private fun switchesFor(feature: EngineStepId): UndoSwitches {
        val disabled = UndoSwitches(
            clearUrls = false,
            instagramShareLinkCleaner = false,
            fastForward = false,
            followRedirects = false,
            amp2Html = false,
            resolveEmbeds = false,
            libRedirect = false,
        )

        return when (feature) {
            EngineStepId.ClearURLs -> disabled.copy(clearUrls = true)
            EngineStepId.InstagramShare -> disabled.copy(instagramShareLinkCleaner = true)
            EngineStepId.FastForward -> disabled.copy(fastForward = true)
            EngineStepId.FollowRedirects -> disabled.copy(followRedirects = true)
            EngineStepId.Amp2Html -> disabled.copy(amp2Html = true)
            EngineStepId.Embed -> disabled.copy(resolveEmbeds = true)
            EngineStepId.LibRedirect -> disabled.copy(libRedirect = true)
        }
    }
}
