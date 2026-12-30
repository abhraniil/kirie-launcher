package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ProgressPartsTest {
    @Test
    fun noonIsHalfTheDay() {
        val noon = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val parts = progressSpans(noon).associate { it.label to it.fraction(noon) }
        assertEquals(0.5f, parts.getValue("Day"), 0.01f)
        parts.values.forEach { assertTrue(it in 0f..1f) }
        assertEquals(listOf("Day", "Week", "Month", "Year"), progressSpans(noon).map { it.label })
    }
}

class TimeLeftTest {
    @Test
    fun labels() {
        assertEquals("1m", timeLeftLabel(30_000))
        assertEquals("42m", timeLeftLabel(42 * 60_000L))
        assertEquals("7h", timeLeftLabel(7 * 3_600_000L))
        assertEquals("47h", timeLeftLabel(47 * 3_600_000L))
        assertEquals("12d", timeLeftLabel(12 * 86_400_000L))
        assertEquals("0m", timeLeftLabel(-5))
    }

    @Test
    fun weekStartsOnTheLocaleFirstDay() {
        val sat = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val week = progressSpans(sat.timeInMillis)[1]
        val start = Calendar.getInstance().apply { timeInMillis = week.start }
        assertEquals(sat.firstDayOfWeek, start.get(Calendar.DAY_OF_WEEK))
        assertTrue(week.start <= sat.timeInMillis && sat.timeInMillis < week.end)
    }
}
