package dev.kirie.launcher.ui.drawer

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.asAndroidBitmap
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.IconColour
import dev.kirie.launcher.search.SearchElsewhere
import dev.kirie.launcher.search.SearchRank
import dev.kirie.launcher.search.SearchResult

/** The first letter an app files under in the A–Z scrubber ("#" for digits and symbols). */
internal fun indexLetter(label: String): String {
    val c = SearchRank.normalize(label).firstOrNull { !it.isWhitespace() } ?: return "#"
    return if (c.isLetter()) c.uppercase() else "#"
}

/** Each app's icon colour key (see [IconColour]), from a 12 × 12 thumbnail of its icon. */
internal fun iconColourKeys(apps: List<AppInfo>): Map<String, Float> = apps.associate { app ->
    val key = runCatching {
        val thumb = Bitmap.createScaledBitmap(app.icon.asAndroidBitmap(), 12, 12, true)
        val pixels = IntArray(144)
        thumb.getPixels(pixels, 0, 12, 0, 0, 12, 12)
        IconColour.keyOf(pixels)
    }.getOrDefault(IconColour.GREY_START)
    app.key to key
}

/** How long an app counts as new after it was installed, if it hasn't been opened from Kirie. */
internal const val NEW_APP_MILLIS = 3L * 24 * 60 * 60 * 1000

/** Keys of apps the user installed recently and hasn't opened from Kirie yet. */
internal fun newlyInstalled(apps: List<AppInfo>, launchCounts: Map<String, Int>, now: Long): Set<String> =
    apps.filter { !it.isSystemApp && now - it.installedAt in 0 until NEW_APP_MILLIS && (launchCounts[it.key] ?: 0) == 0 }
        .mapTo(HashSet()) { it.key }

/** A drawer tab: all apps, one Android app category, one of the user's own, or the work profile. */
@Immutable
internal data class DrawerTab(val title: String, val private: Boolean = false, val matches: (AppInfo) -> Boolean)

private val CATEGORY_TABS = listOf(
    ApplicationInfo.CATEGORY_GAME to "Games",
    ApplicationInfo.CATEGORY_SOCIAL to "Social",
    ApplicationInfo.CATEGORY_AUDIO to "Music",
    ApplicationInfo.CATEGORY_VIDEO to "Video",
    ApplicationInfo.CATEGORY_IMAGE to "Photos",
    ApplicationInfo.CATEGORY_NEWS to "News",
    ApplicationInfo.CATEGORY_MAPS to "Maps",
    ApplicationInfo.CATEGORY_PRODUCTIVITY to "Productivity",
)

/** The tabs to show, "All" first; empty when "All" would be the only one. */
internal fun drawerTabs(apps: List<AppInfo>, own: List<AppGroup>, categories: Boolean, private: Boolean): List<DrawerTab> =
    buildList {
        add(DrawerTab("All") { true })
        own.forEach { tab ->
            val keys = tab.apps.toSet()
            add(DrawerTab(tab.name.ifBlank { "Tab" }) { it.key in keys })
        }
        if (categories) {
            CATEGORY_TABS.forEach { (category, title) ->
                if (apps.any { it.category == category }) add(DrawerTab(title) { it.category == category })
            }
            if (apps.any { it.isWork }) add(DrawerTab("Work") { it.isWork })
        }
        if (private) add(DrawerTab("Private", private = true) { true })
    }.takeIf { it.size > 1 }.orEmpty()

/** One row or cell of the drawer's list. */
internal sealed interface Entry {
    val key: String

    /** Takes a whole row of the grid. */
    val fullWidth: Boolean get() = true

    /**
     * A sliver of space that is always first. The list keeps its first row in place when others
     * are added, so without it anything arriving above that row would land out of sight.
     */
    data object Top : Entry {
        override val key = "top-edge"
    }

    data class Header(val title: String, override val key: String = "h:$title", val letter: Boolean = false) : Entry

    data class App(val app: AppInfo, override val key: String) : Entry {
        override val fullWidth get() = false
    }

    data class Folder(val folder: AppGroup, val apps: List<AppInfo>) : Entry {
        override val key = "f:" + folder.id
        override val fullWidth get() = false
    }

    /** The suggested apps, in a card of their own. */
    data class Suggested(val apps: List<AppInfo>) : Entry {
        override val key = "suggested"
    }

    /** Recent searches, while the search field is in use but empty. */
    data class Recent(val searches: List<String>) : Entry {
        override val key = "recent"
    }

    /** The app that fits the search best. [guess] when it only fits by allowing for a typo. */
    data class TopHit(val app: AppInfo, val guess: Boolean) : Entry {
        override val key = "top-hit"
    }

    data class MoreApps(val apps: List<AppInfo>) : Entry {
        override val key = "more-apps"
    }

    data class Result(val result: SearchResult, override val key: String, val first: Boolean = true, val last: Boolean = true) : Entry

    /** No installed app matches: offer to look for one in the phone's app store. */
    data class Store(val query: String, val last: Boolean) : Entry {
        override val key = "store"
    }

    data class Web(val query: String, val first: Boolean) : Entry {
        override val key = "web"
    }

    /** Chips that carry the typed text to other apps. */
    data class Elsewhere(val query: String, val places: List<SearchElsewhere>) : Entry {
        override val key = "elsewhere"
    }

    data class Message(val title: String, val hint: String? = null) : Entry {
        override val key = "msg"
    }

    /** Apps haven't loaded yet: soft placeholder icons instead of a line of text. */
    data object Loading : Entry {
        override val key = "loading"
    }
}

/** What the sources that need a background thread found for [query]. */
internal class SlowResults(
    val query: String = "",
    val contacts: List<SearchResult.Contact> = emptyList(),
    val shortcuts: List<AppShortcut> = emptyList(),
    val events: List<SearchResult.Event> = emptyList(),
    val sources: List<Any> = emptyList(),
)

internal class WikiResults(val query: String = "", val articles: List<SearchResult.Wiki> = emptyList())

/**
 * The list while searching. Apps and everything worked out on the spot come first; the slower
 * sources are only ever added below them, so nothing jumps from under a finger.
 */
internal fun resultEntries(
    query: String,
    /** Matching apps with their [SearchRank], best first. */
    apps: List<Pair<AppInfo, Int>>,
    quick: List<SearchResult>,
    slow: SlowResults,
    wiki: List<SearchResult.Wiki>,
    /** App names by package, for the line under a shortcut. */
    appLabels: Map<String, String>,
    stillLooking: Boolean,
    /** Offer the app store, Maps and YouTube. */
    elsewhere: Boolean,
    webSearch: Boolean,
): List<Entry> = buildList {
    add(Entry.Top)
    val answers = quick.filter { it is SearchResult.Calculation || it is SearchResult.Conversion }
    answers.forEachIndexed { i, r -> add(Entry.Result(r, "calc$i")) }
    apps.firstOrNull()?.let { (app, rank) -> add(Entry.TopHit(app, guess = rank == SearchRank.TYPO)) }
    if (apps.size > 1) add(Entry.MoreApps(apps.drop(1).map { it.first }))
    addGroup("Actions", quick.filterIsInstance<SearchResult.QuickAction>()) { i, _ -> "act$i" }
    addGroup("Settings", quick.filterIsInstance<SearchResult.SettingsPage>()) { _, r -> "set:" + r.action }
    addGroup("Contacts", slow.contacts) { i, r -> "con$i:" + r.lookupUri }
    addGroup("Calendar", slow.events) { _, r -> "ev:${r.eventId}:${r.begin}" }
    addGroup("Shortcuts", slow.shortcuts.map { SearchResult.Shortcut(it, appLabels[it.packageName].orEmpty()) }) { _, r ->
        // The same app can offer the same shortcut in the personal and the work profile.
        "sc:${r.shortcut.packageName}/${r.shortcut.id}#${r.shortcut.user.hashCode()}"
    }
    addGroup("Wikipedia", wiki) { _, r -> "wiki:" + r.key }

    val store = elsewhere && apps.isEmpty() && query.length >= 2
    val places = if (elsewhere && answers.isEmpty()) SearchElsewhere.offers(query, storeRow = store) else emptyList()
    val offered = store || webSearch || places.isNotEmpty()
    // Only once every source has answered, so it doesn't flash up while contacts are on their way.
    if (size == 1 && !stillLooking) {
        add(Entry.Message("Nothing found for “$query”", if (offered) "Check the spelling, or look further below." else "Check the spelling."))
    }
    if (offered) {
        add(Entry.Header("Look further"))
        if (store) add(Entry.Store(query, last = !webSearch))
        if (webSearch) add(Entry.Web(query, first = !store))
        if (places.isNotEmpty()) add(Entry.Elsewhere(query, places))
    }
}

private fun <T : SearchResult> MutableList<Entry>.addGroup(title: String, results: List<T>, key: (Int, T) -> String) {
    if (results.isEmpty()) return
    add(Entry.Header(title))
    results.forEachIndexed { i, r -> add(Entry.Result(r, key(i, r), first = i == 0, last = i == results.lastIndex)) }
}
