package fe.linksheet.module.update

import java.time.Instant
import java.time.ZoneId

sealed interface LastChecked {
    data object Never : LastChecked
    data object JustNow : LastChecked
    data class MinutesAgo(val minutes: Int) : LastChecked
    data class Today(val millis: Long) : LastChecked
    data class Yesterday(val millis: Long) : LastChecked
    data class Older(val millis: Long) : LastChecked
}

private const val MINUTE_MILLIS = 60_000L

fun formatLastChecked(
    nowMillis: Long,
    lastMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): LastChecked {
    if (lastMillis <= 0L) return LastChecked.Never

    val diff = nowMillis - lastMillis
    if (diff < MINUTE_MILLIS) return LastChecked.JustNow
    if (diff < 60 * MINUTE_MILLIS) {
        return LastChecked.MinutesAgo((diff / MINUTE_MILLIS).toInt().coerceAtLeast(1))
    }

    val lastDate = Instant.ofEpochMilli(lastMillis).atZone(zoneId).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    return when (lastDate) {
        today -> LastChecked.Today(lastMillis)
        today.minusDays(1) -> LastChecked.Yesterday(lastMillis)
        else -> LastChecked.Older(lastMillis)
    }
}
