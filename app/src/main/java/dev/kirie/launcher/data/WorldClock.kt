package dev.kirie.launcher.data

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.TimeZone

/** A city on the World clock widget: the name shown, and the time zone it keeps. */
data class WorldCity(val name: String, val zone: String)

/** Cities and time differences for the World clock widget. All of it works offline, from Android's own time zones. */
object WorldClock {
    /** More than this doesn't fit a widget. */
    const val MAX = 4

    private val Regions = setOf("Africa", "America", "Antarctica", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific")

    /** Big cities that share another city's time zone, and new names for old ones. */
    private val Extra = mapOf(
        "Abu Dhabi" to "Asia/Dubai", "Austin" to "America/Chicago", "Barcelona" to "Europe/Madrid", "Beijing" to "Asia/Shanghai",
        "Bengaluru" to "Asia/Kolkata", "Boston" to "America/New_York", "Cape Town" to "Africa/Johannesburg", "Chennai" to "Asia/Kolkata",
        "Dallas" to "America/Chicago", "Delhi" to "Asia/Kolkata", "Doha" to "Asia/Qatar", "Edinburgh" to "Europe/London",
        "Frankfurt" to "Europe/Berlin", "Geneva" to "Europe/Zurich", "Hamburg" to "Europe/Berlin", "Hanoi" to "Asia/Ho_Chi_Minh",
        "Honolulu" to "Pacific/Honolulu", "Houston" to "America/Chicago", "Islamabad" to "Asia/Karachi", "Kyiv" to "Europe/Kiev",
        "Kyoto" to "Asia/Tokyo", "Las Vegas" to "America/Los_Angeles", "Lahore" to "Asia/Karachi", "Miami" to "America/New_York",
        "Milan" to "Europe/Rome", "Montreal" to "America/Toronto", "Mumbai" to "Asia/Kolkata", "Munich" to "Europe/Berlin",
        "Osaka" to "Asia/Tokyo", "Philadelphia" to "America/New_York", "Rio de Janeiro" to "America/Sao_Paulo",
        "San Diego" to "America/Los_Angeles", "San Francisco" to "America/Los_Angeles", "Seattle" to "America/Los_Angeles",
        "Tel Aviv" to "Asia/Jerusalem", "Washington" to "America/New_York",
    )

    /** Every city that can be picked, by name. */
    fun cities(ids: Collection<String> = TimeZone.getAvailableIDs().asList()): List<WorldCity> {
        val zones = ids.filter { '/' in it && it.substringBefore('/') in Regions }
            .map { WorldCity(it.substringAfterLast('/').replace('_', ' '), it) }
        return (zones + Extra.map { (name, zone) -> WorldCity(name, zone) })
            // A name can come up twice (America/Louisville, America/Kentucky/Louisville): keep one.
            .distinctBy { it.name.lowercase() }
            .sortedBy { it.name.lowercase() }
    }

    /** Cities whose name starts with [query], then those with a later word that does. */
    fun search(all: List<WorldCity>, query: String, count: Int = 30): List<WorldCity> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val (first, rest) = all.partition { it.name.startsWith(q, ignoreCase = true) }
        return (first + rest.filter { it.name.contains(" $q", ignoreCase = true) }).take(count)
    }

    /** Three well-known cities for a new widget, leaving out any that keep the phone's own time. */
    fun defaults(now: Long, home: ZoneId = ZoneId.systemDefault()): List<WorldCity> =
        listOf("New York" to "America/New_York", "London" to "Europe/London", "Tokyo" to "Asia/Tokyo", "Sydney" to "Australia/Sydney")
            .map { (name, zone) -> WorldCity(name, zone) }
            .filter { minutesAhead(it, now, home) != 0 }
            .take(3)

    /** Minutes the city's clocks are ahead of [home]'s at this moment (negative: behind). */
    fun minutesAhead(city: WorldCity, now: Long, home: ZoneId = ZoneId.systemDefault()): Int {
        val at = Instant.ofEpochMilli(now)
        return (zoneOf(city).rules.getOffset(at).totalSeconds - home.rules.getOffset(at).totalSeconds) / 60
    }

    /** "+5h", "−3h 30m", "Same time", with the day when it isn't today there. */
    fun difference(city: WorldCity, now: Long, home: ZoneId = ZoneId.systemDefault()): String {
        val ahead = minutesAhead(city, now, home)
        val span = kotlin.math.abs(ahead)
        val hours = if (span >= 60) "${span / 60}h" else ""
        val minutes = if (span % 60 != 0) "${span % 60}m" else ""
        val gap = if (ahead == 0) "Same time" else (if (ahead > 0) "+" else "−") + listOf(hours, minutes).filter { it.isNotEmpty() }.joinToString(" ")
        val at = Instant.ofEpochMilli(now)
        val days = ChronoUnit.DAYS.between(at.atZone(home).toLocalDate(), at.atZone(zoneOf(city)).toLocalDate())
        return when {
            days > 0 -> "$gap, tomorrow"
            days < 0 -> "$gap, yesterday"
            else -> gap
        }
    }

    /** The hour and minute there. */
    fun timeIn(city: WorldCity, now: Long): Pair<Int, Int> = Instant.ofEpochMilli(now).atZone(zoneOf(city)).let { it.hour to it.minute }

    /** Falls back to UTC for a zone this phone doesn't know. */
    private fun zoneOf(city: WorldCity): ZoneId = runCatching { ZoneId.of(city.zone) }.getOrDefault(ZoneId.of("UTC"))

    fun encode(cities: List<WorldCity>): String = cities.joinToString("\n") { "${it.name}|${it.zone}" }

    /** Null when nothing was ever saved. */
    fun decode(stored: String?): List<WorldCity>? = stored?.lines()?.mapNotNull { line ->
        line.split('|').takeIf { it.size == 2 && it.all(String::isNotBlank) }?.let { (name, zone) -> WorldCity(name, zone) }
    }?.take(MAX)

    private fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("kirie_world_clock", Context.MODE_PRIVATE)

    /** The cities of the widget [id]. A new widget keeps the ones it starts with, so they don't change on a trip. */
    fun load(context: Context, id: String): List<WorldCity> =
        decode(prefs(context).getString(id, null)) ?: defaults(System.currentTimeMillis()).also { save(context, id, it) }

    fun save(context: Context, id: String, cities: List<WorldCity>) = prefs(context).edit().putString(id, encode(cities)).apply()

    fun remove(context: Context, id: String) = prefs(context).edit().remove(id).apply()

    /** The saved cities of the widgets in [ids], for a backup. */
    fun export(context: Context, ids: Collection<String>): Map<String, String> =
        ids.mapNotNull { id -> prefs(context).getString(id, null)?.let { id to it } }.toMap()

    fun import(context: Context, clocks: Map<String, String>, replaceIds: Set<String> = emptySet()) {
        if (clocks.isEmpty() && replaceIds.isEmpty()) return
        val written = prefs(context).edit().apply {
            replaceIds.forEach(::remove)
            clocks.forEach { (id, cities) -> putString(id, cities) }
        }.commit()
        if (!written) throw java.io.IOException("Couldn't save restored widget data")
    }
}
