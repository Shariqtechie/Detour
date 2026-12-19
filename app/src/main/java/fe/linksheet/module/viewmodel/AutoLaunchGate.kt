package fe.linksheet.module.viewmodel

/**
 * Makes sure that the sheet launches the app of a result only once.
 *
 * A metadata update carries the same app as the result it follows, so the auto launch of the sheet
 * must not happen twice for one link: the second launch would open the app over the first one.
 */
internal class AutoLaunchGate {

    @Volatile
    private var launched = false

    /** Starts a new resolve: the next launch is allowed again. */
    fun reset() {
        launched = false
    }

    /** Whether the launch may happen now. Only the first call after a [reset] returns true. */
    fun tryAcquire(): Boolean {
        if (launched) return false
        launched = true
        return true
    }
}
