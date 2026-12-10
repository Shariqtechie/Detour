package fe.linksheet.module.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class LastCheckedFormatTest {
    private val zone = ZoneId.of("UTC")

    private fun millis(value: String): Long {
        return LocalDateTime.parse(value).atZone(zone).toInstant().toEpochMilli()
    }

    @Test
    fun `never when zero`() {
        assertEquals(LastChecked.Never, formatLastChecked(millis("2026-01-15T12:00:00"), 0L, zone))
    }

    @Test
    fun `just now under one minute`() {
        assertEquals(
            LastChecked.JustNow,
            formatLastChecked(millis("2026-01-15T12:00:00"), millis("2026-01-15T11:59:30"), zone),
        )
    }

    @Test
    fun `44 minutes ago`() {
        assertEquals(
            LastChecked.MinutesAgo(44),
            formatLastChecked(millis("2026-01-15T12:00:00"), millis("2026-01-15T11:16:00"), zone),
        )
    }

    @Test
    fun `59 minutes is still minutes`() {
        assertEquals(
            LastChecked.MinutesAgo(59),
            formatLastChecked(millis("2026-01-15T12:00:00"), millis("2026-01-15T11:01:00"), zone),
        )
    }

    @Test
    fun `60 minutes becomes today`() {
        assertTrue(
            formatLastChecked(
                millis("2026-01-15T12:00:00"),
                millis("2026-01-15T11:00:00"),
                zone,
            ) is LastChecked.Today,
        )
    }

    @Test
    fun `yesterday across midnight`() {
        val result = formatLastChecked(millis("2026-01-15T10:00:00"), millis("2026-01-14T23:00:00"), zone)
        assertTrue(result is LastChecked.Yesterday)
    }

    @Test
    fun `older than yesterday`() {
        val result = formatLastChecked(millis("2026-01-15T10:00:00"), millis("2026-01-10T23:00:00"), zone)
        assertTrue(result is LastChecked.Older)
    }
}
