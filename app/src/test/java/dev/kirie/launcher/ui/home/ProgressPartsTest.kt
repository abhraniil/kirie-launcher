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
        val parts = progressParts(noon).toMap()
        assertEquals(0.5f, parts.getValue("Day"), 0.01f)
        parts.values.forEach { assertTrue(it in 0f..1f) }
        assertEquals(listOf("Day", "Week", "Month", "Year"), progressParts(noon).map { it.first })
    }
}
