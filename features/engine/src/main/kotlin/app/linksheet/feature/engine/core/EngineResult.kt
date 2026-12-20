package app.linksheet.feature.engine.core

import android.content.Intent
import app.linksheet.feature.engine.core.context.EngineRunContext
import app.linksheet.feature.engine.core.context.SealedRunContext
import app.linksheet.feature.engine.core.step.EngineStepId
import fe.std.uri.StdUrl

interface EngineResult {
}

class IntentEngineResult(val intent: Intent) : EngineResult
class UrlEngineResult(
    val url: StdUrl,
    val changedFeatures: Set<EngineStepId> = emptySet(),
) : EngineResult
class ForwardOtherProfileResult(val url: StdUrl) : EngineResult

typealias SealedContextualEngineResult = Pair<SealedRunContext, EngineResult>
typealias ContextualEngineResult = Pair<EngineRunContext, EngineResult>
