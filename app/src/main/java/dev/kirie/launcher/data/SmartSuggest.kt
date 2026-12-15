package dev.kirie.launcher.data

import kotlin.math.exp

/**
 * Ranks apps for the drawer's "For now" suggestions: the apps you usually open at this time of
 * day, like Pixel's app suggestions but worked out on the phone from Kirie's own launch log.
 */
object SmartSuggest {
    /** One count per hour of the day (0–23), as stored by [UsageRepository]. */
    fun bump(stored: String?, hour: Int): String {
        val hours = parse(stored).toMutableList()
        hours[hour.coerceIn(0, 23)]++
        return hours.joinToString(",")
    }

    fun parse(stored: String?): List<Int> {
        val parts = stored?.split(',')?.map { it.toIntOrNull() ?: 0 }.orEmpty()
        return if (parts.size == 24) parts else List(24) { 0 }
    }

    /**
     * How well an app fits [hour]: opens in this hour count most, the hours either side less,
     * wrapping round midnight. All-day popularity and a recent open add a little, so with no
     * hourly history yet (older launches) the order falls back to most used.
     */
    fun score(hours: List<Int>, hour: Int, launches: Int, lastUsedMs: Long, nowMs: Long): Double {
        fun at(offset: Int) = hours.getOrElse(((hour + offset) % 24 + 24) % 24) { 0 }.toDouble()
        val timeOfDay = at(0) * 3 + (at(-1) + at(1)) * 1.5 + (at(-2) + at(2)) * 0.5
        val hoursAgo = if (lastUsedMs > 0) (nowMs - lastUsedMs) / 3_600_000.0 else Double.MAX_VALUE
        val recent = if (hoursAgo < 48) exp(-hoursAgo / 6) else 0.0
        return timeOfDay + launches * 0.1 + recent
    }

    /** The [count] best apps by [score]; apps never opened from Kirie are left out. */
    fun <T> rank(
        apps: List<T>,
        key: (T) -> String,
        hourly: Map<String, List<Int>>,
        launchCounts: Map<String, Int>,
        lastUsed: Map<String, Long>,
        hour: Int,
        nowMs: Long,
        count: Int,
    ): List<T> = apps
        .filter { (launchCounts[key(it)] ?: 0) > 0 }
        .sortedByDescending {
            val k = key(it)
            score(hourly[k] ?: List(24) { 0 }, hour, launchCounts[k] ?: 0, lastUsed[k] ?: 0L, nowMs)
        }
        .take(count)
}
