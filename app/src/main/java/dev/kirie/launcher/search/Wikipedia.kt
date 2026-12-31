package dev.kirie.launcher.search

import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Wikipedia articles for the drawer's search (opt-in: what you type is sent to Wikipedia).
 * Uses MediaWiki's REST title search, which completes titles and adds the short Wikidata
 * description, in the phone's language when Wikipedia has one.
 */
object Wikipedia {
    private const val USER_AGENT = "KirieLauncher/1.0 (Android home screen search)"

    /** Wikipedia language editions use the ISO 639 code; a few differ from Java's. */
    fun language(locale: Locale = Locale.getDefault()): String = when (val l = locale.language) {
        "", "und" -> "en"
        "iw" -> "he"
        "in" -> "id"
        "ji" -> "yi"
        else -> l
    }

    fun searchUrl(query: String, lang: String, limit: Int): String =
        "https://$lang.wikipedia.org/w/rest.php/v1/search/title?limit=$limit&q=" + URLEncoder.encode(query.trim(), "UTF-8")

    fun articleUrl(lang: String, key: String): String = "https://$lang.wikipedia.org/wiki/" + Uri.encode(key, "_()")

    /** Parses a search/title answer into results. Disambiguation-style blank descriptions stay blank. */
    fun parse(json: String, lang: String): List<SearchResult.Wiki> {
        val pages = JSONObject(json).optJSONArray("pages") ?: return emptyList()
        return (0 until pages.length()).mapNotNull { i ->
            val p = pages.optJSONObject(i) ?: return@mapNotNull null
            val title = p.optString("title").ifBlank { return@mapNotNull null }
            val key = p.optString("key").ifBlank { title.replace(' ', '_') }
            val description = if (p.isNull("description")) "" else p.optString("description")
            SearchResult.Wiki(title, description, lang, key)
        }
    }

    /** Looks [query] up. Call off the main thread; throws on network errors. */
    fun search(query: String, limit: Int = 3): List<SearchResult.Wiki> {
        val lang = language()
        val conn = (URL(searchUrl(query, lang, limit)).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) return emptyList()
            return parse(conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (out.size() + count > 512 * 1024) throw java.io.IOException("Response is too large")
                    out.write(buffer, 0, count)
                }
                out.toString("UTF-8")
            }, lang)
        } finally {
            conn.disconnect()
        }
    }
}
