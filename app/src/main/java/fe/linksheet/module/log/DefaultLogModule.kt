package fe.linksheet.module.log

import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.shizuku.log.ShizukuLogPolicy
import fe.android.lifecycle.koin.extension.service
import fe.composekit.mozilla.components.support.base.log.Log
import fe.composekit.mozilla.components.support.base.log.sink.LogSink
import fe.composekit.preference.asFlow
import fe.linksheet.LinkSheetApp
import fe.linksheet.module.log.file.LogFileService
import fe.linksheet.module.log.file.LogPersistService
import fe.linksheet.module.log.file.entry.LogEntry
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.preference.experiment.ExperimentRepository
import fe.linksheet.module.preference.experiment.Experiments
import fe.linksheet.util.privacy.InstagramShareTokenPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.koin.dsl.module

val DefaultLogModule = module {
    single<ShizukuLogPolicy> {
        val preferences = get<AppPreferenceRepository>()
        val experiments = get<ExperimentRepository>()
        val newShizuku = experiments.asFlow(Experiments.newShizuku)
        val shizukuLogsScreen = experiments.asFlow(Experiments.shizukuLogsScreen)
        val incognitoEnabled = preferences.asFlow(AppPreferences.privacy.incognito.enable)
        val incognitoDisableLogs = preferences.asFlow(AppPreferences.privacy.incognito.disableLogs)
        val initial = runCatching {
            experiments.get(Experiments.newShizuku) &&
                experiments.get(Experiments.shizukuLogsScreen) &&
                !(preferences.get(AppPreferences.privacy.incognito.enable) && preferences.get(AppPreferences.privacy.incognito.disableLogs))
        }.getOrDefault(false)
        val enabled = combine(
            newShizuku,
            shizukuLogsScreen,
            incognitoEnabled,
            incognitoDisableLogs
        ) { newShizukuValue, logsScreenValue, incognitoValue, incognitoDisableLogsValue ->
            newShizukuValue && logsScreenValue && !(incognitoValue && incognitoDisableLogsValue)
        }.stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, initial)
        object : ShizukuLogPolicy {
            override val enabled = enabled
        }
    }
    service<LogPersistService, AppPreferenceRepository> { _, appPreferenceRepository ->
        val logDir = LogFileService.getLogDir(applicationContext)
        val incognitoEnabledFlow = appPreferenceRepository.asFlow(AppPreferences.privacy.incognito.enable)
        val disableLogPersistenceFlow = appPreferenceRepository.asFlow(AppPreferences.privacy.disableLogPersistence)
        // Use explicit initial values so the first emission never depends on
        // a collector being started first.
        val initialDisableLogs = runCatching {
            appPreferenceRepository.get(AppPreferences.privacy.incognito.enable) &&
                appPreferenceRepository.get(AppPreferences.privacy.incognito.disableLogs)
        }.getOrDefault(false)
        val initialPersistenceDisabled = runCatching {
            appPreferenceRepository.get(AppPreferences.privacy.disableLogPersistence) ||
                (appPreferenceRepository.get(AppPreferences.privacy.incognito.enable) &&
                    appPreferenceRepository.get(AppPreferences.privacy.incognito.disableLogsPersistence))
        }.getOrDefault(true)
        val flowScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        LogFileService(
            logDir = logDir,
            disableLogs = incognitoEnabledFlow.combine(appPreferenceRepository.asFlow(AppPreferences.privacy.incognito.disableLogs)) { enabled, disableLogs ->
                enabled && disableLogs
            }.stateIn(flowScope, SharingStarted.Eagerly, initialDisableLogs),
            persistenceDisabled = combine(
                disableLogPersistenceFlow,
                incognitoEnabledFlow,
                appPreferenceRepository.asFlow(AppPreferences.privacy.incognito.disableLogsPersistence)
            ) { disableLogPersistence, incognitoEnabled, incognitoDisableLogPersistence ->
                disableLogPersistence || (incognitoEnabled && incognitoDisableLogPersistence)
            }.stateIn(flowScope, SharingStarted.Eagerly, initialPersistenceDisabled),
            startupTime = scope.get<LinkSheetApp>().startupTime
        )
    }
}

class FileLogSink(private val service: LogPersistService) : LogSink {
    override fun log(
        priority: Log.Priority,
        tag: String?,
        throwable: Throwable?,
        message: String
    ) {
        val message = "$message ${android.util.Log.getStackTraceString(throwable)}".trim()
        val entry = LogEntry.DefaultLogEntry(
            priority.name,
            prefix = tag ?: "<none>",
            message = message,
            redactedMessage = InstagramShareTokenPolicy.redactText(message),
        )

        service.write(entry)
    }
}
