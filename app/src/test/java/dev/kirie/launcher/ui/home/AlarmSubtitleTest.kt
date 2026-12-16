package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class AlarmSubtitleTest {
    @Test
    fun subtitles() {
        assertEquals("Today · in 20m", alarmSubtitle("Today", 20 * 60_000L))
        assertEquals("Tomorrow · in 7h 20m", alarmSubtitle("Tomorrow", (7 * 60 + 20) * 60_000L))
        assertEquals("Tomorrow · in 8h", alarmSubtitle("Tomorrow", 8 * 3_600_000L))
        assertEquals("Fri", alarmSubtitle("Fri", 3 * 86_400_000L))
        assertEquals("in 13h 36m", alarmSubtitle("Tomorrow", (13 * 60 + 36) * 60_000L, compact = true))
        assertEquals("Fri", alarmSubtitle("Fri", 3 * 86_400_000L, compact = true))
    }

    @Test
    fun calendarDays() {
        fun at(day: Int, hour: Int) = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, 0, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(0, daysBetween(at(15, 8), at(15, 23)))
        assertEquals(1, daysBetween(at(15, 23), at(16, 6)))
        assertEquals(3, daysBetween(at(15, 9), at(18, 7)))
    }
}
