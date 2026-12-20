package app.linksheet.feature.engine.core

import app.linksheet.feature.engine.core.rule.PostProcessorInput
import app.linksheet.feature.engine.core.rule.PreProcessorInput
import fe.std.uri.toStdUrlOrThrow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

internal class LinkEngineLoggingTest {
    @Test
    fun `processor input descriptions omit token urls`() {
        val tokenUrl = "https://www.instagram.com/share/SecretShareToken".toStdUrlOrThrow()

        val preDescription = PreProcessorInput(tokenUrl).safeLogDescription()
        val postDescription = PostProcessorInput(tokenUrl, tokenUrl).safeLogDescription()

        assertEquals("PreProcessorInput", preDescription)
        assertEquals("PostProcessorInput", postDescription)
        assertFalse(preDescription.contains("SecretShareToken"))
        assertFalse(postDescription.contains("SecretShareToken"))
    }

    @Test
    fun `engine result descriptions omit token urls`() {
        val tokenUrl = "https://www.instagram.com/share/SecretShareToken".toStdUrlOrThrow()

        val description = UrlEngineResult(tokenUrl).safeLogDescription()

        assertEquals("UrlEngineResult", description)
        assertFalse(description.contains("SecretShareToken"))
    }
}
