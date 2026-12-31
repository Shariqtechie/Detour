package app.linksheet.feature.shizuku.log

import android.os.Build
import app.linksheet.feature.shizuku.ShizukuCommandResult
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicReference

interface ShizukuLogger {
    fun info(category: String, message: String, detail: String? = null)
    fun warn(category: String, message: String, detail: String? = null)
    fun error(category: String, message: String, throwable: Throwable? = null)
    fun logEnvironment()
    fun logCommand(args: Array<String>, result: ShizukuCommandResult, elapsedMs: Long, extra: String? = null)
    fun logCommandFailure(args: Array<String>, throwable: Throwable, elapsedMs: Long, extra: String? = null)
}

object NoOpShizukuLogger : ShizukuLogger {
    override fun info(category: String, message: String, detail: String?) = Unit
    override fun warn(category: String, message: String, detail: String?) = Unit
    override fun error(category: String, message: String, throwable: Throwable?) = Unit
    override fun logEnvironment() = Unit
    override fun logCommand(args: Array<String>, result: ShizukuCommandResult, elapsedMs: Long, extra: String?) = Unit
    override fun logCommandFailure(args: Array<String>, throwable: Throwable, elapsedMs: Long, extra: String?) = Unit
}

class DefaultShizukuLogger(
    private val store: ShizukuLogStore,
) : ShizukuLogger {
    private val pendingEnvironment = AtomicReference<ShizukuLogEntry?>(null)

    override fun info(category: String, message: String, detail: String?) {
        write(ShizukuLogEntry.LEVEL_INFO, category, message, detail)
    }

    override fun warn(category: String, message: String, detail: String?) {
        write(ShizukuLogEntry.LEVEL_WARN, category, message, detail)
    }

    override fun error(category: String, message: String, throwable: Throwable?) {
        val detail = throwable?.let { "${it.javaClass.name}: ${it.message}\n${android.util.Log.getStackTraceString(it)}" }
        write(ShizukuLogEntry.LEVEL_ERROR, category, message, detail)
    }

    override fun logEnvironment() {
        // Hold the snapshot until a real entry follows, so a lifecycle-only init writes nothing.
        val shizukuVersion = runCatching { Shizuku.getVersion() }.getOrElse { -1 }
        pendingEnvironment.set(
            ShizukuLogEntry(
                time = System.currentTimeMillis(),
                level = ShizukuLogEntry.LEVEL_INFO,
                category = "Lifecycle",
                message = "Shizuku environment snapshot",
                detail = "androidSdk=${Build.VERSION.SDK_INT}, shizukuVersion=$shizukuVersion, device=${Build.MANUFACTURER} ${Build.MODEL}",
            )
        )
    }

    override fun logCommand(args: Array<String>, result: ShizukuCommandResult, elapsedMs: Long, extra: String?) {
        val level = if (result.exitCode == 0) ShizukuLogEntry.LEVEL_INFO else ShizukuLogEntry.LEVEL_ERROR
        val detail = buildString {
            extra?.let { appendLine(it) }
            appendLine("args=${args.contentToString()}")
            appendLine("elapsedMs=$elapsedMs")
            appendLine("exitCode=${result.exitCode}")
            if (result.stdout.isNotBlank()) appendLine("stdout=${result.stdout.trim()}")
            if (result.stderr.isNotBlank()) appendLine("stderr=${result.stderr.trim()}")
        }.trim()
        write(level, "Command", "Command finished: ${args.firstOrNull() ?: "?"}", detail)
    }

    override fun logCommandFailure(args: Array<String>, throwable: Throwable, elapsedMs: Long, extra: String?) {
        val detail = buildString {
            extra?.let { appendLine(it) }
            appendLine("args=${args.contentToString()}")
            appendLine("elapsedMs=$elapsedMs")
            appendLine("${throwable.javaClass.name}: ${throwable.message}")
            append(android.util.Log.getStackTraceString(throwable))
        }.trim()
        write(ShizukuLogEntry.LEVEL_ERROR, "Command", "Command failed: ${args.firstOrNull() ?: "?"}", detail)
    }

    private fun write(level: String, category: String, message: String, detail: String?) {
        pendingEnvironment.getAndSet(null)?.let(store::append)
        store.append(
            ShizukuLogEntry(
                time = System.currentTimeMillis(),
                level = level,
                category = category,
                message = message,
                detail = detail,
            )
        )
    }
}
