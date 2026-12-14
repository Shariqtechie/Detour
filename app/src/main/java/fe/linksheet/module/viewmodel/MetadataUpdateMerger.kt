package fe.linksheet.module.viewmodel

import fe.linksheet.module.resolver.IntentResolveResult
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps the download and preview updates which arrive before the sheet shows
 * the link they belong to.
 *
 * The sheet renders the download button from the resolve result, but the
 * answer of the download check can arrive first, for example when it is
 * answered from the cache right away. Such an update must not be dropped,
 * otherwise the button never appears and the spinner keeps spinning.
 */
internal class MetadataUpdateMerger {
    private val pending = ConcurrentHashMap<String, IntentResolveResult.Default>()

    /**
     * Called for every update the resolver publishes.
     *
     * @param current the result the sheet shows right now, null while the
     * sheet is still resolving
     * @return the update which has to be applied to the sheet right away,
     * null when it has to wait for its result
     */
    fun onUpdate(
        update: IntentResolveResult.Default,
        current: IntentResolveResult.Default?,
    ): IntentResolveResult.Default? {
        if (current != null) {
            // The sheet already shows a link: only an update for that very
            // link belongs to it, an update of an older link is dropped.
            return if (current.uri == update.uri) update else null
        }

        // The sheet is still resolving, the update is applied as soon as the
        // result shows up.
        pending[key(update)] = update
        return null
    }

    /**
     * Called when the sheet starts to show a result.
     *
     * @return the update which belongs to that result, if one arrived early
     */
    fun onResult(result: IntentResolveResult.Default): IntentResolveResult.Default? =
        pending.remove(key(result))

    fun clear() {
        pending.clear()
    }

    private fun key(result: IntentResolveResult.Default): String =
        result.uri?.toString() ?: ""
}
