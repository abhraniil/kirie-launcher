package dev.kirie.launcher.ui.drawer

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Canvas
import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.data.edit
import dev.kirie.launcher.data.moveApp
import dev.kirie.launcher.system.rememberScreenLockGate
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.home.FolderPopup
import dev.kirie.launcher.ui.home.FolderPreview
import dev.kirie.launcher.ui.home.ItemMenu
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerIconSize
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.orderForDrawer
import dev.kirie.launcher.search.AppStore
import dev.kirie.launcher.search.PlaceQuery
import dev.kirie.launcher.data.SmartSuggest
import dev.kirie.launcher.data.IconColour
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.search.Wikipedia
import dev.kirie.launcher.search.SearchResult
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Matches an app by label, ignoring case and accents ("cafe" finds "Café"). */
fun matchesQuery(app: AppInfo, query: String): Boolean {
    if (query.isBlank()) return true
    return normalize(app.label).contains(normalize(query.trim()))
}

private fun normalize(s: String): String =
    java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()

/** The first letter an app files under in the A–Z scrubber ("#" for digits and symbols). */
internal fun indexLetter(label: String): String {
    val c = normalize(label).firstOrNull { !it.isWhitespace() } ?: return "#"
    return if (c.isLetter()) c.uppercase() else "#"
}

/** Each app's icon colour key (see [IconColour]), from a 12 × 12 thumbnail of its icon. */
private fun iconColourKeys(apps: List<AppInfo>): Map<String, Float> = apps.associate { app ->
    val key = runCatching {
        val thumb = android.graphics.Bitmap.createScaledBitmap(app.icon.asAndroidBitmap(), 12, 12, true)
        val pixels = IntArray(144)
        thumb.getPixels(pixels, 0, 12, 0, 0, 12, 12)
        IconColour.keyOf(pixels)
    }.getOrDefault(IconColour.GREY_START)
    app.key to key
}

/** A drawer tab: all apps, one Android app category, or the work profile. */
@Immutable
private data class DrawerTab(val title: String, val private: Boolean = false, val matches: (AppInfo) -> Boolean)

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

/** One row or cell of the drawer's list. */
private sealed interface Entry {
    val key: String
    val fullWidth: Boolean

    data class Header(val title: String, override val key: String = "h:$title") : Entry {
        override val fullWidth = true
    }

    data class App(val app: AppInfo, override val key: String) : Entry {
        override val fullWidth = false
    }

    data class Folder(val folder: AppGroup, val apps: List<AppInfo>) : Entry {
        override val key = "f:" + folder.id
        override val fullWidth = false
    }

    data class Result(val result: SearchResult, override val key: String) : Entry {
        override val fullWidth = true
    }

    data class Web(val query: String) : Entry {
        override val key = "web"
        override val fullWidth = true
    }

    /** No installed app matches: offer to look for one in the phone's app store. */
    data class Store(val query: String) : Entry {
        override val key = "store"
        override val fullWidth = true
    }

    data class Message(val text: String) : Entry {
        override val key = "msg"
        override val fullWidth = true
    }

    /** Apps haven't loaded yet: soft placeholder icons instead of a line of text. */
    data object Loading : Entry {
        override val key = "loading"
        override val fullWidth = true
    }
}

/** Search sources that need a background thread (contacts, shortcuts). */
private class SlowResults(
    val contacts: List<SearchResult.Contact> = emptyList(),
    val shortcuts: List<AppShortcut> = emptyList(),
    val events: List<SearchResult.Event> = emptyList(),
)

/**
 * Every app on a paper sheet, in the order and style chosen in settings, with pinned apps
 * first, optional category tabs and an A–Z scrubber. Typing searches apps, and also
 * contacts, settings pages, app shortcuts, sums, unit conversions and the web. Pull down at
 * the top of the list (or press Back/Home) to close.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDrawer(
    /** False while the drawer is kept ready but hidden (see LauncherRoot). */
    shown: Boolean,
    apps: List<AppInfo>,
    query: String,
    onQueryChange: (String) -> Unit,
    settings: LauncherSettings,
    launchCounts: Map<String, Int>,
    lastUsed: Map<String, Long>,
    /** App key → opens per hour of the day, for the "For now" suggestions. */
    hourlyUse: Map<String, List<Int>> = emptyMap(),
    history: List<String>,
    /** Put the cursor in the search field and raise the keyboard when the drawer opens. */
    focusSearch: Boolean,
    drag: DragController,
    /** Offer "Search <engine> for …" under the results (always when opened from the home search bar). */
    webSearch: Boolean = settings.webSearchFallback,
    onOpenApp: (AppInfo, Rect) -> Unit,
    menuFor: (AppInfo) -> List<IconMenuAction>,
    searchShortcuts: (String) -> List<AppShortcut>,
    onOpenShortcut: (AppShortcut) -> Unit,
    /** A search led somewhere: remember it in the history. */
    onSearchUsed: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDragStarted: () -> Unit,
    onClose: () -> Unit,
    /** Saves a change to the drawer's own settings (folders). */
    onSettingsChange: ((LauncherSettings) -> LauncherSettings) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val scope = rememberCoroutineScope()
    val visible = remember(apps, settings.hiddenApps) { apps.filter { it.key !in settings.hiddenApps } }
    // Hidden apps, for the Private tab (only listed when that tab is on and unlocked).
    val hiddenApps = remember(apps, settings.hiddenApps, settings.privateTab) {
        if (!settings.privateTab) emptyList() else apps.filter { it.key in settings.hiddenApps }
    }
    var privateUnlocked by remember { mutableStateOf(false) }
    val screenLock = rememberScreenLockGate()
    // Icon colours are worked out off the main thread, only while the Colour order is chosen.
    val colourKeys by produceState(emptyMap<String, Float>(), visible, settings.drawerSort) {
        if (settings.drawerSort == DrawerSort.COLOUR) value = withContext(Dispatchers.Default) { iconColourKeys(visible) }
    }
    val ordered = remember(visible, settings.drawerSort, launchCounts, lastUsed, colourKeys) {
        orderForDrawer(visible, settings.drawerSort, { it.key }, { it.installedAt }, launchCounts, lastUsed, colourKeys)
    }
    val orderedHidden = remember(hiddenApps, settings.drawerSort, launchCounts, lastUsed) {
        orderForDrawer(hiddenApps, settings.drawerSort, { it.key }, { it.installedAt }, launchCounts, lastUsed)
    }
    val tabs = remember(visible, settings.drawerCategories, settings.drawerTabs, hiddenApps.isEmpty()) {
        buildList {
            add(DrawerTab("All") { true })
            settings.drawerTabs.forEach { tab ->
                val keys = tab.apps.toSet()
                add(DrawerTab(tab.name.ifBlank { "Tab" }) { it.key in keys })
            }
            if (settings.drawerCategories) {
                CATEGORY_TABS.forEach { (cat, title) ->
                    if (visible.any { it.category == cat }) add(DrawerTab(title) { it.category == cat })
                }
                if (visible.any { it.isWork }) add(DrawerTab("Work") { it.isWork })
            }
            if (hiddenApps.isNotEmpty()) add(DrawerTab("Private", private = true) { true })
        }.takeIf { it.size > 1 }.orEmpty()
    }
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    val tab = tabs.getOrNull(tabIndex)?.takeIf { !it.private || privateUnlocked }
    val searching = query.isNotBlank()
    val onPrivateTab = tab?.private == true && !searching

    val onAllTab = tab == null || tabIndex == 0
    // Drawer folders show on the All tab; their apps leave the main list there (search still finds them).
    val folders = remember(visible, settings.drawerFolders) {
        val byKey = visible.associateBy { it.key }
        settings.drawerFolders.map { Entry.Folder(it, it.apps.mapNotNull { k -> byKey[k] }) }.filter { it.apps.isNotEmpty() }
    }
    val inFolders = remember(folders) { folders.flatMap { f -> f.apps.map { it.key } }.toSet() }
    val filtered = remember(ordered, orderedHidden, query, tab, inFolders, onPrivateTab) {
        if (onPrivateTab) return@remember orderedHidden
        ordered.filter {
            matchesQuery(it, query) && (searching || tab == null || tab.matches(it)) &&
                (searching || !(tab == null || tabIndex == 0) || it.key !in inFolders)
        }
    }
    // The hour is read each time the drawer opens, so "For now" follows the clock.
    val hour = remember(shown) { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val suggested = remember(visible, settings.drawerSuggested, settings.drawerColumns, launchCounts, lastUsed, hourlyUse, hour) {
        when (settings.drawerSuggested) {
            SuggestedApps.FOR_NOW -> SmartSuggest.rank(visible, { it.key }, hourlyUse, launchCounts, lastUsed, hour, System.currentTimeMillis(), settings.drawerColumns)
            SuggestedApps.OFF -> emptyList()
            SuggestedApps.MOST_USED -> visible.filter { (launchCounts[it.key] ?: 0) > 0 }.sortedByDescending { launchCounts[it.key] ?: 0 }
            SuggestedApps.RECENT -> visible.filter { (lastUsed[it.key] ?: 0L) > 0L }.sortedByDescending { lastUsed[it.key] ?: 0L }
        }.take(settings.drawerColumns)
    }
    val paged = settings.drawerStyle == DrawerStyle.PAGED && !searching
    // Letter headers suit one-app rows; in a grid each letter would start a new, gappy row.
    val letterHeaders = settings.drawerLetterHeaders && settings.drawerSort == DrawerSort.A_TO_Z && settings.drawerStyle == DrawerStyle.LIST && !searching
    val pinned = remember(visible, settings.pinnedApps) {
        val byKey = visible.associateBy { it.key }
        settings.pinnedApps.mapNotNull { byKey[it] }
    }

    // Fast sources run on every keystroke; contacts and shortcuts after a short pause.
    val quick = remember(query, settings) {
        if (!searching) emptyList() else buildList {
            if (settings.searchCalculator) {
                SearchProviders.calculate(query)?.let(::add)
                SearchProviders.convert(query)?.let(::add)
            }
            if (settings.searchQuickActions) addAll(SearchProviders.quickActions(query))
            if (settings.searchQuickActions) addAll(PlaceQuery.actions(query))
            if (settings.searchSettings) addAll(SearchProviders.settings(context, query))
        }
    }
    val slow by produceState(SlowResults(), query, settings.searchContacts, settings.searchShortcuts, settings.searchCalendar) {
        if (!searching) {
            value = SlowResults()
            return@produceState
        }
        delay(150)
        value = withContext(Dispatchers.IO) {
            SlowResults(
                contacts = if (settings.searchContacts) SearchProviders.contacts(context, query) else emptyList(),
                shortcuts = if (settings.searchShortcuts) searchShortcuts(query) else emptyList(),
                events = if (settings.searchCalendar) SearchProviders.events(context, query) else emptyList(),
            )
        }
    }

    // Wikipedia waits a little longer than the on-phone sources: it's a network call per pause.
    val wiki by produceState(emptyList<SearchResult.Wiki>(), query, settings.searchWikipedia) {
        val q = query.trim()
        if (!settings.searchWikipedia || q.length < 3 || SearchProviders.calculate(q) != null) {
            value = emptyList()
            return@produceState
        }
        delay(400)
        value = withContext(Dispatchers.IO) {
            try {
                Wikipedia.search(q)
            } catch (e: java.io.IOException) {
                emptyList()
            } catch (e: org.json.JSONException) {
                emptyList()
            }
        }
    }

    val entries: List<Entry> = remember(filtered, pinned, searching, quick, slow, wiki, query, webSearch, tab, visible.isEmpty(), folders, suggested, paged, letterHeaders) {
        buildList {
            if (!searching && onAllTab && !paged) {
                if (suggested.isNotEmpty()) {
                    add(Entry.Header("Suggested"))
                    suggested.forEach { add(Entry.App(it, "s:" + it.key)) }
                }
                if (pinned.isNotEmpty()) {
                    add(Entry.Header("Pinned"))
                    pinned.forEach { add(Entry.App(it, "p:" + it.key)) }
                }
                if (suggested.isNotEmpty() || pinned.isNotEmpty()) add(Entry.Header("All apps"))
            }
            if (!searching && onAllTab) {
                if (paged) pinned.forEach { add(Entry.App(it, "p:" + it.key)) }
                addAll(folders)
            }
            if (letterHeaders && !searching) {
                var last = ""
                filtered.forEach { app ->
                    val letter = indexLetter(app.label)
                    if (letter != last) {
                        add(Entry.Header(letter, "l:$letter"))
                        last = letter
                    }
                    add(Entry.App(app, app.key))
                }
            } else {
                filtered.forEach { add(Entry.App(it, it.key)) }
            }
            if (searching) {
                val calc = quick.filter { it is SearchResult.Calculation || it is SearchResult.Conversion }
                if (calc.isNotEmpty()) calc.forEachIndexed { i, r -> add(Entry.Result(r, "calc$i")) }
                val actions = quick.filterIsInstance<SearchResult.QuickAction>()
                if (actions.isNotEmpty()) {
                    add(Entry.Header("Actions"))
                    actions.forEachIndexed { i, r -> add(Entry.Result(r, "act$i")) }
                }
                if (slow.contacts.isNotEmpty()) {
                    add(Entry.Header("Contacts"))
                    slow.contacts.forEachIndexed { i, r -> add(Entry.Result(r, "con$i:" + r.lookupUri)) }
                }
                if (slow.events.isNotEmpty()) {
                    add(Entry.Header("Calendar"))
                    slow.events.forEach { add(Entry.Result(it, "ev:${it.eventId}:${it.begin}")) }
                }
                if (slow.shortcuts.isNotEmpty()) {
                    add(Entry.Header("Shortcuts"))
                    val labels = visible.associate { it.packageName to it.label }
                    slow.shortcuts.forEach { sc ->
                        add(Entry.Result(SearchResult.Shortcut(sc, labels[sc.packageName] ?: ""), "sc:${sc.packageName}/${sc.id}"))
                    }
                }
                val pages = quick.filterIsInstance<SearchResult.SettingsPage>()
                if (pages.isNotEmpty()) {
                    add(Entry.Header("Settings"))
                    pages.forEach { add(Entry.Result(it, "set:" + it.action)) }
                }
                if (wiki.isNotEmpty()) {
                    add(Entry.Header("Wikipedia"))
                    wiki.forEach { add(Entry.Result(it, "wiki:" + it.key)) }
                }
                if (filtered.isEmpty() && quick.isEmpty() && slow.contacts.isEmpty() && slow.shortcuts.isEmpty() && slow.events.isEmpty() && wiki.isEmpty()) {
                    add(Entry.Message("Nothing matches “${query.trim()}”"))
                }
                if (filtered.isEmpty() && settings.searchQuickActions && query.trim().length >= 2) add(Entry.Store(query.trim()))
                if (webSearch) add(Entry.Web(query.trim()))
            } else if (filtered.isEmpty()) {
                add(if (visible.isEmpty()) Entry.Loading else Entry.Message("No apps here"))
            }
        }
    }

    val searchFocus = remember { FocusRequester() }
    var searchFocused by remember { mutableStateOf(false) }
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            // Let the sheet attach before asking for focus.
            delay(80)
            searchFocus.requestFocus()
        }
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(tabIndex, query.isBlank()) { gridState.scrollToItem(0) }
    // The drawer stays composed while hidden: put it back the way a fresh one would open.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(shown) {
        if (!shown) {
            focusManager.clearFocus(force = true)
            // Private apps lock again every time the drawer closes.
            privateUnlocked = false
            tabIndex = 0
            gridState.scrollToItem(0)
        }
    }
    // The grid keeps its first row in place, so a Suggested row that turns up while the drawer is
    // hidden would sit above the top and be missed the next time it opens.
    LaunchedEffect(suggested.isEmpty()) { if (!shown) gridState.scrollToItem(0) }
    val closeDistance = with(LocalDensity.current) { 96.dp.toPx() }
    val currentOnClose = rememberUpdatedState(onClose)
    // Scrolling the list puts the keyboard away, as other launchers do: it hides most of the
    // list, and a pull-down meant for the list would otherwise close the whole drawer with it.
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = rememberUpdatedState(WindowInsets.isImeVisible)
    val hideKeyboard = rememberUpdatedState {
        keyboard?.hide()
        focusManager.clearFocus()
    }
    /** Hides the keyboard if it is up; true when it did, so the gesture does nothing else. */
    fun hideKeyboardForScroll(): Boolean {
        if (!imeVisible.value) return false
        hideKeyboard.value()
        return true
    }

    // Closes the drawer when the list is already at the top and the user keeps pulling down.
    val pullToClose = remember(closeDistance) {
        object : NestedScrollConnection {
            var pulled = 0f
            // The current drag put the keyboard away: it scrolls the list but can't close the drawer.
            var keyboardGesture = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f && hideKeyboardForScroll()) {
                    keyboardGesture = true
                    pulled = 0f
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (keyboardGesture) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > closeDistance) {
                        pulled = 0f
                        currentOnClose.value()
                    }
                } else if (available.y < 0f || consumed.y != 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                keyboardGesture = false
                return Velocity.Zero
            }
        }
    }

    fun used() {
        if (searching && settings.searchHistory) onSearchUsed(query)
    }

    fun openResult(result: SearchResult) {
        when (result) {
            is SearchResult.Calculation -> copy(context, result.answer)
            is SearchResult.Conversion -> copy(context, result.answer)
            is SearchResult.Contact -> SystemActions.startIntent(context, Intent(Intent.ACTION_VIEW, result.lookupUri), "No contacts app found")
            is SearchResult.SettingsPage -> SystemActions.startIntent(context, Intent(result.action), "Can't open that setting")
            is SearchResult.Shortcut -> onOpenShortcut(result.shortcut)
            is SearchResult.QuickAction -> SystemActions.startIntent(context, result.intent)
            is SearchResult.Event -> SystemActions.startIntent(
                context,
                Intent(Intent.ACTION_VIEW, android.content.ContentUris.withAppendedId(android.provider.CalendarContract.Events.CONTENT_URI, result.eventId))
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, result.begin)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, result.end),
                "No calendar app found",
            )
            is SearchResult.Wiki -> SystemActions.startIntent(context, Intent(Intent.ACTION_VIEW, android.net.Uri.parse(Wikipedia.articleUrl(result.lang, result.key))), "No browser found")
        }
        used()
        if (result !is SearchResult.Calculation && result !is SearchResult.Conversion) onClose()
    }

    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    // An app dragged out of a drawer folder: the folder card stays composed (hidden) until the
    // drag ends, or the drag gesture that started inside it would be cancelled.
    var folderHiddenForDrag by remember { mutableStateOf(false) }
    LaunchedEffect(drag.isDragging) {
        if (!drag.isDragging && folderHiddenForDrag) {
            folderHiddenForDrag = false
            openFolderId = null
        }
    }
    var folderChoiceFor by remember { mutableStateOf<AppInfo?>(null) }
    LaunchedEffect(shown) { if (!shown && !folderHiddenForDrag) openFolderId = null }
    fun folderActions(app: AppInfo, inFolder: Boolean): List<IconMenuAction> = when {
        inFolder -> listOf(IconMenuAction("Remove from folder") {
            onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.map { it.copy(apps = it.apps - app.key) }) }
        })
        else -> listOf(IconMenuAction("Add to folder…") { folderChoiceFor = app })
    }

    val cardStyle = settings.drawerBackground
    val strength = settings.drawerOpacity / 100f
    // Ink and Clear are dark surfaces: give them the dark palette even in light mode.
    KirieTheme(settings.accent, forceDark = cardStyle == DrawerBackground.INK || cardStyle == DrawerBackground.CLEAR) {
    DrawerCard(
        style = cardStyle,
        strength = strength,
        corner = settings.drawerCorners.dp.dp,
        tint = drawerTintColor(settings.drawerTint),
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            val searchField = @Composable {
                SearchPill(
                    query = query,
                    onQueryChange = onQueryChange,
                    focused = searchFocused,
                    onClearQuery = { onQueryChange("") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val firstApp = filtered.firstOrNull()
                        val firstResult = entries.firstNotNullOfOrNull { (it as? Entry.Result)?.result?.takeIf { r -> r !is SearchResult.Wiki } }
                        when {
                            firstApp != null -> {
                                used()
                                onOpenApp(firstApp, Rect.Zero)
                            }
                            firstResult != null -> openResult(firstResult)
                            searching && webSearch -> {
                                used()
                                SystemActions.webSearch(context, query, settings.webEngine)
                            }
                        }
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .focusRequester(searchFocus)
                        .onFocusChanged { searchFocused = it.isFocused },
                )
            }

            // A hidden search bar still appears while searching (e.g. from the home bar).
            val showTopField = settings.searchBarPosition == SearchBarPosition.TOP ||
                (settings.searchBarPosition == SearchBarPosition.HIDDEN && (searching || focusSearch))
            if (showTopField) searchField()

            if (!searching && searchFocused && settings.searchHistory && history.isNotEmpty()) {
                HistoryChips(history, onPick = onQueryChange, onClear = onClearHistory)
            }
            if (!searching && tabs.size > 1) {
                CategoryTabs(tabs.map { it.title }, tabIndex.coerceAtMost(tabs.lastIndex), privateIndex = tabs.indexOfFirst { it.private }, privateLocked = !privateUnlocked) { i ->
                    if (tabs[i].private && !privateUnlocked && settings.privateLock) {
                        screenLock.confirm("Open private apps") {
                            privateUnlocked = true
                            tabIndex = i
                        }
                    } else {
                        if (tabs[i].private) privateUnlocked = true
                        tabIndex = i
                    }
                }
            }

            val list = settings.drawerStyle == DrawerStyle.LIST
            val onClear = cardStyle == DrawerBackground.CLEAR
            val newApps = remember(visible, launchCounts, settings.drawerNewDot) {
                if (!settings.drawerNewDot) emptySet() else newlyInstalled(visible, launchCounts, System.currentTimeMillis())
            }
            val appCell: @Composable (AppInfo, Modifier, Boolean) -> Unit = { app, cellModifier, inFolder ->
                AppIcon(
                    app = app,
                    iconSize = if (list) 40.dp else drawerIconDp(settings),
                    showLabel = list || settings.drawerLabels,
                    onWallpaper = onClear,
                    drag = drag,
                    dragSource = DragSource.Drawer,
                    onOpen = {
                        used()
                        openFolderId = null
                        onOpenApp(app, it)
                    },
                    menuActions = menuFor(app) + folderActions(app, inFolder),
                    onDragStarted = {
                        openFolderId = null
                        onDragStarted()
                    },
                    labelSize = settings.labelSize.sp.sp,
                    inRow = list,
                    draggable = !settings.lockLayout,
                    isNew = app.key in newApps,
                    modifier = cellModifier.padding(vertical = if (list) 2.dp else settings.drawerSpacing.dp.dp),
                )
            }
            val folderCell: @Composable (Entry.Folder, Modifier) -> Unit = { entry, cellModifier ->
                DrawerFolderIcon(
                    entry.folder,
                    entry.apps,
                    iconSize = if (list) 40.dp else drawerIconDp(settings),
                    showLabel = list || settings.drawerLabels,
                    inRow = list,
                    onWallpaper = onClear,
                    labelSize = settings.labelSize.sp.sp,
                    onOpen = { openFolderId = entry.folder.id },
                    menuActions = listOf(
                        IconMenuAction("Open") { openFolderId = entry.folder.id },
                        IconMenuAction("Delete folder") {
                            onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.filter { it.id != entry.folder.id }) }
                        },
                    ),
                    modifier = cellModifier.padding(vertical = if (list) 2.dp else settings.drawerSpacing.dp.dp),
                )
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (paged) {
                    PagedApps(
                        entries = entries,
                        suggested = if (onAllTab) suggested else emptyList(),
                        columns = settings.drawerColumns,
                        settings = settings,
                        shown = shown,
                        appCell = { app, m -> appCell(app, m, false) },
                        folderCell = folderCell,
                        onPullDown = { currentOnClose.value() },
                        onDragStart = ::hideKeyboardForScroll,
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (list) 1 else settings.drawerColumns),
                        state = gridState,
                        contentPadding = PaddingValues(start = 8.dp, end = if (showScrubber(settings, searching)) 22.dp else 8.dp, bottom = 16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(pullToClose),
                    ) {
                        items(entries, key = { it.key }, span = { GridItemSpan(if (it.fullWidth) maxLineSpan else 1) }) { entry ->
                            when (entry) {
                                is Entry.Header -> if (entry.key.startsWith("l:")) LetterLabel(entry.title) else SectionLabel(entry.title)
                                Entry.Loading -> LoadingSkeleton(if (list) 1 else settings.drawerColumns, if (list) 40.dp else drawerIconDp(settings), list)
                                is Entry.Message -> Text(
                                    entry.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                                )
                                is Entry.Web -> ResultRow(
                                    glyph = GlyphSearch,
                                    title = "Search ${if (settings.webEngine.url == null) "the web" else settings.webEngine.label} for “${entry.query}”",
                                    subtitle = null,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        used()
                                        SystemActions.webSearch(context, entry.query, settings.webEngine)
                                        onClose()
                                    },
                                )
                                is Entry.Store -> {
                                    val store = remember(entry.query) { AppStore.find(context, entry.query) }
                                    ResultRow(
                                        glyph = GlyphBag,
                                        title = "Find apps for “${entry.query}”",
                                        subtitle = store.label,
                                        modifier = Modifier.animateItem(),
                                        onClick = {
                                            used()
                                            SystemActions.startIntent(context, store.intent)
                                            onClose()
                                        },
                                    )
                                }
                                is Entry.Result -> SearchResultRow(entry.result, query, Modifier.animateItem(), onClick = { openResult(entry.result) })
                                is Entry.App -> appCell(entry.app, Modifier, false)
                                is Entry.Folder -> folderCell(entry, Modifier)
                            }
                        }
                    }
                    if (showScrubber(settings, searching)) {
                        val letters = remember(entries) {
                            entries.mapIndexedNotNull { i, e ->
                                when {
                                    e is Entry.Header && e.key.startsWith("l:") -> e.title to i
                                    e is Entry.App && !e.key.startsWith("p:") && !e.key.startsWith("s:") -> indexLetter(e.app.label) to i
                                    else -> null
                                }
                            }.distinctBy { it.first }
                        }
                        if (letters.size > 3) {
                            Scrubber(
                                letters = letters.map { it.first },
                                onLetter = { i -> scope.launch { gridState.scrollToItem(letters[i].second) } },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                }
            }

            if (settings.searchBarPosition == SearchBarPosition.BOTTOM) searchField()
        }

        // An open drawer folder, over the drawer.
        val openFolder = openFolderId?.let { id -> folders.firstOrNull { it.folder.id == id } }
        if (openFolder != null) {
            BackHandler(enabled = !folderHiddenForDrag) { openFolderId = null }
            // Grow in like the home folders do, instead of popping in.
            val appear = remember(openFolder.folder.id) { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(openFolder.folder.id) { appear.animateTo(1f, androidx.compose.animation.core.tween(200)) }
            FolderPopup(
                folderId = openFolder.folder.id,
                folderName = openFolder.folder.name,
                apps = openFolder.apps,
                dragSource = DragSource.Drawer,
                settings = settings,
                drag = drag,
                onOpenApp = { app, bounds ->
                    used()
                    openFolderId = null
                    onOpenApp(app, bounds)
                },
                menuFor = { app -> menuFor(app) + folderActions(app, true) },
                onRename = { name ->
                    onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.edit(openFolder.folder.id) { it.copy(name = name.trim()) }) }
                },
                onDragStarted = {
                    folderHiddenForDrag = true
                    onDragStarted()
                },
                onDismiss = { openFolderId = null },
                modifier = Modifier.graphicsLayer {
                    alpha = if (folderHiddenForDrag) 0f else appear.value
                    val scale = 0.94f + 0.06f * appear.value
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
    }
    folderChoiceFor?.let { app ->
        FolderChoiceDialog(
            app = app,
            folders = settings.drawerFolders,
            onPick = { id -> onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.moveApp(app.key, id)) } },
            onNew = { name ->
                onSettingsChange { s ->
                    val created = AppGroup(AppGroup.newId(), name.trim().ifBlank { "Folder" }, emptyList())
                    s.copy(drawerFolders = (s.drawerFolders + created).moveApp(app.key, created.id))
                }
            },
            onDismiss = { folderChoiceFor = null },
        )
    }
    }
}

/**
 * The drawer's background in the chosen [style]: a two-layer paper sheet (solid, glass or
 * sumi ink), or for CLEAR no sheet at all, only the wallpaper dimmed by [strength].
 */
@Composable
private fun DrawerCard(
    style: DrawerBackground,
    strength: Float,
    corner: androidx.compose.ui.unit.Dp,
    tint: Color?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(topStart = corner, topEnd = corner)
    // The tint is a wash over the card, under the apps; on Clear it colours the dim instead.
    val tinted: @Composable () -> Unit = {
        if (tint == null) content()
        else Box(Modifier.fillMaxSize().background(tint.copy(alpha = if (style == DrawerBackground.CLEAR) 0.28f else 0.16f))) { content() }
    }
    when (style) {
        DrawerBackground.CLEAR -> Box(
            modifier.background(Color.Black.copy(alpha = 0.15f + 0.6f * strength)),
        ) { tinted() }
        DrawerBackground.PAPER -> PaperSheet(modifier.padding(top = 12.dp), shape = shape) { tinted() }
        // Below about 0.3 the sheet stops reading as paper; keep a floor so labels stay legible.
        DrawerBackground.TRANSLUCENT, DrawerBackground.INK ->
            PaperSheet(modifier.padding(top = 12.dp), shape = shape, opacity = strength.coerceAtLeast(0.1f)) { tinted() }
    }
}

/** The colour washed over the drawer card, or null for none. */
@Composable
private fun drawerTintColor(tint: DrawerTint): Color? = when (tint) {
    DrawerTint.NONE -> null
    DrawerTint.ACCENT -> KirieTheme.colors.accent
    else -> Color(tint.color)
}

/** A big Mincho letter above the apps that start with it. */
@Composable
private fun LetterLabel(letter: String) {
    val colors = KirieTheme.colors
    Text(
        letter,
        style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = colors.accent),
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp),
    )
}

/** A drawer folder: the 2 × 2 preview of its apps and its name. Tap opens it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerFolderIcon(
    folder: AppGroup,
    apps: List<AppInfo>,
    iconSize: androidx.compose.ui.unit.Dp,
    showLabel: Boolean,
    inRow: Boolean,
    onWallpaper: Boolean,
    labelSize: androidx.compose.ui.unit.TextUnit,
    onOpen: () -> Unit,
    menuActions: List<IconMenuAction>,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val name = folder.name.ifBlank { "Folder" }
    val style = LocalIconStyle.current
    val labelColor = if (onWallpaper) style.labelColor else MaterialTheme.colorScheme.onSurface
    Box(modifier) {
        val gestures = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClickLabel = "Open folder",
                onClick = onOpen,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
            )
            .semantics { contentDescription = "Folder $name, ${apps.size} apps" }
        if (inRow) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = gestures.padding(horizontal = 12.dp, vertical = 6.dp)) {
                FolderPreview(apps, iconSize, onWallpaper)
                Spacer(Modifier.width(16.dp))
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = labelColor, style = TextStyle(fontSize = labelSize * 1.25f, fontFamily = style.labelFont), modifier = Modifier.weight(1f))
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = gestures.padding(vertical = 4.dp)) {
                FolderPreview(apps, iconSize, onWallpaper)
                if (showLabel) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = labelColor,
                        style = TextStyle(fontSize = labelSize, fontFamily = style.labelFont),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    )
                }
            }
        }
        ItemMenu(name, menuOpen, menuActions) { menuOpen = false }
    }
}

/**
 * The paged drawer: apps in pages of whole rows, swiped sideways, with dots under them and an
 * optional row of suggestions above. Pull down to close.
 */
@Composable
private fun PagedApps(
    entries: List<Entry>,
    suggested: List<AppInfo>,
    columns: Int,
    settings: LauncherSettings,
    shown: Boolean,
    appCell: @Composable (AppInfo, Modifier) -> Unit,
    folderCell: @Composable (Entry.Folder, Modifier) -> Unit,
    onPullDown: () -> Unit,
    onDragStart: () -> Boolean,
) {
    val colors = KirieTheme.colors
    val cells = remember(entries) { entries.filter { it is Entry.App || it is Entry.Folder } }
    val message = entries.firstOrNull { it is Entry.Message } as? Entry.Message
    val closeDistance = with(LocalDensity.current) { 96.dp.toPx() }
    val currentPullDown by rememberUpdatedState(onPullDown)
    val currentDragStart by rememberUpdatedState(onDragStart)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(closeDistance) {
                var pulled = 0f
                detectVerticalDragGestures(
                    // A drag that puts the keyboard away doesn't also close the drawer.
                    onDragStart = { pulled = if (currentDragStart()) Float.NEGATIVE_INFINITY else 0f },
                    onVerticalDrag = { _, dy ->
                        pulled += dy
                        if (pulled > closeDistance) {
                            pulled = Float.NEGATIVE_INFINITY
                            currentPullDown()
                        }
                    },
                )
            },
    ) {
        if (entries.any { it is Entry.Loading }) {
            LoadingSkeleton(settings.drawerColumns, drawerIconDp(settings), list = false)
        } else if (message != null) {
            Text(message.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val labelDp = if (settings.drawerLabels) (settings.labelSize.sp * 1.4f + 4).dp else 0.dp
            val cellHeight = drawerIconDp(settings) + labelDp + 8.dp + settings.drawerSpacing.dp.dp * 2
            val rows = ((maxHeight - 28.dp) / cellHeight).toInt().coerceAtLeast(2)
            // Suggestions take the top row of the first page only.
            val firstRows = if (suggested.isNotEmpty()) rows - 1 else rows
            val pages = remember(cells, rows, columns, firstRows) {
                val first = cells.take(firstRows * columns)
                (listOf(first) + cells.drop(firstRows * columns).chunked(rows * columns)).filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }
            }
            val state = rememberPagerState { pages.size }
            LaunchedEffect(shown) { if (!shown) state.scrollToPage(0) }
            Column(Modifier.fillMaxSize()) {
                HorizontalPager(state = state, modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { p ->
                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                        if (p == 0 && suggested.isNotEmpty()) {
                            Row(Modifier.height(cellHeight), verticalAlignment = Alignment.CenterVertically) {
                                suggested.forEach { appCell(it, Modifier.weight(1f)) }
                                repeat(columns - suggested.size) { Spacer(Modifier.weight(1f)) }
                            }
                            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(colors.line))
                        }
                        pages.getOrElse(p) { emptyList() }.chunked(columns).forEach { row ->
                            Row(Modifier.height(cellHeight), verticalAlignment = Alignment.CenterVertically) {
                                row.forEach { entry ->
                                    when (entry) {
                                        is Entry.App -> appCell(entry.app, Modifier.weight(1f))
                                        is Entry.Folder -> folderCell(entry, Modifier.weight(1f))
                                        else -> Spacer(Modifier.weight(1f))
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                ) {
                    if (pages.size > 1) {
                        val current = state.currentPage
                        repeat(pages.size) { i ->
                            Box(
                                Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (i == current) 7.dp else 5.dp)
                                    .background(if (i == current) colors.accent else colors.muted.copy(alpha = 0.5f), CircleShape),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "Add to folder": the drawer's folders, or a new one with a typed name. */
@Composable
private fun FolderChoiceDialog(
    app: AppInfo,
    folders: List<AppGroup>,
    onPick: (String) -> Unit,
    onNew: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    var name by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 22.dp, end = 14.dp, top = 22.dp, bottom = 10.dp)) {
                Text("Add to folder", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink))
                Text(
                    "${app.label} moves out of the main list into the folder.",
                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, lineHeight = 18.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp, end = 8.dp),
                )
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    folders.forEach { folder ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onPick(folder.id)
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                        ) {
                            Text(
                                folder.name.ifBlank { "Folder" },
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink),
                            )
                            Text("${folder.apps.size}", style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(30) },
                        singleLine = true,
                        placeholder = { Text("New folder name") },
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            onNew(name)
                            onDismiss()
                        }),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        onNew(name)
                        onDismiss()
                    }) { Text("Create") }
                }
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            }
        }
    }
}

private fun drawerIconDp(settings: LauncherSettings) =
    (if (settings.drawerIconSize == DrawerIconSize.SAME) settings.iconSizeDp else settings.drawerIconSize.dp).dp

private fun showScrubber(settings: LauncherSettings, searching: Boolean) =
    settings.drawerScrubber && settings.drawerSort == DrawerSort.A_TO_Z && !searching

private fun copy(context: android.content.Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Kirie", text))
    Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
}

@Composable
private fun SectionLabel(title: String) {
    val colors = KirieTheme.colors
    Text(
        title.uppercase(),
        style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.6.sp, color = colors.muted),
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun SearchResultRow(result: SearchResult, query: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    when (result) {
        is SearchResult.Calculation -> BigAnswer(result.expression, result.answer, modifier, onClick)
        is SearchResult.Conversion -> BigAnswer(result.from, result.answer, modifier, onClick)
        is SearchResult.Contact -> ResultRow(
            glyph = null,
            monogram = result.name,
            title = result.name,
            subtitle = result.number,
            highlight = query,
            modifier = modifier,
            onClick = onClick,
            trailing = result.number?.let { number ->
                {
                    RoundAction("Call ${result.name}", GlyphPhone) {
                        SystemActions.startIntent(context, Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + android.net.Uri.encode(number))))
                    }
                }
            },
        )
        is SearchResult.SettingsPage -> ResultRow(GlyphCog, result.label, "Android settings", onClick, highlight = query, modifier = modifier)
        is SearchResult.Shortcut -> ResultRow(GlyphOpen, result.shortcut.label, result.appLabel, onClick, icon = result.shortcut.icon, highlight = query, modifier = modifier)
        is SearchResult.Event -> ResultRow(
            GlyphCalendar,
            result.title,
            remember(result) { eventWhen(context, result) },
            onClick,
            highlight = query,
            modifier = modifier,
        )
        is SearchResult.Wiki -> ResultRow(GlyphWiki, result.title, result.description.ifBlank { "Wikipedia" }, onClick, highlight = query, modifier = modifier)
        is SearchResult.QuickAction -> ResultRow(
            glyph = when {
                result.intent.action == android.provider.AlarmClock.ACTION_SET_TIMER -> GlyphTimer
                result.intent.action == android.provider.AlarmClock.ACTION_SET_ALARM -> GlyphAlarm
                result.intent.data?.scheme == "tel" -> GlyphPhone
                result.intent.data?.scheme == "smsto" -> GlyphMessage
                result.intent.data?.scheme == "mailto" -> GlyphMail
                result.intent.data?.scheme == "geo" || result.intent.data?.path?.startsWith("/maps") == true -> GlyphPin
                else -> GlyphOpen
            },
            title = result.label,
            subtitle = null,
            onClick = onClick,
            modifier = modifier,
        )
    }
}

/** A calculator or converter answer: the question small, the answer big in Mincho. Tap copies. */
@Composable
private fun BigAnswer(question: String, answer: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.accent.copy(alpha = 0.08f))
            .border(1.dp, colors.accent.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
            .clickable(onClickLabel = "Copy answer", onClick = onClick)
            .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(question, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted))
            Text(
                "= $answer",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, color = colors.ink),
            )
        }
        // A small copy chip instead of a line of text: the whole card copies, this says so.
        Text(
            "Copy",
            style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = colors.accent),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(colors.accent.copy(alpha = 0.12f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** A round, tinted button at the end of a result row (Call on a contact). */
@Composable
private fun RoundAction(label: String, glyph: ResultGlyph, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.accent.copy(alpha = 0.12f))
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) { glyph(colors.accent) }
    }
}

/** The part of [text] that matches [query], in the text's own weight but darker and bolder. */
private fun highlighted(text: String, query: String?, ink: Color): AnnotatedString {
    val q = query?.trim().orEmpty()
    val at = if (q.isEmpty()) -1 else text.indexOf(q, ignoreCase = true)
    if (at < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, at))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ink)) { append(text.substring(at, at + q.length)) }
        append(text.substring(at + q.length))
    }
}

@Composable
private fun ResultRow(
    glyph: ResultGlyph?,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** A contact's name: shown as its initial on a colour picked from the name. */
    monogram: String? = null,
    /** The search text, shown bold where it appears in the title. */
    highlight: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = KirieTheme.colors
    val dark = isSystemInDarkTheme()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    when {
                        monogram != null -> monogramColor(monogram, dark)
                        icon != null -> colors.well
                        else -> colors.accent.copy(alpha = 0.12f)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                icon != null -> Image(icon, contentDescription = null, modifier = Modifier.size(26.dp))
                monogram != null -> Text(
                    monogram.trim().take(1).uppercase(),
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = colors.ink),
                )
                glyph != null -> Canvas(Modifier.size(20.dp)) { glyph(colors.accent) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                highlighted(title, highlight, colors.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Normal, fontSize = 15.sp, color = colors.ink.copy(alpha = 0.86f)),
            )
            if (subtitle != null) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, color = colors.muted))
        }
        trailing?.let {
            Spacer(Modifier.width(8.dp))
            it()
        }
    }
}

/** Recent searches as small paper chips under the search field. */
@Composable
private fun HistoryChips(history: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    val colors = KirieTheme.colors
    // "Clear" stays put at the end; only the chips scroll, so it never slides off screen.
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp, end = 8.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 6.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(history, key = { it }) { q ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .clickable { onPick(q) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) { Text(q, maxLines = 1, style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.ink)) }
            }
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClear)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) { Text("Clear", style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.accent)) }
    }
}

/** Category tabs as quiet text with a vermilion underline on the chosen one. */
@Composable
private fun CategoryTabs(titles: List<String>, selected: Int, privateIndex: Int = -1, privateLocked: Boolean = true, onSelect: (Int) -> Unit) {
    val colors = KirieTheme.colors
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.padding(bottom = 4.dp),
    ) {
        items(titles.size) { i ->
            val isSelected = i == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (i == privateIndex) {
                        androidx.compose.material3.Icon(
                            if (privateLocked) androidx.compose.material.icons.Icons.Rounded.Lock else androidx.compose.material.icons.Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (isSelected) colors.accent else colors.muted,
                            modifier = Modifier.padding(end = 4.dp).size(13.dp),
                        )
                    }
                    Text(
                        titles[i],
                        style = TextStyle(
                            fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.5.sp,
                            color = if (isSelected) colors.ink else colors.muted,
                        ),
                    )
                }
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(width = 16.dp, height = 2.dp)
                        .background(if (isSelected) colors.accent else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(1.dp)),
                )
            }
        }
    }
}

/**
 * The A–Z strip on the drawer's right edge. Touch or slide along it to jump; the letter
 * under the finger shows in a vermilion seal beside it.
 */
@Composable
private fun Scrubber(letters: List<String>, onLetter: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    var height by remember { mutableFloatStateOf(1f) }
    var active by remember { mutableStateOf<Int?>(null) }
    val currentOnLetter by rememberUpdatedState(onLetter)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Fixed width: the letter bubble floats to the left without widening (and shifting) the strip.
    Box(modifier.fillMaxHeight().width(22.dp)) {
        Column(
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 12.dp)
                .width(22.dp)
                .onSizeChanged { height = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun pick(y: Float) {
                            val i = ((y / height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                            if (i != active) {
                                active = i
                                // A light tick per letter, as on Pixel's and One UI's scrollers.
                                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick)
                                currentOnLetter(i)
                            }
                        }
                        pick(down.position.y)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            pick(change.position.y)
                            change.consume()
                        }
                        active = null
                    }
                },
        ) {
            letters.forEachIndexed { i, letter ->
                // Letters near the finger swell and lean out, so the one you're on is easy to see.
                val near = active?.let { a -> (1f - kotlin.math.abs(i - a) / 3f).coerceAtLeast(0f) } ?: 0f
                val swell by androidx.compose.animation.core.animateFloatAsState(near, androidx.compose.animation.core.tween(120), label = "scrub")
                Text(
                    letter,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 10.5.sp,
                        color = if (i == active) colors.accent else colors.muted,
                    ),
                    modifier = Modifier.graphicsLayer {
                        val scale = 1f + 0.55f * swell
                        scaleX = scale
                        scaleY = scale
                        translationX = -10.dp.toPx() * swell
                    },
                )
            }
        }
        active?.let { i ->
            val y = with(LocalDensity.current) { (12.dp.toPx() + (height * (i + 0.5f) / letters.size) - 22.dp.toPx()).roundToInt() }
            Box(
                Modifier
                    .offset { IntOffset(-45.dp.roundToPx(), y) }
                    .requiredSize(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(letters[i], style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.onAccent))
            }
        }
    }
}

/**
 * The drawer's search field as a soft pill (Pixel style): a filled well with a magnifier, the
 * typed text, and a round clear button. A hairline of accent shows while it has the focus.
 */
@Composable
private fun SearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    focused: Boolean,
    onClearQuery: () -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val edge by androidx.compose.animation.animateColorAsState(
        if (focused) colors.accent.copy(alpha = 0.55f) else colors.line.copy(alpha = 0f),
        androidx.compose.animation.core.tween(180),
        label = "searchEdge",
    )
    val shape = RoundedCornerShape(26.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
        textStyle = TextStyle(fontFamily = Gothic, fontSize = 16.sp, color = colors.ink),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(shape)
                    .background(colors.well)
                    .border(1.dp, edge, shape)
                    .padding(start = 18.dp, end = 6.dp),
            ) {
                Canvas(Modifier.size(18.dp)) {
                    val w = size.width
                    val st = 1.7.dp.toPx()
                    drawCircle(colors.muted, w * 0.32f, androidx.compose.ui.geometry.Offset(w * 0.42f, w * 0.42f), style = androidx.compose.ui.graphics.drawscope.Stroke(st))
                    drawLine(colors.muted, androidx.compose.ui.geometry.Offset(w * 0.66f, w * 0.66f), androidx.compose.ui.geometry.Offset(w * 0.92f, w * 0.92f), st, androidx.compose.ui.graphics.StrokeCap.Round)
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "Search apps, contacts, settings…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = Gothic, fontSize = 16.sp, color = colors.muted),
                        )
                    }
                    inner()
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f),
                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.6f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClickLabel = "Clear search", role = Role.Button, onClick = onClearQuery),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.muted.copy(alpha = 0.22f)),
                        ) {
                            Canvas(Modifier.size(8.dp)) {
                                val w = size.width
                                val st = 1.5.dp.toPx()
                                drawLine(colors.ink, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(w, w), st, androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(colors.ink, androidx.compose.ui.geometry.Offset(w, 0f), androidx.compose.ui.geometry.Offset(0f, w), st, androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                        }
                    }
                }
            }
        },
    )
}

/** How long an app counts as new after it was installed, if it hasn't been opened from Kirie. */
internal const val NEW_APP_MILLIS = 3L * 24 * 60 * 60 * 1000

/** Keys of apps the user installed recently and hasn't opened from Kirie yet. */
internal fun newlyInstalled(apps: List<AppInfo>, launchCounts: Map<String, Int>, now: Long): Set<String> =
    apps.filter { !it.isSystemApp && now - it.installedAt in 0 until NEW_APP_MILLIS && (launchCounts[it.key] ?: 0) == 0 }
        .mapTo(HashSet()) { it.key }
/** "Tue 16 Dec, 14:00–15:00 · Office", in the phone's own date and time style. */
private fun eventWhen(context: android.content.Context, e: SearchResult.Event): String {
    val flags = android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY or
        android.text.format.DateUtils.FORMAT_ABBREV_ALL or (if (e.allDay) 0 else android.text.format.DateUtils.FORMAT_SHOW_TIME)
    // All-day events are stored in UTC midnights; show them in UTC so they land on the right day.
    val zone = if (e.allDay) "UTC" else java.util.TimeZone.getDefault().id
    val formatter = java.util.Formatter(StringBuilder(), java.util.Locale.getDefault())
    val range = android.text.format.DateUtils.formatDateRange(context, formatter, e.begin, if (e.allDay) e.end - 1 else e.end, flags, zone).toString()
    return if (e.location.isBlank()) range else "$range · ${e.location}"
}

/**
 * Placeholder icons (and name bars) that breathe softly while the app list loads on first
 * start, the way Pixel and Play show skeletons rather than a "Loading…" line.
 */
@Composable
private fun LoadingSkeleton(columns: Int, iconSize: androidx.compose.ui.unit.Dp, list: Boolean) {
    val colors = KirieTheme.colors
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val alpha = pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(800),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    val rows = if (list) 8 else 4
    Column(
        verticalArrangement = Arrangement.spacedBy(if (list) 14.dp else 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .graphicsLayer { this.alpha = alpha.value }
            .semantics { contentDescription = "Loading apps" },
    ) {
        repeat(rows) { r ->
            Row(Modifier.fillMaxWidth()) {
                repeat(columns) { c ->
                    if (list) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Box(Modifier.size(iconSize).clip(CircleShape).background(colors.well))
                            Spacer(Modifier.width(16.dp))
                            // Varying widths, so it reads as names rather than a table.
                            Box(Modifier.fillMaxWidth(0.35f + 0.08f * ((r * 3) % 5)).height(12.dp).clip(RoundedCornerShape(6.dp)).background(colors.well))
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(iconSize).clip(RoundedCornerShape(iconSize * 0.3f)).background(colors.well))
                            Box(
                                Modifier
                                    .padding(top = 8.dp)
                                    .width(iconSize * (0.6f + 0.1f * ((r + c) % 3)))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.well),
                            )
                        }
                    }
                }
            }
        }
    }
}
