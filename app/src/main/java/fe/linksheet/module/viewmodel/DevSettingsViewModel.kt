package fe.linksheet.module.viewmodel


import android.app.Application
import app.linksheet.api.SystemInfoService
import app.linksheet.api.preference.AppPreferenceRepository
import androidx.lifecycle.viewModelScope
import app.linksheet.feature.devicecompat.miui.MiuiAuditor
import app.linksheet.feature.devicecompat.miui.MiuiCompatProvider
import app.linksheet.feature.shizuku.log.ShizukuLogStore
import com.google.gson.Gson
import fe.composekit.preference.asFlow
import fe.linksheet.module.log.file.LogPersistService
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.preference.experiment.ExperimentRepository
import fe.linksheet.module.preference.experiment.Experiments
import fe.linksheet.module.viewmodel.base.BaseViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

class DevSettingsViewModel(
    private val context: Application,
    preferenceRepository: AppPreferenceRepository,
    miuiCompatProvider: MiuiCompatProvider,
    private val gson: Gson,
    systemInfoService: SystemInfoService,
    private val logPersistService: LogPersistService,
    private val shizukuLogStore: ShizukuLogStore,
    experimentRepository: ExperimentRepository,
    private val ioDispatcher: CoroutineDispatcher,
) : BaseViewModel(preferenceRepository) {
    val disableLogging = preferenceRepository.asViewModelState(AppPreferences.privacy.incognito.disableLogsPersistence)
    val shizukuLogsEnabled = combine(
        experimentRepository.asFlow(Experiments.newShizuku),
        experimentRepository.asFlow(Experiments.shizukuLogsScreen)
    ) { newShizuku, logsScreen -> newShizuku && logsScreen }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    private val auditor = MiuiAuditor(systemInfoService)
    val miuiCompatRequired by miuiCompatProvider.isRequired

    fun auditMiuiEnvironment(): String {
        val audit = auditor.audit(context)
        return gson.toJson(audit)
    }

    suspend fun deleteAllLogs() = withContext(ioDispatcher) {
        val regular = logPersistService.getLogSessions().count { logPersistService.delete(it.id) }
        val shizuku = shizukuLogStore.deleteAll()
        regular + shizuku
    }
}
