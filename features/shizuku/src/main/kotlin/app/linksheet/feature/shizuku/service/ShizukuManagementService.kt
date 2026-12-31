package app.linksheet.feature.shizuku.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.MainThread
import androidx.annotation.RequiresApi
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.linksheet.api.eventbus.BroadcastEventBus
import app.linksheet.api.eventbus.IntentEventHandler
import app.linksheet.feature.shizuku.IShizukuUserService
import app.linksheet.feature.shizuku.ShizukuCommandResult
import app.linksheet.feature.shizuku.core.AutoDisableHandler
import app.linksheet.feature.shizuku.core.CommandProcessor
import app.linksheet.feature.shizuku.core.ShizukuAppLinkWriter
import app.linksheet.feature.shizuku.core.ShizukuShellCommandException
import app.linksheet.feature.shizuku.log.NoOpShizukuLogger
import app.linksheet.feature.shizuku.log.ShizukuLogger
import app.linksheet.feature.shizuku.preference.ShizukuManager
import app.linksheet.feature.shizuku.usecase.ShizukuManagerIdentity
import app.linksheet.feature.shizuku.usecase.ShizukuManagerIdentityUseCase
import app.linksheet.feature.shizuku.usecase.ShizukuManagerWithIdentity
import app.linksheet.feature.shizuku.usecase.isUsable
import fe.android.lifecycle.LifecycleAwareService
import fe.composekit.core.AndroidVersion
import fe.composekit.flag.ComponentEnabledFlags
import fe.composekit.flag.ComponentEnabledStateFlags
import fe.composekit.intent.buildIntent
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.linksheet.util.IntentFilters
import fe.std.coroutines.RefreshableStateFlow
import fe.std.coroutines.asStateFlow
import fe.std.result.StdResult
import fe.std.result.getOrNull
import fe.std.result.isFailure
import fe.std.result.success
import fe.std.result.tryCatch
import fe.std.result.unaryPlus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@MainThread
class ShizukuManagementService(
    private val enabledFlow: StateFlow<Boolean>,
    private val config: UserServiceConfig,
    private val wrappedShizuku: WrappedShizuku,
    private val managerFlow: Flow<ShizukuManager>,
    private val identityUseCase: ShizukuManagerIdentityUseCase,
    private val eventBus: BroadcastEventBus,
    private val autoDisableLinkHandlers: StateFlow<Boolean>,
    private val getLaunchIntent: (String) -> Intent?,
    private val setComponentEnabledSetting: (ComponentName, ComponentEnabledStateFlags, ComponentEnabledFlags) -> Unit,
    private val shizukuLogger: ShizukuLogger = NoOpShizukuLogger,
    private val appLinkWriterProvider: () -> ShizukuAppLinkWriter? = { null },
) : LifecycleAwareService, IntentEventHandler {
    companion object {
        private const val MANAGER_ACTIVITY_CLASS = "moe.shizuku.manager.MainActivity"
    }

    private val shizukuProviderComponent = ComponentName(config.packageName, "rikka.shizuku.ShizukuProvider")
    private val logger = Logger("ShizukuManagementService")
    private var clientFlow = MutableStateFlow<ShizukuClient?>(null)
    private val statusRefreshRequests = MutableSharedFlow<Unit>(replay = 1)
    private var commandProcessor: CommandProcessor? = null

    private val managerState = MutableStateFlow<ShizukuManagerWithIdentity?>(null)

    private val managerIdentity: ShizukuManagerIdentity?
        get() = managerState.value?.identity

    private val _userServiceFlow = MutableStateFlow<IShizukuUserService?>(null)
    val userServiceFlow = _userServiceFlow.asStateFlow()

    private val _statusFlow = RefreshableStateFlow(ShizukuStatus.Unknown) {
        computeShizukuStatus()
    }
    val statusFlow = _statusFlow.asStateFlow()

    override val filter = IntentFilters.packageState

    override suspend fun onAppInitialized(owner: LifecycleOwner) {
        eventBus.register(this)
        identityUseCase.observeManagersWithIdentity(managerFlow)
            .onEach { managerState.value = it }
            .launchIn(owner.lifecycleScope)

        val allowedFlow = enabledFlow.combine(managerState.filterNotNull()) { enabled, manager ->
            enabled && manager.identity.isUsable
        }

        owner.lifecycleScope.launch {
            try {
                allowedFlow
                    .collect { allowed ->
                        clientFlow.value = handleFeatureEnabled(clientFlow.value, allowed)
                        statusRefreshRequests.emit(Unit)
                    }
            } finally {
                clientFlow.value?.let(::closeClient)
                clientFlow.value = null
            }
        }
        owner.lifecycleScope.launch {
            statusRefreshRequests.collect { _statusFlow.refresh() }
        }

        shizukuLogger.logEnvironment()

        if (AndroidVersion.isAtLeastApi31S()) {
            AutoDisableHandler(
                eventBus,
                allowedFlow,
                autoDisableLinkHandlers,
                owner.lifecycleScope,
                ::isBindingAllowed,
                ownPackageName = config.packageName,
                setLinkHandlingAllowed = { packageName, allowed ->
                    appLinkWriterProvider()?.setAllowed(packageName, allowed)
                    Unit
                }
            ).init()
            commandProcessor = CommandProcessor(allowedFlow, userServiceFlow, owner.lifecycleScope)
            commandProcessor?.init()
        }
    }

    fun refreshStatus() {
        statusRefreshRequests.tryEmit(Unit)
    }

    suspend fun awaitUserService(timeoutMs: Long = 10_000L): IShizukuUserService? {
        return userServiceFlow.value ?: withTimeoutOrNull(timeoutMs) {
            userServiceFlow.filterNotNull().first()
        }
    }

    private suspend fun runUserServiceCommand(
        userService: IShizukuUserService,
        args: Array<String>,
        legacy: (IShizukuUserService) -> Int,
    ): StdResult<Int> {
        val start = System.currentTimeMillis()
        val structured = try {
            userService.runPackageCommand(args)
        } catch (throwable: Throwable) {
            shizukuLogger.logCommandFailure(
                args,
                throwable,
                System.currentTimeMillis() - start,
                "runPackageCommand threw; trying legacy user service method"
            )
            null
        }

        if (structured != null) {
            shizukuLogger.logCommand(args, structured, System.currentTimeMillis() - start)
            return if (structured.exitCode == 0) {
                structured.exitCode.success
            } else {
                +ShizukuShellCommandException.CommandFailed(args.contentToString(), structured.exitCode)
            }
        }

        val legacyStart = System.currentTimeMillis()
        val legacyResult = tryCatch { legacy(userService) }
        val elapsed = System.currentTimeMillis() - legacyStart
        if (legacyResult.isFailure()) {
            val exception = legacyResult.exception
            shizukuLogger.logCommandFailure(args, exception, elapsed, "legacy user service method")
            return +ShizukuShellCommandException.Execution(args.contentToString(), exception)
        }
        val code = legacyResult.getOrNull() ?: -1
        shizukuLogger.logCommand(
            args,
            ShizukuCommandResult(code, "", ""),
            elapsed,
            "legacy user service method"
        )
        return if (code == 0) code.success else +ShizukuShellCommandException.CommandFailed(args.contentToString(), code)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    suspend fun reset(resultHandler: (StdResult<Int>) -> Unit) {
        resultHandler(resetAppLinks())
    }

    @RequiresApi(Build.VERSION_CODES.S)
    suspend fun resetAppLinks(): StdResult<Int> {
        val totalStart = System.currentTimeMillis()
        val running = isShizukuRunning()
        val permission = checkPermission()
        logger.info("Reset app links requested: running=$running, permission=$permission")
        shizukuLogger.info("Reset", "Reset app links requested", "running=$running, permission=$permission")
        if (!running || !permission) {
            logger.error("Cannot reset app links: running=$running, permission=$permission")
            shizukuLogger.warn("Reset", "Reset skipped: Shizuku is not running or permission is missing")
            return +ShizukuShellCommandException.NotRunning()
        }

        val userService = awaitUserService()
        if (userService == null) {
            logger.error("Cannot reset app links: Shizuku user service is not connected")
            shizukuLogger.error("Reset", "Shizuku user service is not connected")
            return +ShizukuShellCommandException.UserServiceUnavailable()
        }

        val domainArgs = arrayOf("cmd", "package", "reset-app-links", "all")
        val domainResult = runUserServiceCommand(userService, domainArgs) { it.reset("all") }
        if (domainResult.isFailure()) {
            val exception = domainResult.exception
            logger.error("Failed to reset domain verification state: $exception", exception)
            shizukuLogger.error("Reset", "Reset domain verification state failed", exception)
            return domainResult
        }
        logger.info("Reset domain verification state succeeded: code=${domainResult.getOrNull()}")
        shizukuLogger.info(
            "Reset",
            "Reset domain verification state succeeded",
            "exitCode=${domainResult.getOrNull()}"
        )

        val userArgs = arrayOf("cmd", "package", "reset-app-links", "--user", "cur", "all")
        val userResult = runUserServiceCommand(userService, userArgs) { it.reset("all") }
        if (userResult.isFailure()) {
            val exception = userResult.exception
            logger.error("Failed to reset user link-handling state: $exception", exception)
            shizukuLogger.error("Reset", "Reset user link-handling state failed", exception)
            return userResult
        }
        logger.info("Reset user link-handling state succeeded: code=${userResult.getOrNull()}")
        shizukuLogger.info(
            "Reset",
            "Reset user link-handling state succeeded",
            "exitCode=${userResult.getOrNull()}"
        )

        delay(5000.milliseconds)

        val verifyArgs = arrayOf("cmd", "package", "verify-app-links", "--re-verify")
        val verifyResult = runUserServiceCommand(userService, verifyArgs) { it.verify(null) }
        if (verifyResult.isFailure()) {
            val exception = verifyResult.exception
            logger.error("Failed to verify app links: $exception", exception)
            shizukuLogger.error("Reset", "Verify app links failed", exception)
        } else {
            logger.info("Verify app links command succeeded: code=${verifyResult.getOrNull()}")
        }

        shizukuLogger.info(
            "Reset",
            "Reset app links finished",
            "verifyOk=${verifyResult.isFailure().not()}, elapsedMs=${System.currentTimeMillis() - totalStart}"
        )
        return userResult
    }

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.data?.schemeSpecificPart ?: return

        managerState.update { current ->
            if (current == null) return@update null
            if (current.manager.packageName != packageName) return@update current

            current.copy(
                identity = identityUseCase.checkManager(current.manager)
            )
        }
    }

    fun buildManagerIntent(): Intent? {
        val managerIdentity = managerIdentity
        if (managerIdentity !is ShizukuManagerIdentity.Verified) return null

        val launchIntent = getLaunchIntent(managerIdentity.packageName)
        if (launchIntent != null) return launchIntent

        return buildIntent(
            action = Intent.ACTION_VIEW,
            componentName = ComponentName(managerIdentity.packageName, MANAGER_ACTIVITY_CLASS)
        )
    }

    private fun computeShizukuStatus(): ShizukuStatus {
        val managerIdentity = managerIdentity ?: return ShizukuStatus.Unknown
        if (managerIdentity is ShizukuManagerIdentity.NotSelected) {
            return ShizukuStatus.NoManagerSelected
        }
        if (managerIdentity is ShizukuManagerIdentity.NotInstalled) {
            return ShizukuStatus.SelectedManagerNotInstalled
        }
        if (managerIdentity is ShizukuManagerIdentity.CertMismatch) {
            return ShizukuStatus.SelectedHasIncorrectSignature
        }

        val running = isShizukuRunning()
        if(!running) {
            return ShizukuStatus.RuntimeStatus(running = false, permission = null)
        }
        return ShizukuStatus.RuntimeStatus(running = true, permission = checkPermission())
    }

    fun requestPermission() {
        clientFlow.value?.requestPermission()
    }

    fun isShizukuRunning(): Boolean {
        return clientFlow.value?.isShizukuRunning() == true
    }

    fun checkPermission(): Boolean {
        return clientFlow.value?.checkPermission() == true
    }

    private fun handleFeatureEnabled(client: ShizukuClient?, enable: Boolean): ShizukuClient? {
        if (!enable) {
            client?.let(::closeClient)
            _userServiceFlow.tryEmit(null)
            return null
        }

        // Keep the provider enabled. Shizuku sends its binder to this provider when the app process
        // starts and again when Shizuku starts. If the provider is disabled at that moment, the
        // binder is lost until the app process starts again or Shizuku restarts.
        logger.debug { "Enabling $shizukuProviderComponent" }
        setComponentEnabledSetting(
            shizukuProviderComponent,
            ComponentEnabledStateFlags.COMPONENT_ENABLED_STATE_ENABLED,
            ComponentEnabledFlags.DONT_KILL_APP
        )
        if (client != null) return client

        val client = ShizukuClient(
            config,
            wrappedShizuku,
            _userServiceFlow,
            requestStatusRefresh = { statusRefreshRequests.tryEmit(Unit) },
            isBindingAllowed = ::isBindingAllowed
        )
        Shizuku.addBinderReceivedListenerSticky(client)
        Shizuku.addBinderDeadListener(client)
        Shizuku.addRequestPermissionResultListener(client)
        return client
    }

    private fun closeClient(client: ShizukuClient) {
        client.close()
        Shizuku.removeBinderReceivedListener(client)
        Shizuku.removeBinderDeadListener(client)
        Shizuku.removeRequestPermissionResultListener(client)
    }

    private fun isBindingAllowed(): Boolean {
        return enabledFlow.value && managerIdentity?.isUsable == true
    }
}
