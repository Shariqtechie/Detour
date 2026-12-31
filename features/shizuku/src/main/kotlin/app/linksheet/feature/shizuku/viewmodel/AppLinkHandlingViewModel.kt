package app.linksheet.feature.shizuku.viewmodel

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.core.DomainVerificationAppInfo
import app.linksheet.feature.app.core.LinkHandling
import app.linksheet.feature.app.usecase.DomainVerificationUseCase
import app.linksheet.feature.shizuku.R
import app.linksheet.feature.shizuku.core.AppLinkWriteError
import app.linksheet.feature.shizuku.core.ShizukuAppLinkWriter
import app.linksheet.feature.shizuku.log.ShizukuLogger
import app.linksheet.feature.shizuku.preference.ShizukuPreferences
import app.linksheet.feature.shizuku.service.ShizukuManagementService
import app.linksheet.feature.shizuku.service.allOk
import app.linksheet.feature.shizuku.usecase.ShizukuStatusUseCase
import fe.composekit.core.AndroidVersion
import fe.composekit.preference.asFlow
import fe.std.result.isSuccess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppLinkHandlingRow(
    val appInfo: DomainVerificationAppInfo,
    val allowed: Boolean,
    val suspended: Boolean,
)

private data class ToggleRequest(val packageName: String, val allowed: Boolean)

class AppLinkHandlingViewModel(
    private val context: Context,
    preferenceRepository: AppPreferenceRepository,
    private val shizukuPreferences: ShizukuPreferences,
    val statusUseCase: ShizukuStatusUseCase,
    private val managementService: ShizukuManagementService,
    private val domainVerificationUseCase: DomainVerificationUseCase,
    private val writer: ShizukuAppLinkWriter,
    private val logger: ShizukuLogger,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    val autoDisableLinkHandling = preferenceRepository.asViewModelState(shizukuPreferences.autoDisableLinkHandling)
    val enabledFlow = preferenceRepository.asFlow(shizukuPreferences.enable)
    val status = statusUseCase.statusFlow

    private val _rows = MutableStateFlow<List<AppLinkHandlingRow>?>(null)
    val rows = _rows.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed = _loadFailed.asStateFlow()

    private val _pending = MutableStateFlow<Set<String>>(emptySet())
    val pending = _pending.asStateFlow()

    private val _resetRunning = MutableStateFlow(false)
    val resetRunning = _resetRunning.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val writeQueue = Channel<ToggleRequest>(Channel.UNLIMITED)

    init {
        viewModelScope.launch { processWrites() }
        refresh()
    }

    private fun isReadyNow(): Boolean {
        return AndroidVersion.isAtLeastApi31S() &&
            enabledFlow.value &&
            status.value.allOk &&
            writer.isReady()
    }

    fun onResume() {
        managementService.refreshStatus()
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { loadList() }
    }

    suspend fun loadList() {
        withContext(ioDispatcher) {
            runCatching {
                val ownPackage = context.packageName
                domainVerificationUseCase.getDomainVerificationAppInfoList()
                    .filter { info ->
                        info.packageName != ownPackage &&
                            (info.linkHandling == LinkHandling.Allowed || info.linkHandling == LinkHandling.Disallowed)
                    }
                    .map { info -> toRow(info) }
                    .sortedBy { it.appInfo.compareLabel }
            }.onSuccess { list ->
                _rows.value = list
                _loadFailed.value = false
            }.onFailure { throwable ->
                logger.error("AppLinks", "App list read failed", throwable)
                _loadFailed.value = true
            }
        }
    }

    private fun toRow(info: DomainVerificationAppInfo): AppLinkHandlingRow {
        val applicationInfo = runCatching {
            context.packageManager.getApplicationInfo(info.packageName, 0)
        }.getOrNull()
        val flags = applicationInfo?.flags ?: 0
        val suspended = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && (flags and ApplicationInfo.FLAG_SUSPENDED) != 0
        return AppLinkHandlingRow(
            appInfo = info,
            allowed = info.linkHandling == LinkHandling.Allowed,
            suspended = suspended,
        )
    }

    fun toggle(row: AppLinkHandlingRow, allowed: Boolean) {
        val packageName = row.appInfo.packageName
        if (resetRunning.value) return
        if (packageName in _pending.value) return
        if (!isReadyNow()) {
            _messages.tryEmit(context.getString(R.string.settings_shizuku__text_shizuku_not_ready))
            managementService.refreshStatus()
            return
        }
        _pending.update { it + packageName }
        _rows.update { list ->
            list?.map { row ->
                if (row.appInfo.packageName == packageName) row.copy(allowed = allowed) else row
            }
        }
        writeQueue.trySend(ToggleRequest(packageName, allowed))
    }

    private suspend fun processWrites() {
        for (request in writeQueue) {
            val result = withContext(ioDispatcher) {
                runCatching { writer.setAllowed(request.packageName, request.allowed) }
                    .getOrElse { throwable ->
                        logger.error("AppLinks", "Unexpected error while changing link handling", throwable)
                        app.linksheet.feature.shizuku.core.AppLinkWriteResult(
                            success = false,
                            message = context.getString(R.string.settings_shizuku__text_could_not_change_setting),
                            error = AppLinkWriteError.UNEXPECTED,
                        )
                    }
            }

            if (result.success) {
                val actual = result.actualAllowed
                if (actual != null) {
                    _rows.update { list ->
                        list?.map { row ->
                            if (row.appInfo.packageName == request.packageName) row.copy(allowed = actual) else row
                        }
                    }
                } else {
                    refreshRow(request.packageName)
                }
            } else {
                when (result.error) {
                    AppLinkWriteError.NOT_READY -> managementService.refreshStatus()
                    AppLinkWriteError.NOT_FOUND -> {
                        managementService.refreshStatus()
                        refreshRow(request.packageName)
                    }
                    else -> {
                        if (result.actualAllowed != null) {
                            val actual = result.actualAllowed
                            _rows.update { list ->
                                list?.map { row ->
                                    if (row.appInfo.packageName == request.packageName) row.copy(allowed = actual) else row
                                }
                            }
                        } else {
                            refreshRow(request.packageName)
                        }
                    }
                }
                _messages.tryEmit(result.message ?: context.getString(R.string.settings_shizuku__text_could_not_change_setting))
            }
            _pending.update { it - request.packageName }
        }
    }

    private suspend fun refreshRow(packageName: String) {
        withContext(ioDispatcher) {
            runCatching { domainVerificationUseCase.createDomainVerificationAppInfo(packageName) }
                .getOrNull()
                ?.let(::toRow)
                ?.let { updated ->
                    _rows.update { list ->
                        list?.map { row ->
                            if (row.appInfo.packageName == packageName) updated else row
                        }
                    }
                } ?: run {
                    _rows.update { list ->
                        list?.filterNot { it.appInfo.packageName == packageName }
                    }
                }
        }
    }

    fun resetAppLinks() {
        if (_resetRunning.value) return
        if (!isReadyNow()) {
            _messages.tryEmit(context.getString(R.string.settings_shizuku__text_shizuku_not_ready))
            managementService.refreshStatus()
            return
        }
        viewModelScope.launch {
            _resetRunning.value = true
            try {
                val result = withContext(ioDispatcher) {
                    runCatching { managementService.resetAppLinks() }.getOrNull()
                }
                if (result != null && result.isSuccess()) {
                    _messages.tryEmit(context.getString(R.string.settings_shizuku__toast_reset_app_link_verification))
                    loadList()
                } else {
                    managementService.refreshStatus()
                    _messages.tryEmit(context.getString(R.string.settings_shizuku__text_could_not_reset_app_links))
                }
            } finally {
                _resetRunning.value = false
            }
        }
    }
}
