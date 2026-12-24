package dev.kirie.launcher.ui.settings

import java.util.Locale

private val HYPHENS = Regex("[-\u2010\u2011\u2013]")
private val SPACES = Regex("\\s+")

/** True when every word of [query] is somewhere in [texts]. An empty query matches everything. */
internal fun settingMatches(query: String, vararg texts: String): Boolean {
    val words = searchable(query).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val text = texts.joinToString(" ") { searchable(it) }
    return words.all { it in text }
}

/** Lower case, without hyphens or dashes ("Wi‑Fi" is "wifi", "A–Z" is "az"), in British spelling. */
private fun searchable(text: String): String =
    text.lowercase(Locale.ROOT)
        .replace(HYPHENS, "")
        .replace(SPACES, " ")
        .replace("color", "colour")
        .replace("gray", "grey")
