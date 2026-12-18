package fe.linksheet.activity.bottomsheet

import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.AndroidRuntimeException
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.ActivityOptionsCompat
import fe.composekit.mozilla.components.support.base.log.logger.Logger

class LaunchHandler(private val launcher: ActivityResultLauncher<Intent>) {
    fun start(intent: Intent): LaunchResult {
        try {
            launcher.launch(intent, ActivityOptionsCompat.makeBasic())
            return LaunchResult.Success
        } catch (e: Exception) {
            return handleException(e)
        }
    }

    fun handleException(ex: Exception): LaunchFailure {
        val exceptionType = ex::class.simpleName ?: ex.javaClass.name
        return when (ex) {
            is ActivityNotFoundException -> LaunchResult.NotFound(exceptionType)
            is SecurityException -> LaunchResult.NotAllowed(exceptionType)
            is AndroidRuntimeException -> LaunchResult.Other(exceptionType)
            is IllegalArgumentException -> LaunchResult.Illegal(exceptionType)
            is IllegalStateException -> LaunchResult.Illegal(exceptionType)
            else -> LaunchResult.Unknown(exceptionType)
        }
    }
}

sealed interface LaunchResult {
    data object Success : LaunchResult
    class NotFound(exceptionType: String) : LaunchFailure(exceptionType)
    class NotAllowed(exceptionType: String) : LaunchFailure(exceptionType)
    class Illegal(exceptionType: String) : LaunchFailure(exceptionType)
    class Other(exceptionType: String) : LaunchFailure(exceptionType)
    class Unknown(exceptionType: String) : LaunchFailure(exceptionType)
}

sealed class LaunchFailure(val exceptionType: String) : LaunchResult

/** Logs a launch failure without retaining the original exception or its message. */
internal fun logLaunchFailure(logger: Logger, failure: LaunchFailure) {
    logger.error("Launch failed (${failure.exceptionType})")
}
