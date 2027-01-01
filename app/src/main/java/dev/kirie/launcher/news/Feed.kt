package dev.kirie.launcher.news

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.w3c.dom.Element
import org.xml.sax.SAXException

data class Headline(val title: String, val link: String, val source: String, val at: Long)

/** RSS and Atom feeds the person adds themselves, read straight from the site that publishes them. */
object Feed {
    private const val USER_AGENT = "KirieLauncher/1.0 (Android home screen news widget)"
    private const val MOST_BYTES = 2 * 1024 * 1024
    const val MAX_FEEDS = 6

    /** What was typed, as an https address, or null when it can't be one. */
    fun address(typed: String): String? {
        val t = typed.trim()
        if (t.isEmpty() || t.any { it.isWhitespace() } || !t.substringAfter("://").substringBefore('/').contains('.')) return null
        return when {
            t.startsWith("https://", ignoreCase = true) -> t
            t.startsWith("http://", ignoreCase = true) -> "https://" + t.substring(7)
            else -> "https://$t"
        }
    }

    /** The headlines of an RSS or Atom document; empty when it is neither. */
    fun parse(xml: ByteArray): List<Headline> {
        // A document type could make a small file grow without end, and no feed needs one.
        if (hasDocumentType(xml)) return emptyList()
        val root = try {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(xml)).documentElement
        } catch (e: SAXException) {
            return emptyList()
        } catch (e: IOException) {
            return emptyList()
        }
        val channel = root.children("channel").firstOrNull() ?: root
        val source = channel.text("title")
        val entries = channel.children("item").ifEmpty { root.children("item") }.ifEmpty { root.children("entry") }
        return entries.mapNotNull { e ->
            val title = e.text("title").ifEmpty { return@mapNotNull null }
            val link = e.children("link").let { links ->
                links.firstOrNull { it.getAttribute("rel") in listOf("", "alternate") && it.hasAttribute("href") }?.getAttribute("href")
                    ?: links.firstOrNull()?.textContent?.trim().orEmpty()
            }
            if (!link.startsWith("http")) return@mapNotNull null
            Headline(title, link, source, time(e.text("pubDate").ifEmpty { e.text("updated").ifEmpty { e.text("published") } }))
        }
    }

    /**
     * Whether [xml] declares a document type anywhere, read in the character set the parser would use
     * (UTF-16 and UTF-32 included, with or without a byte-order mark), so it can't hide in another
     * encoding or behind a long comment.
     */
    internal fun hasDocumentType(xml: ByteArray): Boolean {
        fun at(i: Int) = if (i < xml.size) xml[i].toInt() and 0xFF else -1
        val charset = when {
            at(0) == 0x00 && at(1) == 0x00 && at(2) == 0xFE && at(3) == 0xFF -> charset("UTF-32BE")
            at(0) == 0xFF && at(1) == 0xFE && at(2) == 0x00 && at(3) == 0x00 -> charset("UTF-32LE")
            at(0) == 0x00 && at(1) == 0x00 && at(2) == 0x00 && at(3) == 0x3C -> charset("UTF-32BE")
            at(0) == 0x3C && at(1) == 0x00 && at(2) == 0x00 && at(3) == 0x00 -> charset("UTF-32LE")
            at(0) == 0xFE && at(1) == 0xFF -> Charsets.UTF_16BE
            at(0) == 0xFF && at(1) == 0xFE -> Charsets.UTF_16LE
            at(0) == 0x00 && at(1) == 0x3C -> Charsets.UTF_16BE
            at(0) == 0x3C && at(1) == 0x00 -> Charsets.UTF_16LE
            // UTF-8, ASCII and the ISO-8859 sets all write "<!DOCTYPE" in the same bytes.
            else -> Charsets.ISO_8859_1
        }
        val text = String(xml, charset)
        return text.contains("<!DOCTYPE", ignoreCase = true) || text.contains("<!ENTITY", ignoreCase = true)
    }

    private fun Element.children(name: String): List<Element> =
        (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }.filter { it.tagName == name }

    private fun Element.text(name: String): String = children(name).firstOrNull()?.textContent?.trim().orEmpty()

    private fun time(text: String): Long = runCatching { ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }
        .getOrDefault(0L)

    /** Downloads one feed. Call off the main thread; throws on network errors. */
    fun fetch(url: String): List<Headline> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            val out = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    out.write(chunk, 0, n)
                    if (out.size() > MOST_BYTES) throw IOException("The feed is too large")
                }
            }
            return parse(out.toByteArray())
        } finally {
            conn.disconnect()
        }
    }

    /** Newest first from all of them together; a feed that fails is left out. */
    fun merge(feeds: List<List<Headline>>): List<Headline> = feeds.flatten().distinctBy { it.link }.sortedByDescending { it.at }.take(30)

    fun encode(urls: List<String>): String = JSONObject().put("feeds", JSONArray(urls)).toString()

    fun decode(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONObject(text).optJSONArray("feeds") ?: return emptyList()
            (0 until a.length()).mapNotNull { address(a.optString(it)) }.take(MAX_FEEDS)
        } catch (e: JSONException) {
            emptyList()
        }
    }
}
