package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AgendaTest {
    private val hour = 3_600_000L
    private val losAngeles = ZoneId.of("America/Los_Angeles")
    private val now = ZonedDateTime.of(2026, 6, 15, 18, 0, 0, 0, losAngeles).toInstant().toEpochMilli()

    private fun timed(id: Long, from: Long, to: Long) = AgendaEvent(id, "e$id", now + from * hour, now + to * hour, false)
    private fun allDay(id: Long, from: String, to: String) =
        AgendaEvent(id, "e$id", LocalDate.parse(from).toEpochDay() * 24 * hour, LocalDate.parse(to).toEpochDay() * 24 * hour, true)

    private fun ids(vararg events: AgendaEvent) = agenda(events.toList(), now, now + 12 * hour, losAngeles).map { it.id }

    @Test
    fun keepsWhatIsOnOrStillToCome() {
        assertEquals(listOf(2L, 3L), ids(timed(1, -3, -1), timed(3, 2, 3), timed(2, -1, 1), timed(4, 13, 14)))
    }

    @Test
    fun allDayEventsFollowTheDateHere() {
        // At six in the evening in Los Angeles it is already tomorrow in UTC, but today's event is still on.
        assertEquals(listOf(1L, 2L, 3L), ids(allDay(3, "2026-06-16", "2026-06-17"), allDay(1, "2026-06-15", "2026-06-16"), timed(2, 1, 2)))
        assertEquals(emptyList<Long>(), ids(allDay(4, "2026-06-14", "2026-06-15"), allDay(5, "2026-06-17", "2026-06-18")))
        // The middle of a trip.
        assertEquals(listOf(6L), ids(allDay(6, "2026-06-10", "2026-06-20")))
    }
}
