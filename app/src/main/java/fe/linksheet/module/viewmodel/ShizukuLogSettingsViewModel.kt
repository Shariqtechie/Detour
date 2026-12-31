package fe.linksheet.module.viewmodel

import androidx.lifecycle.ViewModel
import app.linksheet.feature.shizuku.log.ShizukuLogEntry
import app.linksheet.feature.shizuku.log.ShizukuLogSession
import app.linksheet.feature.shizuku.log.ShizukuLogStore
import fe.linksheet.extension.android.launchIO
import kotlinx.coroutines.flow.MutableStateFlow

class ShizukuLogSettingsViewModel(
    private val store: ShizukuLogStore,
) : ViewModel() {

    val files = MutableStateFlow(emptyList<ShizukuLogSession>())

    val startupTime: String = ShizukuLogEntry.formatTime(store.currentSessionStartTime)

    init {
        refresh()
    }

    fun refresh() = launchIO {
        files.emit(store.getSessions())
    }

    fun deleteFileAsync(sessionId: String) = launchIO {
        if (store.delete(sessionId)) {
            files.emit(store.getSessions())
        }
    }

    fun deleteAllAsync() = launchIO {
        store.deleteAll()
        files.emit(store.getSessions())
    }
}
