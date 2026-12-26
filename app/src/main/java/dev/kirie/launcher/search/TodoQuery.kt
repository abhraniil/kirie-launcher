package dev.kirie.launcher.search

/** Reads "todo buy milk", "to-do: call Ana" or "add bread to my list" typed into search. */
object TodoQuery {
    private val first = Regex("^(?:add )?(?:to[- ]?do|task)\\s*[: ]\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val last = Regex("^add (.+) to (?:my |the )?(?:to[- ]?do |shopping )?list$", RegexOption.IGNORE_CASE)

    /** What to put on the list, or null when the query doesn't ask for that. */
    fun read(query: String): String? {
        val q = query.trim()
        val m = last.matchEntire(q) ?: first.matchEntire(q) ?: return null
        // As if written on the list by hand.
        return m.groupValues[1].trim().replaceFirstChar { it.uppercase() }.ifEmpty { null }
    }
}
