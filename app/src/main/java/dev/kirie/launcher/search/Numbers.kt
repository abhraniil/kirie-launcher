package dev.kirie.launcher.search

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * [text] with its numbers written plainly: thousands separators taken out and a "." for the
 * decimals. The phone's number format decides which mark is which: where decimals take a dot,
 * "1,000" and India's "1,00,000" are grouped numbers; where they take a comma, "1.000" is.
 * A comma that can't be grouping ("1,5") is read as a decimal comma everywhere.
 */
internal fun plainNumbers(text: String, locale: Locale = Locale.getDefault()): String {
    val grouping = if (DecimalFormatSymbols.getInstance(locale).decimalSeparator == ',') '.' else ','
    val ungrouped = (if (grouping == ',') COMMA_GROUPS else DOT_GROUPS).replace(text) { m -> m.value.filter { it != grouping } }
    return ungrouped.replace(',', '.')
}

private val COMMA_GROUPS = groups(",")
private val DOT_GROUPS = groups("\\.")

/** Whole numbers grouped in threes (1,000,000) or the Indian way (10,00,000). None starts with 0. */
private fun groups(mark: String) =
    Regex("(?<![\\d.,])[1-9](?:\\d{0,2}(?:$mark\\d{3})+|\\d?(?:$mark\\d{2})*$mark\\d{3})(?!\\d|$mark\\d)")
