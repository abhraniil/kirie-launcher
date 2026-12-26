package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.ceil

class DotColumnsTest {
    @Test fun dotsAreAsBigAsTheyCanBe() {
        assertEquals(1, dotColumns(365, 0f, 100f))
        assertEquals(10, dotColumns(100, 200f, 200f))
        for ((w, h) in listOf(332f to 160f, 140f to 120f, 332f to 40f)) {
            val columns = dotColumns(365, w, h)
            val cell = minOf(w / columns, h / ceil(365f / columns))
            for (other in 1..365) assert(cell >= minOf(w / other, h / ceil(365f / other)) - 0.001f)
        }
    }
}
