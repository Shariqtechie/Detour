package app.linksheet.feature.engine.core

import app.linksheet.feature.engine.core.context.DefaultEngineRunContext
import app.linksheet.feature.engine.core.context.EngineRunContext
import app.linksheet.feature.engine.core.context.SkipUrlModifiersExtra
import app.linksheet.feature.engine.core.rule.PostProcessorInput
import app.linksheet.feature.engine.core.rule.PostProcessorRule
import app.linksheet.feature.engine.core.rule.PreProcessorInput
import app.linksheet.feature.engine.core.rule.PreProcessorRule
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import fe.std.uri.toStdUrlOrThrow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

internal class LinkEngineSkipAllTest {
    @Test
    fun `skip all bypasses pre and post processor rules`() = runTest {
        val originalUrl = "https://www.instagram.com/share/OriginalToken".toStdUrlOrThrow()
        val changedUrl = "https://www.instagram.com/reel/ChangedToken".toStdUrlOrThrow()
        var preRuleCalls = 0
        var postRuleCalls = 0

        val preRule = object : PreProcessorRule {
            context(context: EngineRunContext)
            override suspend fun checkRule(input: PreProcessorInput): EngineResult? {
                preRuleCalls++
                return UrlEngineResult(changedUrl)
            }
        }
        val postRule = object : PostProcessorRule {
            context(context: EngineRunContext)
            override suspend fun checkRule(input: PostProcessorInput): EngineResult? {
                postRuleCalls++
                return UrlEngineResult(changedUrl)
            }
        }

        val engine = LinkEngine(
            steps = emptyList(),
            rules = listOf(preRule, postRule),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val context = DefaultEngineRunContext(SkipUrlModifiersExtra)

        val (_, result) = engine.process(originalUrl, context)

        assertThat(result)
            .isInstanceOf<UrlEngineResult>()
            .prop(UrlEngineResult::url)
            .isEqualTo(originalUrl)
        assertThat(preRuleCalls).isEqualTo(0)
        assertThat(postRuleCalls).isEqualTo(0)
    }
}
