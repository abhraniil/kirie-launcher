package dev.kirie.launcher.ui.common

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthGridTest {
    @Test fun `weeks start on the chosen day`() {
        // 1 January 2027 is a Friday.
        val monday = weeksOf(YearMonth.of(2027, 1), 1)
        assertEquals(LocalDate.of(2027, 1, 1), monday[0][4])
        assertEquals(LocalDate.of(2027, 1, 1), weeksOf(YearMonth.of(2027, 1), 7)[0][5])
    }

    @Test fun `every day is there once and no month needs more than six weeks`() {
        for (year in 2024..2028) for (month in 1..12) for (first in 1..7) {
            val m = YearMonth.of(year, month)
            val weeks = weeksOf(m, first)
            assertTrue(weeks.size <= 6 && weeks.all { it.size == 7 })
            assertEquals((1..m.lengthOfMonth()).map(m::atDay), weeks.flatten().filterNotNull())
        }
    }
}
