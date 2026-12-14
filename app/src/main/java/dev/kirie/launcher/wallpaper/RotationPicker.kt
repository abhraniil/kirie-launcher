package dev.kirie.launcher.wallpaper

import java.net.URI
import kotlin.random.Random

/** Pure helpers for choosing the next photo and reading image links out of a web page or feed. */
object RotationPicker {

    /**
     * The next photo from [keys] (sorted by name). In order: the one after [lastKey], wrapping
     * round. Shuffle: any photo but [lastKey], so the wallpaper always visibly changes.
     */
    fun next(keys: List<String>, lastKey: String, shuffle: Boolean, random: Random = Random.Default): String? {
        if (keys.isEmpty()) return null
        if (keys.size == 1) return keys[0]
        if (shuffle) {
            val others = keys.filter { it != lastKey }
            return others[random.nextInt(others.size)]
        }
        val i = keys.indexOf(lastKey)
        return keys[(i + 1) % keys.size]
    }

    private val IMAGE_URL = Regex(
        """https?://[^\s"'<>()\\]+?\.(?:jpe?g|png|webp|avif|heic|gif)(?:\?[^\s"'<>\\]*)?(?=$|[\s"'<>()\\,\]])""",
        RegexOption.IGNORE_CASE,
    )
    private val IMG_SRC = Regex("""<img\b[^>]*?\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val OG_IMAGE = Regex("""<meta\b[^>]*?(?:property|name)\s*=\s*["']og:image["'][^>]*?content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ENCLOSURE = Regex("""<(?:enclosure|media:content)\b[^>]*?\burl\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    /**
     * Image links found in [text] (HTML, RSS/Atom, JSON or a plain list), resolved against
     * [base], deduplicated in the order they appear. Tiny tracking pixels and icons in pages are
     * not filtered here; the downloader skips anything too small to be a wallpaper.
     */
    fun imageLinks(text: String, base: String): List<String> {
        // JSON escapes slashes ("https:\/\/…") and HTML escapes ampersands.
        val clean = text.replace("\\/", "/").replace("&amp;", "&")
        val found = LinkedHashSet<String>()
        fun add(raw: String) {
            val url = resolve(base, raw.trim()) ?: return
            if (url.startsWith("http://") || url.startsWith("https://")) found += url
        }
        // Explicit image tags first: feeds' enclosures, a page's main image, then any <img>.
        ENCLOSURE.findAll(clean).forEach { add(it.groupValues[1]) }
        OG_IMAGE.findAll(clean).forEach { add(it.groupValues[1]) }
        IMG_SRC.findAll(clean).forEach { m -> m.groupValues[1].takeIf { !it.startsWith("data:") }?.let(::add) }
        IMAGE_URL.findAll(clean).forEach { add(it.value) }
        // Gallery pages (Wikipedia, Wikimedia Commons, any MediaWiki) show small thumbnails; use the originals.
        return found.map(::fullSize).distinct()
    }

    private val MEDIAWIKI_THUMB = Regex("""^(https?://[^?#]+)/thumb/(.+?)/\d+px-[^/?#]+$""")

    /** A MediaWiki thumbnail link (…/thumb/a/ab/Name.jpg/320px-Name.jpg) turned into the original's. */
    fun fullSize(url: String): String = MEDIAWIKI_THUMB.find(url)?.let { "${it.groupValues[1]}/${it.groupValues[2]}" } ?: url

    /**
     * Whether [link] looks like a web address worth trying: http(s), with a host that has a dot
     * (catches typos such as "https:/https://…", whose host would be "https").
     */
    fun isWebLink(link: String): Boolean {
        val uri = runCatching { URI(link.trim()) }.getOrNull() ?: return false
        val host = uri.host ?: return false
        return (uri.scheme == "https" || uri.scheme == "http") && '.' in host && !host.startsWith('.') && !host.endsWith('.')
    }

    private fun resolve(base: String, ref: String): String? =
        runCatching { URI(base).resolve(ref.replace(" ", "%20")).toString() }.getOrNull()
}
