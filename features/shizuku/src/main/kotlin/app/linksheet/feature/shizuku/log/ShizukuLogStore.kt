package app.linksheet.feature.shizuku.log

interface ShizukuLogStore {
    val currentSessionStartTime: Long

    /** Reads entries from the current in-memory session when [sessionId] is null, else from that session file. */
    fun readEntries(sessionId: String?): List<ShizukuLogEntry>

    fun getSessions(): List<ShizukuLogSession>

    fun delete(sessionId: String): Boolean

    fun deleteAll(): Int

    fun append(entry: ShizukuLogEntry)
}
