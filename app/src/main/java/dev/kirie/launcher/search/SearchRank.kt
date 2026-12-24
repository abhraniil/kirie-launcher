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

    /** Only fits when one wrong, missing, extra or swapped letter is forgiven. */
    const val TYPO = 5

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
            q.length >= 4 && nearlyStartsWord(name, q) -> TYPO
            else -> null
        }
    }

    /**
     * Ranks [items] by [label], best first and otherwise in the order given. Guesses at a typo
     * are only kept when nothing really matches.
     */
    fun <T> rank(items: List<T>, query: String, label: (T) -> String): List<Pair<T, Int>> {
        val hits = items.mapNotNull { item -> of(label(item), query)?.let { item to it } }.sortedBy { it.second }
        return if (hits.isNotEmpty() && hits.first().second < TYPO) hits.filter { it.second < TYPO } else hits
    }

    /** Whether a word of [name] starts with [q] give or take one letter. The first letter must be right. */
    private fun nearlyStartsWord(name: String, q: String): Boolean = name.indices.any { at ->
        name[at].isLetterOrDigit() && (at == 0 || !name[at - 1].isLetterOrDigit()) && nearlyStarts(name.substring(at), q)
    }

    private fun nearlyStarts(text: String, q: String): Boolean {
        val i = q.commonPrefixWith(text).length
        if (i == 0) return false
        // "news" shares three letters with "Newton" too, so when only the last letter is off, the
        // name's word has to end about where the typing does.
        if (i >= q.length - 1) {
            var end = i
            while (end < text.length && text[end].isLetterOrDigit()) end++
            return end >= 4 && end <= q.length + 1
        }
        val typed = q.substring(i)
        val rest = text.substring(i)
        return rest.drop(1).startsWith(typed.drop(1)) || // a wrong letter
            rest.drop(1).startsWith(typed) || // a missing letter
            rest.startsWith(typed.drop(1)) || // one letter too many
            (rest.length >= 2 && typed[0] == rest[1] && typed[1] == rest[0] && rest.drop(2).startsWith(typed.drop(2))) // two swapped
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
