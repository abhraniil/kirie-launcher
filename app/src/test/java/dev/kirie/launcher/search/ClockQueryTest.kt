package dev.kirie.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClockQueryTest {
    @Test
    fun timers() {
        assertEquals(300, ClockQuery.timer("timer 5 min")?.seconds)
        assertEquals(600, ClockQuery.timer("10 minute timer")?.seconds)
        assertEquals(90, ClockQuery.timer("Set a timer for 90 seconds")?.seconds)
        assertEquals(7200, ClockQuery.timer("timer 2h")?.seconds)
        assertEquals("Timer for 1 minute", ClockQuery.timer("timer 1 min")?.label)
        assertNull(ClockQuery.timer("timer"))
        assertNull(ClockQuery.timer("timer 0 min"))
        assertNull(ClockQuery.timer("timer 30 hours"))
        assertNull(ClockQuery.timer("timers app"))
    }

    @Test
    fun alarms() {
        assertEquals(ClockQuery.Alarm(7, 30, "Alarm at 7:30"), ClockQuery.alarm("alarm 7:30"))
        assertEquals(18, ClockQuery.alarm("alarm 6 pm")?.hour)
        assertEquals(0, ClockQuery.alarm("alarm 12am")?.hour)
        assertEquals(12, ClockQuery.alarm("alarm 12 pm")?.hour)
        assertEquals(ClockQuery.Alarm(6, 15, "Alarm at 6:15"), ClockQuery.alarm("wake me up at 6:15am"))
        assertEquals(21, ClockQuery.alarm("set an alarm for 21.00")?.hour)
        assertNull(ClockQuery.alarm("alarm 25:00"))
        assertNull(ClockQuery.alarm("alarm 13 pm"))
        assertNull(ClockQuery.alarm("alarm 7:75"))
        assertNull(ClockQuery.alarm("alarmy"))
    }
}
