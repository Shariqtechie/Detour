package app.linksheet.feature.shizuku.log

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File

class FileShizukuLogStore(
    context: Context,
    private val policy: ShizukuLogPolicy,
) : ShizukuLogStore {
    companion object {
        private const val TAG = "ShizukuLogStore"
        private const val LOG_DIR = "shizuku_logs"
        private const val MAX_SESSIONS = 20
        private const val MAX_AGE_MS = 14L * 24L * 60L * 60L * 1000L
        private const val FILE_EXT = "jsonl"
    }

    private val logDir: File = context.getDir(LOG_DIR, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val queue = Channel<ShizukuLogEntry>(Channel.UNLIMITED)

    private val currentEntries = mutableListOf<ShizukuLogEntry>()

    @Volatile
    private var activeSessionId: String? = null

    override val currentSessionStartTime: Long = System.currentTimeMillis()

    init {
        scope.launch {
            pruneOldSessions()
            processQueue()
        }
    }

    private fun pruneOldSessions() {
        runCatching {
            val now = System.currentTimeMillis()
            val files = listSessionFiles()
            files.forEach { file ->
                if (now - file.lastModified() > MAX_AGE_MS) {
                    file.delete()
                }
            }
            val remaining = listSessionFiles()
            if (remaining.size > MAX_SESSIONS) {
                remaining.drop(MAX_SESSIONS).forEach { it.delete() }
            }
        }.onFailure { Log.w(TAG, "Could not prune old sessions", it) }
    }

    private fun listSessionFiles(): List<File> {
        return logDir.listFiles()
            ?.filter { it.isFile && it.extension == FILE_EXT }
            ?.sortedByDescending { it.nameWithoutExtension.toLongOrNull() ?: 0L }
            ?: emptyList()
    }

    private suspend fun processQueue() {
        for (entry in queue) {
            writeEntry(entry)
        }
    }

    private fun writeEntry(entry: ShizukuLogEntry) {
        if (!policy.enabled.value) {
            // Gate is off: stop writing. The old session file stays on disk.
            return
        }

        synchronized(lock) {
            runCatching {
                val sessionId = activeSessionId ?: currentSessionStartTime.toString().also {
                    activeSessionId = it
                }
                val file = File(logDir, "$sessionId.$FILE_EXT")
                file.appendText(entry.toJsonLine() + "\n")
                currentEntries.add(entry)
            }.onFailure {
                Log.w(TAG, "Could not write Shizuku log entry", it)
            }
        }
    }

    override fun readEntries(sessionId: String?): List<ShizukuLogEntry> {
        if (sessionId == null) {
            return synchronized(lock) { currentEntries.toList() }
        }
        return runCatching {
            val file = File(logDir, sessionId)
            if (!file.exists()) return emptyList()
            file.readLines()
                .filter { it.isNotBlank() }
                .mapNotNull { ShizukuLogEntry.fromJsonLine(it) }
        }.getOrElse {
            Log.w(TAG, "Could not read Shizuku log session $sessionId", it)
            emptyList()
        }
    }

    override fun getSessions(): List<ShizukuLogSession> {
        return synchronized(lock) {
            val active = activeSessionId
            listSessionFiles()
                .filter { it.nameWithoutExtension != active }
                .mapNotNull { file ->
                    val startTime = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
                    val count = runCatching {
                        file.useLines { lines -> lines.count { it.isNotBlank() } }
                    }.getOrDefault(0)
                    ShizukuLogSession(
                        id = file.name,
                        startTime = startTime,
                        entryCount = count,
                        info = ShizukuLogEntry.formatTime(startTime),
                    )
                }
        }
    }

    override fun delete(sessionId: String): Boolean {
        return synchronized(lock) {
            val file = File(logDir, sessionId)
            if (activeSessionId == sessionId) {
                activeSessionId = null
                currentEntries.clear()
            }
            if (file.exists()) file.delete() else false
        }
    }

    override fun deleteAll(): Int {
        return synchronized(lock) {
            activeSessionId = null
            currentEntries.clear()
            var count = 0
            listSessionFiles().forEach { file ->
                if (file.delete()) count++
            }
            count
        }
    }

    override fun append(entry: ShizukuLogEntry) {
        if (!policy.enabled.value) return
        if (!queue.trySend(entry).isSuccess) {
            Log.w(TAG, "Shizuku log queue is full")
        }
    }
}
