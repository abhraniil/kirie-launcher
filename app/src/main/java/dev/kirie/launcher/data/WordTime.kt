package dev.kirie.launcher.data

/** The time the way people say it, to the nearest five minutes: "twenty past", "ten". */
object WordTime {
    private val Hours = listOf("twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven")
    private val Minutes = listOf("", "five", "ten", "quarter", "twenty", "twenty-five", "half")

    /** Two parts: what comes before the hour (empty on the hour), and the hour. */
    fun say(hour: Int, minute: Int): Pair<String, String> {
        val step = (minute + 2) / 5
        // Past the half the next hour is meant: "ten to eleven".
        val to = step > 6
        val named = Hours[(hour + if (to) 1 else 0) % 12]
        return when (step) {
            0, 12 -> "" to "$named o’clock"
            else -> "${Minutes[if (to) 12 - step else step]} ${if (to) "to" else "past"}" to named
        }
    }
}
