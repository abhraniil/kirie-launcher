package dev.kirie.launcher.search

import java.text.Normalizer

/**
 * How well a name matches what was typed, so search can list the likeliest result first.
 * Lower is better; null means it doesn't match at all.
 */
object SearchRank {
    const val EXACT = 0
    const val PREFIX = 1
    const val WORD_START = 2
    const val INITIALS = 3
    const val INSIDE = 4

    /** [text] in lower case without accents, so "cafe" finds "Café". */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase()

    fun of(label: String, query: String): Int? {
        val q = normalize(query.trim())
        if (q.isEmpty()) return EXACT
        val name = normalize(label)
        return when {
            name == q -> EXACT
            name.startsWith(q) -> PREFIX
            startsWord(name, q) -> WORD_START
            // "gm" finds Google Maps and "yt" finds YouTube.
            q.length >= 2 && initials(label).startsWith(q) -> INITIALS
            name.contains(q) -> INSIDE
            else -> null
        }
    }

    private fun startsWord(name: String, q: String): Boolean {
        var at = name.indexOf(q)
        while (at >= 0) {
            if (at > 0 && !name[at - 1].isLetterOrDigit()) return true
            at = name.indexOf(q, at + 1)
        }
        return false
    }

    /** The first letter of each word, counting a capital inside a word ("YouTube" gives "yt"). */
    private fun initials(label: String): String {
        val out = StringBuilder()
        label.forEachIndexed { i, c ->
            val before = label.getOrNull(i - 1)
            val starts = before == null || !before.isLetterOrDigit() || (c.isUpperCase() && before.isLowerCase())
            if (c.isLetterOrDigit() && starts) out.append(c)
        }
        return normalize(out.toString())
    }

    private val MARKS = Regex("\\p{Mn}+")
}
