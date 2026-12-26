package dev.kirie.launcher.search

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Patterns
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import dev.kirie.launcher.data.AppShortcut

/** Something besides an app that the drawer's search found. */
@Immutable
sealed interface SearchResult {
    /** "12 × 7" = 84. Tap copies the answer. */
    data class Calculation(val expression: String, val answer: String) : SearchResult

    /** "10 km" = "6.214 mi". Tap copies the answer. */
    data class Conversion(val from: String, val answer: String) : SearchResult

    data class Contact(val name: String, val number: String?, val lookupUri: Uri) : SearchResult

    /** A page of Android's Settings app. */
    data class SettingsPage(val label: String, val action: String) : SearchResult

    data class Shortcut(val shortcut: AppShortcut, val appLabel: String) : SearchResult

    /** Call, text, e-mail or open a web address typed into the search box. */
    /** Opens [intent], or puts [todo] on the To-do widget's list. */
    data class QuickAction(val label: String, val intent: Intent, val todo: String? = null) : SearchResult

    /** One occurrence of a calendar event; [begin]/[end] in epoch ms. */
    data class Event(val eventId: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val location: String) : SearchResult

    /** A Wikipedia article: [key] is its title as used in links. */
    data class Wiki(val title: String, val description: String, val lang: String, val key: String) : SearchResult
}

/** Android Settings pages that search can open, with extra words people might type. */
private val SETTINGS_PAGES: List<Triple<String, String, List<String>>> = listOf(
    Triple("Wi‑Fi", Settings.ACTION_WIFI_SETTINGS, listOf("wifi", "wireless", "internet", "network")),
    Triple("Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, listOf("pair", "headphones")),
    Triple("Mobile data", Settings.ACTION_DATA_ROAMING_SETTINGS, listOf("roaming", "sim", "cellular")),
    Triple("Airplane mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS, listOf("flight", "aeroplane")),
    Triple("Hotspot & tethering", "android.settings.TETHER_SETTINGS", listOf("tether", "share internet")),
    Triple("Display", Settings.ACTION_DISPLAY_SETTINGS, listOf("brightness", "screen", "font size", "dark")),
    Triple("Sound & vibration", Settings.ACTION_SOUND_SETTINGS, listOf("volume", "ringtone", "vibrate")),
    Triple("Notifications", "android.settings.NOTIFICATION_SETTINGS", listOf("alerts")),
    Triple("Battery", Settings.ACTION_BATTERY_SAVER_SETTINGS, listOf("power", "saver")),
    Triple("Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, listOf("space", "memory", "files")),
    Triple("Apps", Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, listOf("applications", "uninstall")),
    Triple("Default apps", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, listOf("browser", "home app", "launcher")),
    Triple("Location", Settings.ACTION_LOCATION_SOURCE_SETTINGS, listOf("gps")),
    Triple("Security", Settings.ACTION_SECURITY_SETTINGS, listOf("lock", "password", "pin", "fingerprint")),
    Triple("Privacy", Settings.ACTION_PRIVACY_SETTINGS, listOf("permissions")),
    Triple("Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS, listOf("talkback", "magnify")),
    Triple("Date & time", Settings.ACTION_DATE_SETTINGS, listOf("clock", "timezone", "time zone")),
    Triple("Languages & input", Settings.ACTION_LOCALE_SETTINGS, listOf("language", "keyboard")),
    Triple("Keyboard", Settings.ACTION_INPUT_METHOD_SETTINGS, listOf("ime", "typing")),
    Triple("Accounts", Settings.ACTION_SYNC_SETTINGS, listOf("sync", "google account")),
    Triple("NFC", Settings.ACTION_NFC_SETTINGS, listOf("tap to pay", "contactless")),
    Triple("VPN", Settings.ACTION_VPN_SETTINGS, listOf("private network")),
    Triple("Developer options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, listOf("adb", "usb debugging")),
    Triple("About phone", Settings.ACTION_DEVICE_INFO_SETTINGS, listOf("android version", "model", "build number")),
    Triple("Wallpaper", Intent.ACTION_SET_WALLPAPER, listOf("background")),
    Triple("Do not disturb", "android.settings.ZEN_MODE_SETTINGS", listOf("dnd", "silent", "quiet")),
    Triple("Cast", Settings.ACTION_CAST_SETTINGS, listOf("screen mirror", "chromecast")),
)

/** The non-app search sources. Each is cheap except contacts and shortcuts (call off the main thread). */
object SearchProviders {

    fun calculate(query: String): SearchResult.Calculation? =
        Calculator.evaluate(query)?.let { SearchResult.Calculation(query.trim(), Calculator.format(it)) }

    fun convert(query: String): SearchResult.Conversion? =
        UnitConverter.convert(query)?.let { r ->
            SearchResult.Conversion("${Calculator.format(r.input)}${unitGap(r.from)}${r.from}", "${roundForDisplay(r.value)}${unitGap(r.to)}${r.to}")
        }

    /** Degrees sit right against the number (72°F); other units get a space (10 km). */
    private fun unitGap(unit: String) = if (unit.startsWith("°")) "" else " "

    /** Conversions show at most 4 decimals (6 significant digits for tiny values): 22.2222, 6.2137. */
    internal fun roundForDisplay(v: Double): String {
        if (v == 0.0 || !v.isFinite()) return Calculator.format(v)
        val bd = java.math.BigDecimal(v)
        val rounded = if (kotlin.math.abs(v) >= 1) bd.setScale(4, java.math.RoundingMode.HALF_UP)
        else bd.round(java.math.MathContext(6, java.math.RoundingMode.HALF_UP))
        return rounded.stripTrailingZeros().toPlainString()
    }

    fun settings(context: Context, query: String, limit: Int = 3): List<SearchResult.SettingsPage> {
        val pm = context.packageManager
        return rankedPages(query)
            .filter { (_, action, _) -> Intent(action).resolveActivity(pm) != null }
            .take(limit)
            .map { (label, action, _) -> SearchResult.SettingsPage(label, action) }
    }

    /** The names of the settings pages that match [query], best first. */
    internal fun settingsMatching(query: String): List<String> = rankedPages(query).map { it.first }

    /** Pages whose own name starts with the query come first, then keyword matches, then the rest. */
    private fun rankedPages(query: String): List<Triple<String, String, List<String>>> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        val ranked = SETTINGS_PAGES
            .mapNotNull { page ->
                val (label, _, words) = page
                val byName = SearchRank.of(label, q)
                val byWord = if (words.any { it.startsWith(q) || q.startsWith(it) }) SearchRank.INITIALS else null
                listOfNotNull(byName, byWord).minOrNull()?.let { page to it }
            }
            .sortedBy { it.second }
        // A guess at a typo only helps when no page really matches.
        val sure = ranked.filter { it.second < SearchRank.TYPO }
        return sure.ifEmpty { ranked }.map { it.first }
    }

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun contacts(context: Context, query: String, limit: Int = 4): List<SearchResult.Contact> {
        val q = query.trim()
        if (q.length < 2 || !hasContactsPermission(context)) return emptyList()
        val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(q))
        val found = mutableListOf<SearchResult.Contact>()
        try {
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.LOOKUP_KEY,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.HAS_PHONE_NUMBER,
                ),
                null, null,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            )?.use { c ->
                while (c.moveToNext() && found.size < limit) {
                    val id = c.getLong(0)
                    val lookup = c.getString(1) ?: continue
                    val name = c.getString(2) ?: continue
                    val number = if (c.getInt(3) > 0) firstNumber(context, id) else null
                    found += SearchResult.Contact(name, number, ContactsContract.Contacts.getLookupUri(id, lookup))
                }
            }
        } catch (e: Exception) {
            // A missing or broken contacts provider: no contact results.
        }
        return found
    }

    private fun firstNumber(context: Context, contactId: Long): String? = try {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contactId.toString()),
            "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
        )?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: Exception) {
        null
    }

    fun hasCalendarPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * Calendar events whose title, description or place matches [query], from yesterday to three
     * months ahead, soonest first. Uses the calendar provider's own search (Instances search URI),
     * so repeating events show their next occurrences.
     */
    fun events(context: Context, query: String, now: Long = System.currentTimeMillis(), limit: Int = 3): List<SearchResult.Event> {
        val q = query.trim()
        if (q.length < 2 || !hasCalendarPermission(context)) return emptyList()
        val day = 24 * 60 * 60 * 1000L
        val builder = CalendarContract.Instances.CONTENT_SEARCH_URI.buildUpon()
        ContentUris.appendId(builder, now - day)
        ContentUris.appendId(builder, now + 92 * day)
        builder.appendPath(q)
        val found = mutableListOf<SearchResult.Event>()
        try {
            context.contentResolver.query(
                builder.build(),
                arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.EVENT_LOCATION,
                ),
                // Leave out what has already ended.
                "${CalendarContract.Instances.END} >= ?",
                arrayOf(now.toString()),
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext() && found.size < limit) {
                    val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                    found += SearchResult.Event(c.getLong(0), title, c.getLong(2), c.getLong(3), c.getInt(4) == 1, c.getString(5).orEmpty())
                }
            }
        } catch (e: Exception) {
            // No calendar provider, or it refused: no event results.
        }
        return found
    }

    /** Offers to call/text a phone number, e-mail an address, open a web address, or set a timer or alarm. */
    fun quickActions(query: String): List<SearchResult.QuickAction> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val digits = q.filter { it.isDigit() }
        return buildList {
            ClockQuery.timer(q)?.let { t ->
                add(
                    SearchResult.QuickAction(
                        t.label,
                        Intent(AlarmClock.ACTION_SET_TIMER)
                            .putExtra(AlarmClock.EXTRA_LENGTH, t.seconds)
                            .putExtra(AlarmClock.EXTRA_SKIP_UI, false),
                    ),
                )
            }
            ClockQuery.alarm(q)?.let { a ->
                add(
                    SearchResult.QuickAction(
                        a.label,
                        Intent(AlarmClock.ACTION_SET_ALARM)
                            .putExtra(AlarmClock.EXTRA_HOUR, a.hour)
                            .putExtra(AlarmClock.EXTRA_MINUTES, a.minute)
                            .putExtra(AlarmClock.EXTRA_SKIP_UI, false),
                    ),
                )
            }
            if (digits.length >= 3 && q.all { it.isDigit() || it in "+ -()" }) {
                add(SearchResult.QuickAction("Call $q", Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(q)))))
                add(SearchResult.QuickAction("Message $q", Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(q)))))
            }
            if (Patterns.EMAIL_ADDRESS.matcher(q).matches()) {
                add(SearchResult.QuickAction("Email $q", Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$q"))))
            }
            if (!q.contains(' ') && q.contains('.') && Patterns.WEB_URL.matcher(q).matches() && !Patterns.EMAIL_ADDRESS.matcher(q).matches()) {
                val url = if (q.startsWith("http://") || q.startsWith("https://")) q else "https://$q"
                add(SearchResult.QuickAction("Open $q", Intent(Intent.ACTION_VIEW, Uri.parse(url))))
            }
        }
    }
}
