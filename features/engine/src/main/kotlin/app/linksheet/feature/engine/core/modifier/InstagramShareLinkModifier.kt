package app.linksheet.feature.engine.core.modifier

import app.linksheet.feature.engine.core.context.EngineRunContext
import app.linksheet.feature.engine.core.resolver.InstagramShareLinkResolver
import app.linksheet.feature.engine.core.step.EngineStepId
import app.linksheet.feature.engine.core.step.InPlaceStep
import app.linksheet.feature.engine.core.step.StepResult
import fe.std.uri.StdUrl
import fe.std.uri.toStdUrlOrThrow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstagramShareLinkModifier(
    private val resolver: InstagramShareLinkResolver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    override val enabled: () -> Boolean,
) : LinkModifier<InstagramShareLinkModifyOutput>, InPlaceStep {
    override val id = EngineStepId.InstagramShare

    override suspend fun warmup() = Unit

    context(context: EngineRunContext)
    override suspend fun runStep(url: StdUrl): InstagramShareLinkModifyOutput? = withContext(ioDispatcher) {
        val original = url.toString()
        val resolved = resolver.resolve(original)
        if (resolved == original) null else InstagramShareLinkModifyOutput(resolved.toStdUrlOrThrow())
    }
}

data class InstagramShareLinkModifyOutput(override val url: StdUrl) : StepResult
