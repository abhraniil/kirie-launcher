package dev.kirie.launcher.search

/**
 * Reads timer and alarm requests typed into search, like "timer 5 min", "10 minute timer",
 * "alarm 7:30", "alarm 6 pm" or "wake me at 6:15am". Plain text in, plain numbers out, so the
 * drawer can turn them into the clock app's own set-timer / set-alarm intents.
 */
object ClockQuery {
    data class Timer(val seconds: Int, val label: String)
    data class Alarm(val hour: Int, val minute: Int, val label: String)

    private const val UNIT = "(s|secs?|seconds?|m|mins?|minutes?|h|hrs?|hours?)"
    private val timerFirst = Regex("^(?:set )?(?:an? )?timer (?:for )?(\\d{1,3})\\s*$UNIT$")
    private val timerLast = Regex("^(?:set )?(?:an? )?(\\d{1,3})\\s*$UNIT(?: long)? timer$")
    private val alarm = Regex("^(?:set )?(?:an? )?(?:alarm|wake me(?: up)?)(?: for| at)? (\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?$")

    fun timer(query: String): Timer? {
        val q = query.trim().lowercase().replace(Regex("\\s+"), " ")
        val m = timerFirst.matchEntire(q) ?: timerLast.matchEntire(q) ?: return null
        val n = m.groupValues[1].toInt()
        val unit = m.groupValues[2]
        val seconds = when (unit.first()) {
            's' -> n
            'm' -> n * 60
            else -> n * 3600
        }
        // The clock app's EXTRA_LENGTH runs from 1 second to 24 hours.
        if (seconds !in 1..86_400) return null
        return Timer(seconds, "Timer for ${describe(n, unit.first())}")
    }

    fun alarm(query: String): Alarm? {
        val q = query.trim().lowercase().replace(Regex("\\s+"), " ")
        val m = alarm.matchEntire(q) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        val half = m.groupValues[3].firstOrNull()
        if (minute > 59) return null
        when (half) {
            'a' -> { if (hour !in 1..12) return null; if (hour == 12) hour = 0 }
            'p' -> { if (hour !in 1..12) return null; if (hour != 12) hour += 12 }
            else -> if (hour > 23) return null
        }
        return Alarm(hour, minute, "Alarm at %d:%02d".format(hour, minute))
    }

    private fun describe(n: Int, unit: Char): String {
        val word = when (unit) { 's' -> "second"; 'm' -> "minute"; else -> "hour" }
        return "$n $word" + if (n == 1) "" else "s"
    }
}
