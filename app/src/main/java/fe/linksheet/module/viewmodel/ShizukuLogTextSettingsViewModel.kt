package fe.linksheet.module.viewmodel

import androidx.lifecycle.ViewModel
import app.linksheet.feature.shizuku.log.ShizukuLogEntry
import app.linksheet.feature.shizuku.log.ShizukuLogStore
import fe.linksheet.util.flowOfLazy
import kotlinx.coroutines.flow.map

class ShizukuLogTextSettingsViewModel(
    private val sessionId: String?,
    private val store: ShizukuLogStore,
) : ViewModel() {

    val logEntries = flowOfLazy { sessionId }.map { store.readEntries(it) }

    fun buildPlainText(entries: List<ShizukuLogEntry>): String {
        return entries.joinToString(separator = "\n\n") { it.toPlainText() }
    }
}
