package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MonthShapeTest {
    @Test
    fun theFirstFallsUnderItsWeekday() {
        for (month in 0..11) {
            val day = Calendar.getInstance().apply { set(2026, month, 15, 12, 0, 0) }
            val shape = monthShape(day.timeInMillis)
            val first = (day.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            assertEquals(first.get(Calendar.DAY_OF_WEEK), shape.weekday(shape.lead))
            assertEquals(day.getActualMaximum(Calendar.DAY_OF_MONTH), shape.days)
            assertEquals(15, shape.today)
            assertTrue(shape.weeks * 7 >= shape.lead + shape.days && (shape.weeks - 1) * 7 < shape.lead + shape.days)
        }
    }
}
