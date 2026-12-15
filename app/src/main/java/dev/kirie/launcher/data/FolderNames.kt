package dev.kirie.launcher.data

import android.content.pm.ApplicationInfo

/**
 * Suggests a name for a new folder, the way Pixel Launcher does: when every app in it belongs
 * to the same kind ("Games", "Chat", "Music"…) or the same maker ("Google"), the folder is
 * named after it. Otherwise it stays unnamed. The user can always rename it.
 */
object FolderNames {
    /** Android's own app categories (set by the app's developer). */
    private val CATEGORIES = mapOf(
        ApplicationInfo.CATEGORY_GAME to "Games",
        ApplicationInfo.CATEGORY_SOCIAL to "Social",
        ApplicationInfo.CATEGORY_AUDIO to "Music",
        ApplicationInfo.CATEGORY_VIDEO to "Video",
        ApplicationInfo.CATEGORY_IMAGE to "Photos",
        ApplicationInfo.CATEGORY_NEWS to "News",
        ApplicationInfo.CATEGORY_MAPS to "Travel",
        ApplicationInfo.CATEGORY_PRODUCTIVITY to "Work",
    )

    /**
     * For apps without a category: words in the package name. Checked in order, so the more
     * specific groups come first ("photoshop" is Photos, not Shopping).
     */
    private val KEYWORDS: List<Pair<String, List<String>>> = listOf(
        "Chat" to listOf("whatsapp", "telegram", "messag", "signal", "orca", "discord", "slack", "viber", "wechat", "jp.naver.line", "mms", "sms"),
        "Social" to listOf("instagram", "facebook.katana", "twitter", "reddit", "snapchat", "tiktok", "musically", "barcelona", "mastodon", "bsky", "linkedin", "pinterest"),
        "Music" to listOf("spotify", "music", "soundcloud", "deezer", "tidal", "podcast", "audible", "shazam"),
        "Video" to listOf("youtube", "netflix", "primevideo", "avod", "hotstar", "disney", "twitch", "vlc", "mxtech", "video"),
        "Photos" to listOf("camera", "gallery", "photos", "photoshop", "snapseed", "lightroom", "picsart", "vsco"),
        "Money" to listOf("wallet", "bank", "upi", "phonepe", "paytm", "paypal", "paisa", "finance", "zerodha", "groww", "revolut", "venmo", "cashapp"),
        "Shopping" to listOf("shopping", "amazon.mshop", "flipkart", "myntra", "ebay", "aliexpress", "meesho", "etsy", "temu", "shein"),
        "Food" to listOf("swiggy", "zomato", "doordash", "ubereats", "dominos", "blinkit", "zepto", "instacart", "deliveroo"),
        "Travel" to listOf("maps", "uber", "olacabs", "rapido", "airbnb", "booking", "irctc", "makemytrip", "waze", "transit", "lyft"),
        "Work" to listOf("outlook", "teams", "zoom", "office", "docs", "sheets", "slides", "drive", "notion", "gm", "email"),
        "Tools" to listOf("calculator", "deskclock", "clock", "documentsui", "files", "compass", "recorder", "flashlight", "notes", "keep", "calendar", "settings"),
    )

    /** Makers whose apps people often keep together. */
    private val MAKERS = listOf(
        "com.google." to "Google",
        "com.microsoft." to "Microsoft",
        "com.samsung." to "Samsung",
        "com.sec." to "Samsung",
        "com.adobe." to "Adobe",
    )

    /** The kind of one app, from its Android category or else its package name; null if unknown. */
    fun kindOf(packageName: String, category: Int): String? {
        CATEGORIES[category]?.let { return it }
        val pkg = packageName.lowercase()
        return KEYWORDS.firstOrNull { (_, words) -> words.any { it in pkg } }?.first
    }

    /** A name for a folder of these apps (package name, Android category), or null. */
    fun suggest(apps: List<Pair<String, Int>>): String? {
        if (apps.size < 2) return null
        val kinds = apps.map { (pkg, cat) -> kindOf(pkg, cat) }
        kinds.first()?.let { kind -> if (kinds.all { it == kind }) return kind }
        val maker = MAKERS.firstOrNull { (prefix, _) -> apps.first().first.startsWith(prefix) }?.second ?: return null
        return maker.takeIf { apps.all { (pkg, _) -> MAKERS.any { (p, m) -> m == maker && pkg.startsWith(p) } } }
    }
}
