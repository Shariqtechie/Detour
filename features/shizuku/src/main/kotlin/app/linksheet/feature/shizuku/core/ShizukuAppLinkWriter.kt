package app.linksheet.feature.shizuku.core

import android.os.Build
import app.linksheet.feature.app.core.domain.DomainVerificationManagerCompat
import app.linksheet.feature.app.core.domain.VerificationState
import app.linksheet.feature.shizuku.IShizukuUserService
import app.linksheet.feature.shizuku.ShizukuCommandResult
import app.linksheet.feature.shizuku.log.ShizukuLogger
import app.linksheet.feature.shizuku.service.ShizukuManagementService
import app.linksheet.feature.shizuku.service.allOk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration.Companion.milliseconds

enum class AppLinkWriteError {
    NOT_READY,
    NOT_FOUND,
    USER_ID_UNAVAILABLE,
    DIRECT_FAILED,
    USER_SERVICE_UNAVAILABLE,
    FALLBACK_FAILED,
    READBACK_MISMATCH,
    UNEXPECTED,
}

data class AppLinkWriteResult(
    val success: Boolean,
    val actualAllowed: Boolean? = null,
    val changed: Boolean = false,
    val message: String? = null,
    val error: AppLinkWriteError? = null,
)

/**
 * One shared writer for Android's per-app "Open supported links" toggle.
 *
 * Order:
 * 1. Direct binder call through Shizuku (primary).
 * 2. Shizuku user service command `cmd package set-app-links-allowed --user cur --package <pkg> true|false` (fallback).
 * 3. Always read back the real Android state before reporting success.
 */
class ShizukuAppLinkWriter(
    private val managementService: ShizukuManagementService,
    private val domainVerificationManager: DomainVerificationManagerCompat,
    private val enabledFlow: StateFlow<Boolean>,
    private val logger: ShizukuLogger,
    private val androidApi: Int = Build.VERSION.SDK_INT,
    private val userIdProvider: () -> Int? = { runCatching { android.os.UserHandleHidden.myUserId() }.getOrNull() },
    private val directWriter: (String, Boolean, Int) -> Unit = { pkg, allowed, userId ->
        ShizukuDomainVerification.setDomainVerificationLinkHandlingAllowed(pkg, allowed, userId)
    },
    private val readState: (String) -> Boolean? = { pkg -> null },
) {
    private val category = "AppLinks"

    private fun currentState(packageName: String): Boolean? {
        return runCatching {
            domainVerificationManager.getDomainVerificationUserState(packageName)
                ?.let { state ->
                    if (state is VerificationState) state.isLinkHandlingAllowed else null
                }
        }.getOrNull()
    }

    fun isReady(): Boolean {
        if (androidApi < Build.VERSION_CODES.S) return false
        if (!enabledFlow.value) return false
        if (!managementService.statusFlow.value.allOk) return false
        val running = runCatching { managementService.isShizukuRunning() }.getOrDefault(false)
        val permission = runCatching { managementService.checkPermission() }.getOrDefault(false)
        return running && permission
    }

    private fun error(error: AppLinkWriteError, message: String, actual: Boolean? = null): AppLinkWriteResult {
        return AppLinkWriteResult(success = false, actualAllowed = actual, message = message, error = error)
    }

    private suspend fun verifyReadBack(packageName: String, allowed: Boolean): Pair<Boolean, Boolean?> {
        var actual: Boolean? = null
        repeat(4) { attempt ->
            actual = currentState(packageName)
            if (actual == allowed) return true to actual
            if (attempt < 3) delay(150.milliseconds)
        }
        return false to actual
    }

    suspend fun setAllowed(packageName: String, allowed: Boolean): AppLinkWriteResult {
        val start = System.currentTimeMillis()
        if (!isReady()) {
            logger.warn(category, "Write skipped: Shizuku is not ready", "package=$packageName, allowed=$allowed")
            return error(AppLinkWriteError.NOT_READY, "Shizuku is not ready")
        }

        val before = currentState(packageName)
        if (before == allowed) {
            logger.info(
                category,
                "No change needed: already ${if (allowed) "allowed" else "disallowed"}",
                "package=$packageName"
            )
            return AppLinkWriteResult(success = true, actualAllowed = before, changed = false)
        }

        logger.info(
            category,
            "App link toggle requested",
            "package=$packageName, requested=$allowed, before=$before, androidApi=$androidApi"
        )

        var directSucceeded = false
        var directFailure: Throwable? = null
        val userId = userIdProvider()
        if (userId == null) {
            logger.warn(category, "Could not resolve current user id; using shell fallback", "package=$packageName")
        } else {
            val directStart = System.currentTimeMillis()
            try {
                directWriter(packageName, allowed, userId)
                directSucceeded = true
                logger.info(
                    category,
                    "Direct binder write returned",
                    "package=$packageName, allowed=$allowed, userId=$userId, elapsedMs=${System.currentTimeMillis() - directStart}"
                )
            } catch (throwable: Throwable) {
                directFailure = throwable
                logger.warn(
                    category,
                    "Direct binder write failed",
                    "package=$packageName, allowed=$allowed, userId=$userId, elapsedMs=${System.currentTimeMillis() - directStart}, ${throwable.javaClass.name}: ${throwable.message}"
                )
            }
        }

        if (directSucceeded) {
            val (matched, actual) = verifyReadBack(packageName, allowed)
            logger.info(
                category,
                "Read-back after direct write",
                "package=$packageName, requested=$allowed, actual=$actual, matched=$matched"
            )
            if (matched) {
                logger.info(
                    category,
                    "Toggle finished",
                    "package=$packageName, final=$actual, changed=${before != actual}, path=direct, elapsedMs=${System.currentTimeMillis() - start}"
                )
                return AppLinkWriteResult(success = true, actualAllowed = actual, changed = before != actual)
            }
            // Direct call returned but state did not change. Try the fallback once, never loop.
        }

        val userService = managementService.awaitUserService()
        if (userService == null) {
            logger.error(category, "Shizuku user service unavailable for fallback", directFailure)
            managementService.refreshStatus()
            return error(AppLinkWriteError.USER_SERVICE_UNAVAILABLE, "Shizuku user service is not connected")
        }

        val args = arrayOf(
            "cmd",
            "package",
            "set-app-links-allowed",
            "--user",
            "cur",
            "--package",
            packageName,
            allowed.toString()
        )
        val fallbackStart = System.currentTimeMillis()
        val commandResult: ShizukuCommandResult? = try {
            userService.runPackageCommand(args)
        } catch (throwable: Throwable) {
            logger.logCommandFailure(args, throwable, System.currentTimeMillis() - fallbackStart, "package=$packageName")
            null
        }

        if (commandResult == null) {
            return error(AppLinkWriteError.FALLBACK_FAILED, "Android rejected the command", before)
        }

        logger.logCommand(args, commandResult, System.currentTimeMillis() - fallbackStart, "package=$packageName")
        if (commandResult.exitCode != 0) {
            return error(AppLinkWriteError.FALLBACK_FAILED, "Android rejected the command", before)
        }

        val (matched, actual) = verifyReadBack(packageName, allowed)
        logger.info(
            category,
            "Read-back after fallback command",
            "package=$packageName, requested=$allowed, actual=$actual, matched=$matched"
        )
        if (!matched) {
            managementService.refreshStatus()
            if (actual == null) {
                return error(AppLinkWriteError.NOT_FOUND, "App was removed", null)
            }
            return error(AppLinkWriteError.READBACK_MISMATCH, "Android did not change this setting", actual)
        }

        logger.info(
            category,
            "Toggle finished",
            "package=$packageName, final=$actual, changed=${before != actual}, path=fallback, elapsedMs=${System.currentTimeMillis() - start}"
        )
        return AppLinkWriteResult(success = true, actualAllowed = actual, changed = before != actual)
    }
}
