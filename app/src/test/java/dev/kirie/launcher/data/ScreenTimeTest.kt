package dev.kirie.launcher.data

import dev.kirie.launcher.data.UseEvent.Kind.FRONT
import dev.kirie.launcher.data.UseEvent.Kind.LEFT
import dev.kirie.launcher.data.UseEvent.Kind.SCREEN_OFF
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeTest {
    @Test fun addsUpAppsInTurn() {
        val events = listOf(UseEvent(10, FRONT, "a"), UseEvent(40, LEFT, "a"), UseEvent(41, FRONT, "b"), UseEvent(61, LEFT, "b"), UseEvent(70, FRONT, "a"))
        // "a" is still open at the end.
        assertEquals(mapOf("a" to 60L, "b" to 20L), ScreenTime.add(events, 0, 100))
    }

    @Test fun movingWithinAnAppDoesNotCountTwice() {
        // The next screen resumes before the old one is reported as left on some phones.
        val events = listOf(UseEvent(0, FRONT, "a"), UseEvent(20, FRONT, "a"), UseEvent(50, LEFT, "a"))
        assertEquals(mapOf("a" to 50L), ScreenTime.add(events, 0, 100))
    }

    @Test fun screenOffStopsTheClock() {
        val events = listOf(UseEvent(10, FRONT, "a"), UseEvent(30, SCREEN_OFF), UseEvent(500, FRONT, "b"), UseEvent(510, LEFT, "b"))
        assertEquals(mapOf("a" to 20L, "b" to 10L), ScreenTime.add(events, 0, 600))
    }

    @Test fun appOpenAtMidnightCountsFromMidnight() {
        assertEquals(mapOf("a" to 30L), ScreenTime.add(listOf(UseEvent(130, LEFT, "a")), 100, 200))
    }

    @Test fun labels() {
        assertEquals("<1m", ScreenTime.label(59_000))
        assertEquals("48m", ScreenTime.label(48 * 60_000L))
        assertEquals("2h", ScreenTime.label(120 * 60_000L))
        assertEquals("2h 5m", ScreenTime.label(125 * 60_000L))
    }
}
