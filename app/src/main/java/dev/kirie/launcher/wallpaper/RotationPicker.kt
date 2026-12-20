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

    /**
     * The next photo to try in one change, skipping [tried] ones and, when there is any other,
     * [current] (the photo showing now), so a failed try can't land back on it. In order, it
     * walks on from [after], the last photo tried (or the current one at first).
     */
    fun nextUntried(
        keys: List<String>,
        current: String,
        after: String,
        tried: Set<String>,
        shuffle: Boolean,
        random: Random = Random.Default,
    ): String? {
        val skip = if (keys.size > 1) tried + current else tried
        if (shuffle) {
            val pool = keys.filter { it !in skip }
            return if (pool.isEmpty()) null else pool[random.nextInt(pool.size)]
        }
        val i = keys.indexOf(after)
        for (step in 1..keys.size) {
            val k = keys[Math.floorMod(i + step, keys.size)]
            if (k !in skip) return k
        }
        return null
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
        // JSON lists often link images without a file ending (picsum's download_url, for one).
        jsonLinks(clean).forEach(::add)
        // MediaWiki thumbnails carry tracking query strings that differ per page; drop them so they dedupe.
        return found
            .map { u -> if (MEDIAWIKI_THUMB.matches(u)) u.substringBefore('?') else u }
            .filterNot(::isVectorImage)
            // GIFs on pages are banners and animations (Commons' donate.gif), not photos.
            .filterNot { it.substringBefore('?').lowercase().endsWith(".gif") }
            // Pages show one file at several sizes (500px, 1280px…); count it once, or "Change now"
            // could pick the photo already showing.
            .distinctBy { u -> MEDIAWIKI_THUMB.matchEntire(u)?.let { m -> m.groupValues[2] + "/" + m.groupValues[3] } ?: u }
    }

    /** Keys that name an image in JSON lists, as in "download_url", "image" or "urls.full". */
    private val IMAGE_KEY = Regex("""image|img|photo|picture|download|src|full|raw|original|hd|large""", RegexOption.IGNORE_CASE)
    private val JSON_LINK = Regex(""""([A-Za-z0-9_]+)"\s*:\s*"(https?://[^"\s]+)"""")

    /** Web links in a JSON text under image-like keys ("download_url", "image", …), in order. */
    private fun jsonLinks(text: String): List<String> {
        val start = text.trimStart().firstOrNull()
        if (start != '{' && start != '[') return emptyList()
        return JSON_LINK.findAll(text).filter { IMAGE_KEY.containsMatchIn(it.groupValues[1]) }.map { it.groupValues[2] }.toList()
    }

    /**
     * Logos and icons: SVG files, and MediaWiki's PNG renders of them (…/thumb/…/Logo.svg/120px-Logo.svg.png).
     * Asked for at 1920px they pass the size check, so they are skipped here.
     */
    private fun isVectorImage(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        if (path.endsWith(".svg")) return true
        val m = MEDIAWIKI_THUMB.matchEntire(url) ?: return false
        return m.groupValues[3].lowercase().endsWith(".svg")
    }

    /** …/thumb/<file path>/<N>px-<name>, as on Wikipedia, Wikimedia Commons and any MediaWiki. */
    private val MEDIAWIKI_THUMB = Regex("""^(https?://[^/?#]+)(/[^?#]*?)/thumb/([^?#]+?)/\d+px-([^/?#]+)(?:\?.*)?$""")

    /**
     * The addresses to try for one image link, best first. Gallery pages (Wikimedia Commons,
     * Wikipedia) only show small thumbnails, so for those: the same thumbnail at wallpaper widths
     * (MediaWiki serves only certain widths, hence two), then the original file, which can be
     * tens of megabytes. Wikimedia's thumbnails now come from thumb.wikimedia.org, but the
     * originals only from upload.wikimedia.org. Any other link is tried as is.
     */
    fun variants(url: String): List<String> {
        val m = MEDIAWIKI_THUMB.matchEntire(url) ?: return listOf(url)
        val (origin, prefix, file, name) = m.destructured
        val fileOrigin = if (origin.endsWith("://thumb.wikimedia.org")) origin.replace("://thumb.", "://upload.") else origin
        return listOf(
            "$origin$prefix/thumb/$file/1920px-$name",
            "$origin$prefix/thumb/$file/1280px-$name",
            "$fileOrigin$prefix/$file",
        )
    }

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
