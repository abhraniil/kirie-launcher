package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResizeEdgeTest {
    @Test fun anEdgeStaysInItsRange() {
        assertEquals(5f, stretched(1f, 5f, 10f))
        assertEquals(10f, stretched(20f, 5f, 10f))
    }

    /** A widget two cells wide at the right of five columns, on every page width a phone may have. */
    @Test fun aRangeTurnedRoundByRoundingDoesNotThrow() {
        var turned = 0
        for (width in 600..2400) {
            val cell = width / 5f
            val least = 3 * cell + 2 * cell
            val most = 5 * cell
            if (least > most) turned++
            assertEquals(most, stretched(most, least, most))
        }
        assertTrue(turned > 0)
    }
}
