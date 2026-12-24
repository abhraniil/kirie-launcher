package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WorldClockTest {
    private val london = ZoneId.of("Europe/London")
    private val delhi = WorldCity("Delhi", "Asia/Kolkata")
    private val newYork = WorldCity("New York", "America/New_York")

    private fun at(zone: ZoneId, month: Int, hour: Int) = ZonedDateTime.of(2026, month, 15, hour, 30, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun differenceSaysHoursMinutesAndDay() {
        assertEquals("+5h 30m", WorldClock.difference(delhi, at(london, 1, 9), london))
        assertEquals("+5h 30m, tomorrow", WorldClock.difference(delhi, at(london, 1, 20), london))
        assertEquals("−5h, yesterday", WorldClock.difference(newYork, at(london, 1, 3), london))
        assertEquals("Same time", WorldClock.difference(WorldCity("Leeds", "Europe/London"), at(london, 1, 9), london))
    }

    @Test
    fun summerTimeCounts() {
        assertEquals("+4h 30m", WorldClock.difference(delhi, at(london, 7, 9), london))
        assertEquals(14 to 0, WorldClock.timeIn(delhi, at(london, 7, 9)))
    }

    @Test
    fun defaultsLeaveOutHome() {
        assertEquals(listOf("New York", "Tokyo", "Sydney"), WorldClock.defaults(at(london, 1, 9), london).map { it.name })
    }

    @Test
    fun searchPutsNamesThatStartWithItFirst() {
        val all = WorldClock.cities(listOf("America/New_York", "Asia/Tokyo", "Etc/GMT+5", "UTC", "Europe/Rome", "America/Argentina/Buenos_Aires"))
        assertEquals(listOf("New York"), WorldClock.search(all, "york").map { it.name })
        assertEquals("San Diego", WorldClock.search(all, "san").first().name)
        assertEquals("Buenos Aires", WorldClock.search(all, "buenos").single().name)
        assertTrue(all.none { it.name.startsWith("GMT") || it.name == "UTC" })
        assertEquals(all.size, all.map { it.name }.toSet().size)
    }

    @Test
    fun everyExtraCityHasAKnownZone() {
        val known = ZoneId.getAvailableZoneIds()
        assertTrue(WorldClock.cities(emptyList()).all { it.zone in known })
    }

    @Test
    fun savedCitiesRoundTrip() {
        val cities = listOf(delhi, newYork)
        assertEquals(cities, WorldClock.decode(WorldClock.encode(cities)))
        assertEquals(emptyList<WorldCity>(), WorldClock.decode(""))
        assertEquals(listOf(delhi), WorldClock.decode("Delhi|Asia/Kolkata\nbroken\n|x"))
        assertNull(WorldClock.decode(null))
    }
}
