package dev.kirie.launcher.voice

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * What was said, made ready for the search box. [text] goes into the search field as if typed.
 * [openApp] is set when the words asked to open something ("open WhatsApp", "व्हाट्सएप खोलो"): the
 * name to look for among the apps. When no app has that name, [text] is searched instead.
 */
data class SpokenQuery(val text: String, val openApp: String? = null)

/**
 * Turns a spoken sentence into a search query: no full stop or question mark at the end, numbers
 * as digits where the search answers something with them (sums, timers, alarms, conversions), and
 * spoken sums in the calculator's signs. "What is twelve times seven?" becomes "12 × 7", and
 * "Set a timer for five minutes." becomes "set a timer for 5 minutes".
 */
object SpokenQueries {
    private val englishOpen = Regex("^(?:please\\s+)?(?:open|launch)\\s+(?:the\\s+|my\\s+)?(.+?)(?:\\s+app)?(?:\\s+please)?$", RegexOption.IGNORE_CASE)
    // Hindi puts the verb last ("व्हाट्सएप खोलो"), or says "open" in English ("ओपन व्हाट्सएप", "व्हाट्सएप ओपन करो").
    private val hindiOpenLast = Regex("^(.+?)\\s+(?:खोलो|खोलें|खोलिए|खोलिये|खोल दो|खोल दीजिए|चलाओ|चलाएं|चलाइए|ओपन करो|ओपन करें|ओपन कीजिए)$")
    private val hindiOpenFirst = Regex("^(?:ओपन|खोलो)\\s+(.+)$")

    /** Words in front of a sum that the calculator doesn't need. */
    private val askPrefix = Regex("^(?:what(?:'s| is)|how much is|calculate|compute|kitna hai)\\s+", RegexOption.IGNORE_CASE)

    /** The words that make numbers worth writing as digits. */
    private val numeric = Regex(
        "\\b(?:times|plus|minus|divided|multiplied|into|percent|squared|power|timer|alarm|wake|seconds?|minutes?|hours?|" +
            "in|to|am|pm)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** "2 point 5", and "3 point 1 4" with its decimals said one by one. */
    private val decimal = Regex("(?<![\\d.,])(\\d+) point (\\d+(?: \\d\\b)*)", RegexOption.IGNORE_CASE)

    /** An alarm's hour and minutes said apart: "alarm for 7 30", "wake me at 7 oh 5". */
    private val alarmTime = Regex("\\b((?:alarm|wake me(?: up)?)(?: for| at)?) (\\d{1,2}) (?:(?:oh|o) (\\d)|([0-5]\\d))\\b", RegexOption.IGNORE_CASE)
    private val oClock = Regex("(?<=\\d)\\s+o['’]?\\s?clock\\b", RegexOption.IGNORE_CASE)

    fun read(spoken: String): SpokenQuery {
        val clean = tidy(spoken)
        if (clean.isEmpty()) return SpokenQuery("")
        val app = (englishOpen.matchEntire(clean) ?: hindiOpenLast.matchEntire(clean) ?: hindiOpenFirst.matchEntire(clean))
            ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        return SpokenQuery(forSearch(clean), app)
    }

    /** No sentence punctuation at the ends, one space between words, "a.m." as "am". */
    internal fun tidy(spoken: String): String = spoken
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\b([ap])\\.\\s?m\\.?(?=\\s|$)", RegexOption.IGNORE_CASE)) { "${it.groupValues[1].lowercase()}m" }
        .trim()
        .trim { it.isWhitespace() || it in ".?!,;:…।" }
        .trim()

    /** Digits and signs where a sum, a timer, an alarm or a conversion was spoken. */
    internal fun forSearch(text: String, locale: Locale = Locale.getDefault()): String {
        // The mark the search reads as a decimal one in this number format.
        val mark = DecimalFormatSymbols.getInstance(locale).decimalSeparator.let { if (it == ',') ',' else '.' }
        val digits = NumberWords.toDigits(text)
            .replace(decimal) { "${it.groupValues[1]}$mark${it.groupValues[2].replace(" ", "")}" }
            .replace(oClock, "")
            .replace(alarmTime) { m ->
                val (start, hour, single, minutes) = m.destructured
                "$start $hour:${minutes.ifEmpty { "0$single" }}"
            }
        // Numbers only help the answers that read them; an app's or a person's name keeps its words.
        if (!numeric.containsMatchIn(digits) || digits.none { it.isDigit() }) return text
        val signs = digits
            .replace(Regex("(?<=\\d)\\s+(?:times|multiplied by|into|x)\\s+(?=\\d|\\()", RegexOption.IGNORE_CASE), " × ")
            .replace(Regex("(?<=\\d)\\s+divided by\\s+(?=\\d)", RegexOption.IGNORE_CASE), " ÷ ")
            .replace(Regex("(?<=\\d)\\s+plus\\s+(?=\\d)", RegexOption.IGNORE_CASE), " + ")
            .replace(Regex("(?<=\\d)\\s+minus\\s+(?=\\d)", RegexOption.IGNORE_CASE), " − ")
            .replace(Regex("(?<=\\d)\\s*(?:percent|per cent)\\b", RegexOption.IGNORE_CASE), "%")
            .replace(Regex("(?<=\\d)\\s+squared\\b", RegexOption.IGNORE_CASE), "^2")
            .replace(Regex("(?<=\\d)\\s+to the power of\\s+(?=\\d)", RegexOption.IGNORE_CASE), "^")
        // Only a sum loses "what is": the calculator reads signs and digits and nothing else.
        val sum = Regex("\\d\\s*[×÷+−^%]").containsMatchIn(signs)
        return if (sum) askPrefix.replace(signs, "") else signs
    }
}

/** English number words as digits: "twenty five" is "25", "one hundred and five" is "105". */
internal object NumberWords {
    private val units = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
        "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19,
    )
    private val tens = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
    )

    fun toDigits(text: String): String {
        val words = text.split(' ')
        val out = ArrayList<String>(words.size)
        var i = 0
        while (i < words.size) {
            val read = number(words, i)
            if (read == null) {
                out += words[i]
                i++
            } else {
                out += read.first.toString() + trailing(words[read.second - 1])
                i = read.second
            }
        }
        return out.joinToString(" ")
    }

    /** Punctuation after the last number word ("seven?"), kept after the digits. */
    private fun trailing(word: String) = word.takeLastWhile { !it.isLetter() }

    private fun bare(word: String) = word.lowercase().trim { !it.isLetter() }.replace("-", " ")

    private enum class Last { NONE, UNIT, TENS, HUNDRED, THOUSAND, AND }

    /** The number that starts at [start] and the index after it, or null when no number starts there. */
    private fun number(words: List<String>, start: Int): Pair<Int, Int>? {
        var total = 0
        var current = 0
        var last = Last.NONE
        var i = start
        fun numberWord(w: String) = w in units || w in tens
        while (i < words.size) {
            // "twenty-five" comes as one word.
            val parts = bare(words[i]).split(' ').filter { it.isNotEmpty() }
            if (parts.isEmpty()) break
            val before = Triple(total, current, last)
            var took = true
            for (w in parts) {
                val fresh = last == Last.NONE || last == Last.HUNDRED || last == Last.THOUSAND || last == Last.AND
                when {
                    w in units && (fresh || (last == Last.TENS && units.getValue(w) in 1..9)) -> {
                        current += units.getValue(w)
                        last = Last.UNIT
                    }
                    w in tens && fresh -> {
                        current += tens.getValue(w)
                        last = Last.TENS
                    }
                    w == "hundred" && last == Last.UNIT && current % 100 in 1..9 -> {
                        current = current / 100 * 100 + current % 100 * 100
                        last = Last.HUNDRED
                    }
                    w == "thousand" && (last == Last.UNIT || last == Last.TENS || last == Last.HUNDRED) && total == 0 -> {
                        total = current * 1000
                        current = 0
                        last = Last.THOUSAND
                    }
                    w == "and" && (last == Last.HUNDRED || last == Last.THOUSAND) &&
                        i + 1 < words.size && numberWord(bare(words[i + 1]).split(' ').first()) -> last = Last.AND
                    else -> took = false
                }
                if (!took) break
            }
            if (!took) {
                // A word that is only partly a number ("twenty-something") is left as it is.
                total = before.first
                current = before.second
                last = before.third
                break
            }
            i++
            // Punctuation after a word ends the number: "seven?" or "five,".
            if (!words[i - 1].last().isLetter()) break
        }
        if (i == start || last == Last.AND) return null
        return (total + current) to i
    }
}
