package app.linksheet.feature.shizuku.log

import androidx.annotation.Keep
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Keep
data class ShizukuLogEntry(
    val time: Long,
    val level: String,
    val category: String,
    val message: String,
    val detail: String? = null,
) {
    companion object {
        const val LEVEL_INFO = "INFO"
        const val LEVEL_WARN = "WARN"
        const val LEVEL_ERROR = "ERROR"

        private const val MAX_FIELD_CHARS = 4096

        private val timeFormatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneId.systemDefault())

        fun formatTime(millis: Long): String = timeFormatter.format(Instant.ofEpochMilli(millis))

        fun truncate(value: String?): String? {
            if (value == null) return null
            return if (value.length <= MAX_FIELD_CHARS) value else value.substring(0, MAX_FIELD_CHARS) + "\n...[truncated]"
        }

        fun fromJsonLine(line: String): ShizukuLogEntry? {
            return try {
                val json = JSONObject(line)
                ShizukuLogEntry(
                    time = json.optLong("time", 0L),
                    level = json.optString("level", LEVEL_INFO),
                    category = json.optString("category", "General"),
                    message = json.optString("message", ""),
                    detail = json.optString("detail", "").ifEmpty { null },
                )
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun toJsonLine(): String {
        val json = JSONObject()
        json.put("time", time)
        json.put("level", level)
        json.put("category", category)
        json.put("message", truncate(message))
        detail?.let { json.put("detail", truncate(it)) }
        return json.toString()
    }

    fun toPlainText(): String {
        val header = "${formatTime(time)} $level $category: $message"
        return if (detail.isNullOrBlank()) header else "$header\n$detail"
    }
}

data class ShizukuLogSession(
    val id: String,
    val startTime: Long,
    val entryCount: Int,
    val info: String,
)
