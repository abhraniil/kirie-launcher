package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

class SunTimesTest {
    private fun check(date: LocalDate, lat: Double, lon: Double, zone: String, rise: String, set: String) {
        val sun = SunTimes.on(date, lat, lon)
        for ((expected, at) in listOf(rise to sun.rise!!, set to sun.set!!)) {
            val local = Instant.ofEpochMilli(at).atZone(ZoneId.of(zone))
            assertEquals(date, local.toLocalDate())
            val off = abs(LocalTime.parse(expected).toSecondOfDay() - local.toLocalTime().toSecondOfDay())
            assertTrue("$zone: expected $expected, got ${local.toLocalTime()}", off <= 180)
        }
    }

    @Test fun matchesTheAlmanac() {
        check(LocalDate.of(2026, 6, 21), 51.5074, -0.1278, "Europe/London", "04:43", "21:21")
        check(LocalDate.of(2026, 12, 21), 51.5074, -0.1278, "Europe/London", "08:04", "15:53")
        check(LocalDate.of(2026, 3, 20), 40.7128, -74.0060, "America/New_York", "07:00", "19:08")
    }

    @Test fun theDateIsRightOnTheFarSideOfTheWorld() {
        for ((lon, zone) in listOf(174.76 to "Pacific/Auckland", -157.86 to "Pacific/Honolulu", 139.69 to "Asia/Tokyo")) {
            val date = LocalDate.of(2026, 9, 1)
            val sun = SunTimes.on(date, 0.0, lon)
            assertEquals(date, Instant.ofEpochMilli(sun.rise!!).atZone(ZoneId.of(zone)).toLocalDate())
            assertEquals(date, Instant.ofEpochMilli(sun.set!!).atZone(ZoneId.of(zone)).toLocalDate())
        }
    }

    @Test fun nearThePolesTheSunCanStayUpOrDown() {
        val summer = SunTimes.on(LocalDate.of(2026, 6, 21), 69.65, 18.96)
        assertNull(summer.rise)
        assertTrue(summer.alwaysUp)
        assertEquals(SunDay(null, null), SunTimes.on(LocalDate.of(2026, 12, 21), 69.65, 18.96))
    }

    @Test fun progressRunsFromRiseToSet() {
        val day = SunDay(100, 300)
        assertEquals(0.5f, day.progress(200)!!, 0.001f)
        assertNull(day.progress(301))
    }
}
