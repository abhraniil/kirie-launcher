package dev.kirie.launcher.voice

import org.json.JSONArray
import org.json.JSONObject

/**
 * The text of one dictation, built from tinyasr's events: words that are final ("commit"), words
 * that may still change ("partial"), the whole text again at the end ("replace") and the
 * end-of-turn guesses ("eou"). See tinyasr.h for the events.
 */
class Transcript {
    private val final = ArrayList<Word>()
    private var open: List<Word> = emptyList()

    /** The last end-of-turn guess: over 0.5, the sentence has ended. */
    var endOfTurn = 0f
        private set

    /** Everything heard so far, the words still changing included. */
    val text: String get() = join(final + open)

    /** Only the words that won't change any more. */
    val finalText: String get() = join(final)

    /** Reads one answer of push or finish. Returns true when the text changed. */
    fun apply(events: String?): Boolean {
        if (events.isNullOrBlank()) return false
        val list = runCatching { JSONArray(events) }.getOrNull() ?: return false
        val before = text
        for (i in 0 until list.length()) {
            val event = list.optJSONObject(i) ?: continue
            when (event.optString("type")) {
                "commit" -> {
                    final += words(event.optJSONArray("words"))
                    open = emptyList()
                }
                "partial" -> open = words(event.optJSONArray("open")) + words(event.optJSONArray("tail"))
                "replace" -> {
                    final.clear()
                    final += words(event.optJSONArray("words"))
                    open = emptyList()
                }
                "eou" -> endOfTurn = event.optDouble("p", 0.0).toFloat()
            }
        }
        return text != before
    }

    /** Heard nothing yet. */
    val isEmpty: Boolean get() = final.isEmpty() && open.isEmpty()

    fun clear() {
        final.clear()
        open = emptyList()
        endOfTurn = 0f
    }

    private data class Word(val text: String, val join: Boolean)

    private fun words(array: JSONArray?): List<Word> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val w: JSONObject = array.optJSONObject(i) ?: return@mapNotNull null
            Word(w.optString("text"), w.optBoolean("join", false))
        }
    }

    /** A space between words unless a word joins the one before it; line breaks become spaces. */
    private fun join(words: List<Word>): String {
        val out = StringBuilder()
        for (w in words) {
            val t = w.text.replace('\n', ' ')
            if (t.isBlank()) {
                if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
                continue
            }
            if (out.isNotEmpty() && !w.join && out.last() != ' ') out.append(' ')
            out.append(t)
        }
        return out.toString().trim()
    }
}
