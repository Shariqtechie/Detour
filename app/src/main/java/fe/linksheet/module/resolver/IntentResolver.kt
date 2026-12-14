package fe.linksheet.module.resolver

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import app.linksheet.mozilla.components.support.utils.SafeIntent

interface IntentResolver {
    val events: StateFlow<ResolveEvent>
    val interactions: StateFlow<ResolverInteraction>

    /**
     * Late results for downloadability and link previews. The sheet shows the app
     * choices first and merges these in when they arrive (upstream #751).
     */
    val metadataUpdates: Flow<IntentResolveResult.Default>
        get() = emptyFlow()

    suspend fun resolve(intent: SafeIntent, options: ResolveOptions): IntentResolveResult

    suspend fun warmup()
}
