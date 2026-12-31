package app.linksheet.feature.shizuku.service

import android.content.Context
import android.os.UserHandle
import android.util.Log
import androidx.annotation.Keep
import app.linksheet.feature.shizuku.IShizukuUserService
import app.linksheet.feature.shizuku.ShizukuCommandResult
import fe.std.process.android.AndroidStartConfig
import fe.std.process.launchProcess
import kotlin.concurrent.thread
import kotlin.system.exitProcess

class ShizukuUserService : IShizukuUserService.Stub {
    @Keep
    constructor() : super()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun verify(packageName: String?): Int {
        val args = buildList {
            add("cmd")
            add("package")
            add("verify-app-links")
            add("--re-verify")
            packageName?.let(::add)
        }
        Log.d("ShizukuUserService", "verify: args=$args")
        val code = launchProcess(
            args = args.toTypedArray(),
            config = AndroidStartConfig
        ) { line ->
            Log.d("ShizukuUserService", "verify: output=$line")
        }
        Log.d("ShizukuUserService", "verify: code=$code")
        return code
    }

    override fun reset(packageName: String?): Int {
        val code = launchProcess(
            "cmd",
            "package",
            "reset-app-links",
            "--user",
            "cur",
            packageName ?: "all",
            config = AndroidStartConfig
        ) { line ->
            Log.d("ShizukuUserService", "reset: output=$line")
        }
        Log.d("ShizukuUserService", "reset: code=$code")
        return code
    }

    override fun runPackageCommand(args: Array<String>): ShizukuCommandResult {
        val start = System.currentTimeMillis()
        return try {
            val process = ProcessBuilder(*args).start()
            var stdout = ""
            var stderr = ""
            val stdoutThread = thread(name = "shizuku-stdout") {
                stdout = runCatching { process.inputStream.bufferedReader().use { it.readText() } }.getOrDefault("")
            }
            val stderrThread = thread(name = "shizuku-stderr") {
                stderr = runCatching { process.errorStream.bufferedReader().use { it.readText() } }.getOrDefault("")
            }
            val exitCode = process.waitFor()
            stdoutThread.join(5000)
            stderrThread.join(5000)
            Log.d(
                "ShizukuUserService",
                "runPackageCommand: args=${args.contentToString()}, exit=$exitCode, elapsedMs=${System.currentTimeMillis() - start}"
            )
            ShizukuCommandResult(
                exitCode = exitCode,
                stdout = stdout.take(4096),
                stderr = stderr.take(4096),
            )
        } catch (throwable: Throwable) {
            Log.e("ShizukuUserService", "runPackageCommand failed: ${args.contentToString()}", throwable)
            ShizukuCommandResult(
                exitCode = -1,
                stdout = "",
                stderr = "${throwable.javaClass.name}: ${throwable.message}",
            )
        }
    }

    private fun getUserId(): String {
        return UserHandle::class.java.getMethod("myUserId").invoke(null)!!.toString()
    }

    override fun destroy() {
        exitProcess(0)
    }
}
