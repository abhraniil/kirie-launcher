package dev.kirie.launcher.ui.drawer

import dev.kirie.launcher.ui.voice.ListeningStrip
import dev.kirie.launcher.ui.voice.VoiceSearch
import dev.kirie.launcher.ui.voice.inDrawer

import dev.kirie.launcher.search.ParcelQuery
import dev.kirie.launcher.billing.ultimateOwned
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.SmartSuggest
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.data.edit
import dev.kirie.launcher.data.moveApp
import dev.kirie.launcher.data.moveWithin
import dev.kirie.launcher.data.orderForDrawer
import dev.kirie.launcher.search.AppStore
import dev.kirie.launcher.search.PlaceQuery
import dev.kirie.launcher.search.SearchElsewhere
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.search.SearchRank
import dev.kirie.launcher.search.SearchResult
import dev.kirie.launcher.search.TodoQuery
import dev.kirie.launcher.search.Wikipedia
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.system.rememberScreenLockGate
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.UnrollingField
import dev.kirie.launcher.ui.common.isDrawer
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.home.FolderPopup
import dev.kirie.launcher.ui.home.MAX_CONTENT
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.util.Calendar

/**
 * Every app, in the order and style chosen in settings, with suggested and pinned apps first,
 * optional tabs and an A–Z scrubber. Typing searches apps, and also contacts, settings pages,
 * app shortcuts, sums, unit conversions and the web. Pull down at the top of the list (or press
 * Back/Home) to close.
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
    /** Puts a line on the To-do widget's list; null when there is no such widget. */
    onAddTodo: ((String) -> Unit)? = null,
    /** Saves a change to the drawer's own settings (folders). */
    onSettingsChange: ((LauncherSettings) -> LauncherSettings) -> Unit = {},
    /** The home search bar this opens out of (see UnrollShape), or null when it opens some other way. */
    unrollFrom: Rect? = null,
    /** How far it is open, 0 to 1. Read while drawing only. */
    openness: () -> Float = { 1f },
    /** Kirie's own voice search (Ultimate): its mic in the field, and what it hears under it. */
    voice: VoiceSearch? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Home clears the search when an app is dragged out of the drawer. Hold on to it until the app
    // is dropped: the icon has to stay in the list, or its drag gesture is cancelled with it.
    val draggingOut = drag.payload?.source.isDrawer
    val heldQuery = remember { arrayOf(query) }
    if (!draggingOut) heldQuery[0] = query
    val typed = heldQuery[0]
    val text = typed.trim()
    val searching = text.isNotEmpty()

    val visible = remember(apps, settings.hiddenApps) { apps.filter { it.key !in settings.hiddenApps } }
    // Hidden apps, for the Private tab (only listed when that tab is on and unlocked).
    val hiddenApps = remember(apps, settings.hiddenApps, settings.privateTab) {
        if (!settings.privateTab) emptyList() else apps.filter { it.key in settings.hiddenApps }
    }
    var privateUnlocked by remember { mutableStateOf(false) }
    val screenLock = rememberScreenLockGate()
    // Icon colours are worked out off the main thread, only while the Colour order is chosen.
    val colourKeys by produceState(emptyMap<String, Float>(), visible, hiddenApps, settings.drawerSort) {
        if (settings.drawerSort == DrawerSort.COLOUR) value = withContext(Dispatchers.Default) { iconColourKeys(visible + hiddenApps) }
    }
    val ordered = remember(visible, settings.drawerSort, launchCounts, lastUsed, colourKeys) {
        orderForDrawer(visible, settings.drawerSort, { it.key }, { it.installedAt }, launchCounts, lastUsed, colourKeys)
    }
    val orderedHidden = remember(hiddenApps, settings.drawerSort, launchCounts, lastUsed, colourKeys) {
        orderForDrawer(hiddenApps, settings.drawerSort, { it.key }, { it.installedAt }, launchCounts, lastUsed, colourKeys)
    }
    val tabs = remember(visible, settings.drawerCategories, settings.drawerTabs, hiddenApps.isEmpty()) {
        drawerTabs(visible, settings.drawerTabs, settings.drawerCategories, private = hiddenApps.isNotEmpty())
    }
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    val tab = tabs.getOrNull(tabIndex)?.takeIf { !it.private || privateUnlocked }
    val onAllTab = tab == null || tabIndex == 0
    val onPrivateTab = tab?.private == true

    val listStyle = settings.drawerStyle == DrawerStyle.LIST
    val pagedStyle = settings.drawerStyle == DrawerStyle.PAGED
    val paged = pagedStyle && !searching

    // The search field has been used since the drawer opened: recent searches and suggestions show
    // above the apps. They stay when the keyboard goes, so the list doesn't shift under a drag.
    var searchOpened by remember { mutableStateOf(false) }

    // Drawer folders show on the All tab; their apps leave the main list there (search still finds them).
    val folders = remember(visible, settings.drawerFolders) {
        val byKey = visible.associateBy { it.key }
        settings.drawerFolders.map { Entry.Folder(it, it.apps.mapNotNull { k -> byKey[k] }) }.filter { it.apps.isNotEmpty() }
    }
    val inFolders = remember(folders) { folders.flatMap { f -> f.apps.map { it.key } }.toSet() }
    val listed = remember(ordered, orderedHidden, tab, onAllTab, onPrivateTab, inFolders) {
        when {
            onPrivateTab -> orderedHidden
            onAllTab -> ordered.filter { it.key !in inFolders }
            else -> ordered.filter { tab == null || tab.matches(it) }
        }
    }
    // The hour is read each time the drawer opens, so "For now" follows the clock.
    val hour = remember(shown) { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    // With the row turned off, suggestions still help someone who is about to search.
    val suggest = if (settings.drawerSuggested == SuggestedApps.OFF && searchOpened && !pagedStyle) SuggestedApps.FOR_NOW else settings.drawerSuggested
    val suggested = remember(visible, suggest, settings.drawerColumns, launchCounts, lastUsed, hourlyUse, hour) {
        when (suggest) {
            SuggestedApps.FOR_NOW -> SmartSuggest.rank(visible, { it.key }, hourlyUse, launchCounts, lastUsed, hour, System.currentTimeMillis(), settings.drawerColumns)
            SuggestedApps.OFF -> emptyList()
            SuggestedApps.MOST_USED -> visible.filter { (launchCounts[it.key] ?: 0) > 0 }.sortedByDescending { launchCounts[it.key] ?: 0 }
            SuggestedApps.RECENT -> visible.filter { (lastUsed[it.key] ?: 0L) > 0L }.sortedByDescending { lastUsed[it.key] ?: 0L }
        }.take(settings.drawerColumns)
    }
    // Letter headers suit one-app rows; in a grid each letter would start a new, gappy row.
    val letterHeaders = settings.drawerSort == DrawerSort.A_TO_Z && listStyle
    val pinned = remember(visible, settings.pinnedApps) {
        val byKey = visible.associateBy { it.key }
        settings.pinnedApps.mapNotNull { byKey[it] }
    }
    val recent = if (searchOpened && settings.searchHistory && !onPrivateTab) history else emptyList()

    val ultimate = ultimateOwned()
    // Fast sources run on every keystroke; contacts and shortcuts after a short pause.
    val quick: List<SearchResult> = remember(text, settings, ultimate) {
        if (!searching) emptyList() else buildList {
            SearchProviders.calculate(text)?.let(::add)
            SearchProviders.convert(text)?.let(::add)
            addAll(SearchProviders.quickActions(text))
            addAll(PlaceQuery.actions(text) + (if (ultimate) ParcelQuery.actions(text) else emptyList()))
            addAll(SearchProviders.settings(context, text))
        }
    }
    val found: List<Pair<AppInfo, Int>> = remember(ordered, text, launchCounts, quick.isEmpty()) {
        if (!searching) return@remember emptyList()
        // Best match first; among equals, the app opened most, then the drawer's own order.
        SearchRank.rank(ordered.sortedByDescending { launchCounts[it.key] ?: 0 }, text) { it.label }
            // A guess at a typo doesn't go above something that was really asked for.
            .filter { it.second < SearchRank.TYPO || quick.isEmpty() }
    }
    val searchProfiles = remember(apps) { apps.mapTo(HashSet()) { it.user } }
    val slowSources = listOf(settings.searchContacts, settings.searchCalendar, settings.hiddenApps, searchProfiles)
    val slow by produceState(SlowResults(), text, slowSources) {
        if (!searching) {
            value = SlowResults()
            return@produceState
        }
        delay(150)
        value = withContext(Dispatchers.IO) {
            SlowResults(
                query = text,
                sources = slowSources,
                contacts = if (settings.searchContacts) SearchProviders.contacts(context, text) else emptyList(),
                shortcuts = searchShortcuts(text),
                events = if (settings.searchCalendar) SearchProviders.events(context, text) else emptyList(),
            )
        }
    }
    // Wikipedia waits a little longer than the on-phone sources: it's a network call per pause.
    val wiki by produceState(WikiResults(), text, settings.searchWikipedia) {
        if (!settings.searchWikipedia || text.length < 3 || SearchProviders.calculate(text) != null) {
            value = WikiResults(text)
            return@produceState
        }
        delay(400)
        value = withContext(Dispatchers.IO) {
            WikiResults(
                text,
                try {
                    Wikipedia.search(text)
                } catch (e: IOException) {
                    emptyList()
                } catch (e: JSONException) {
                    emptyList()
                },
            )
        }
    }
    // With a To-do widget: "todo buy milk" goes on its list.
    val todo = (if (onAddTodo != null) TodoQuery.read(text) else null)
        ?.let { SearchResult.QuickAction("Add “$it” to your to-do list", Intent(), it) }
    val appLabels = remember(visible) { visible.associate { it.packageName to it.label } }

    val slowIsCurrent = slow.query == text && slow.sources == slowSources
    val entries: List<Entry> = if (searching) {
        remember(text, found, quick, slow, slowIsCurrent, wiki, appLabels, webSearch) {
            resultEntries(
                query = text,
                apps = found,
                quick = listOfNotNull(todo) + quick,
                slow = if (slowIsCurrent) slow else SlowResults(),
                wiki = wiki.articles,
                appLabels = appLabels,
                stillLooking = !slowIsCurrent || wiki.query != text,
                elsewhere = true,
                webSearch = webSearch,
            )
        }
    } else {
        remember(listed, pinned, folders, suggested, recent, onAllTab, paged, letterHeaders, visible.isEmpty()) {
            buildList {
                add(Entry.Top)
                if (recent.isNotEmpty() && !paged) add(Entry.Recent(recent))
                if (onAllTab) {
                    if (!paged) {
                        if (suggested.isNotEmpty()) add(Entry.Suggested(suggested))
                        if (pinned.isNotEmpty()) add(Entry.Header("Pinned"))
                    }
                    pinned.forEach { add(Entry.App(it, "p:" + it.key)) }
                    if (!paged && size > 1) add(Entry.Header("All apps"))
                    addAll(folders)
                }
                var letter = ""
                listed.forEach { app ->
                    if (letterHeaders && indexLetter(app.label) != letter) {
                        letter = indexLetter(app.label)
                        add(Entry.Header(letter, "l:${app.key}", letter = true))
                    }
                    add(Entry.App(app, app.key))
                }
                if (visible.isEmpty() && !onPrivateTab) add(Entry.Loading)
                else if (none { it is Entry.App || it is Entry.Folder }) add(Entry.Message("No apps here"))
            }
        }
    }

    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            // Let the sheet attach before asking for focus.
            delay(80)
            searchFocus.requestFocus()
        }
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(tabIndex, text, searchOpened) { gridState.scrollToItem(0) }
    // The drawer stays composed while hidden: put it back the way a fresh one would open.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(shown) {
        if (!shown) {
            focusManager.clearFocus(force = true)
            searchOpened = false
            // Private apps lock again every time the drawer closes.
            privateUnlocked = false
            tabIndex = 0
            gridState.scrollToItem(0)
        }
    }
    // The Private tab locks again once Kirie goes out of sight, say when the screen turns off, so the
    // next unlock of the phone doesn't land on it open.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (privateUnlocked) {
            if (tabs.getOrNull(tabIndex)?.private == true) tabIndex = 0
            privateUnlocked = false
        }
    }
    val closeDistance = with(LocalDensity.current) { 96.dp.toPx() }
    val closeSpeed = with(LocalDensity.current) { 800.dp.toPx() }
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

    // An app dragged out of the results needs the whole home screen, dock included.
    LaunchedEffect(drag.isDragging) { if (drag.isDragging && imeVisible.value) hideKeyboard.value() }

    // Closes the drawer when the list is already at the top and the user keeps pulling down.
    val pullToClose = remember(closeDistance, closeSpeed) {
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
                // A quick flick down closes it too, however short.
                if (pulled > 0f && available.y > closeSpeed) currentOnClose.value()
                pulled = 0f
                keyboardGesture = false
                return Velocity.Zero
            }
        }
    }

    fun used() {
        if (searching && settings.searchHistory) onSearchUsed(text)
    }

    fun openResult(result: SearchResult) {
        when (result) {
            is SearchResult.Calculation -> copy(context, result.answer)
            is SearchResult.Conversion -> copy(context, result.answer)
            is SearchResult.Contact -> SystemActions.startIntent(context, Intent(Intent.ACTION_VIEW, result.lookupUri), "No contacts app found")
            is SearchResult.SettingsPage -> SystemActions.startIntent(context, Intent(result.action), "Can't open that setting")
            is SearchResult.Shortcut -> onOpenShortcut(result.shortcut)
            is SearchResult.QuickAction -> if (result.todo != null) onAddTodo?.invoke(result.todo) else SystemActions.startIntent(context, result.intent)
            is SearchResult.Event -> SystemActions.startIntent(
                context,
                Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, result.eventId))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, result.begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, result.end),
                "No calendar app found",
            )
            is SearchResult.Wiki -> SystemActions.startIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse(Wikipedia.articleUrl(result.lang, result.key))), "No browser found")
        }
        used()
        if (result !is SearchResult.Calculation && result !is SearchResult.Conversion) onClose()
    }

    fun searchWeb() {
        used()
        SystemActions.webSearch(context, text, settings.webEngine)
        onClose()
    }

    fun searchElsewhere(place: SearchElsewhere) {
        used()
        SystemActions.startIntent(context, place.intent(context, text))
        onClose()
    }

    // Where the top hit's icon is, so that Enter opens the app out of it like a tap does.
    val topHitBounds = rememberLiveBounds()

    /** Enter opens whatever is at the top of the results. */
    fun openTop() {
        // Contacts, shortcuts and events arrive a moment later: Enter must not open one found for earlier text.
        val stale = !slowIsCurrent
        val top = entries.firstOrNull {
            it is Entry.TopHit || (it is Entry.Result && it.result !is SearchResult.Wiki &&
                !(stale && (it.result is SearchResult.Contact || it.result is SearchResult.Shortcut || it.result is SearchResult.Event)))
        }
        when {
            !searching -> hideKeyboard.value()
            top is Entry.TopHit -> {
                used()
                onOpenApp(top.app, topHitBounds.current())
            }
            top is Entry.Result -> openResult(top.result)
            webSearch -> searchWeb()
        }
    }

    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var folderOrigin by remember { mutableStateOf<Offset?>(null) }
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

    // Opening out of the home search bar: the field travels from there, and the rest comes in after it.
    val unrolling = remember { UnrollingField() }
    val fieldFromBar = if (unrollFrom == null) Modifier else Modifier.graphicsLayer { with(unrolling) { unroll(unrollFrom, openness()) } }
    val afterField = if (unrollFrom == null) Modifier else with(unrolling) { Modifier.behindField(unrollFrom, openness) }
    val cardStyle = settings.drawerBackground
    // Ink and Clear are dark surfaces: give them the dark palette even in light mode.
    KirieTheme(settings.accent, forceDark = cardStyle == DrawerBackground.INK || cardStyle == DrawerBackground.CLEAR) {
        CompositionLocalProvider(LocalDrawerSurfaces provides drawerSurfaces(cardStyle)) {
            DrawerCard(
                style = cardStyle,
                strength = settings.drawerOpacity / 100f,
                corner = 28.dp,
                tint = drawerTintColor(settings.drawerTint),
                modifier = modifier.onPlaced { unrolling.page = it }.fillMaxSize(),
            ) {
                Column(
                    Modifier
                        // Centred on wide screens, or a result's name and its buttons end up far apart.
                        .fillMaxSize()
                        .wrapContentWidth()
                        .widthIn(max = MAX_CONTENT)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    val searchField = @Composable {
                        DrawerSearchField(
                            query = typed,
                            onQueryChange = onQueryChange,
                            onGo = ::openTop,
                            onMic = voice?.takeIf { it.inDrawer() && !it.listening }?.let { v -> { v.start() } },
                            modifier = Modifier
                                // Over the apps on its way.
                                .zIndex(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .onPlaced { unrolling.field = it }
                                .then(fieldFromBar)
                                .focusRequester(searchFocus)
                                .onFocusChanged { if (it.isFocused) searchOpened = true },
                        )
                    }

                    // A hidden search bar still appears while searching (e.g. from the home bar).
                    val showTopField = settings.searchBarPosition == SearchBarPosition.TOP ||
                        (settings.searchBarPosition == SearchBarPosition.HIDDEN && (searching || focusSearch || unrollFrom != null || voice?.listening == true))
                    if (showTopField) searchField() else Spacer(Modifier.height(12.dp))
                    if (voice?.listening == true) ListeningStrip(voice)

                    if (!searching && tabs.isNotEmpty()) {
                        DrawerTabs(tabs, selected = if (onAllTab) 0 else tabIndex, privateLocked = !privateUnlocked, modifier = afterField, onSelect = { i ->
                            if (tabs[i].private && !privateUnlocked && settings.privateLock) {
                                screenLock.confirm("Open private apps") {
                                    privateUnlocked = true
                                    tabIndex = i
                                }
                            } else {
                                if (tabs[i].private) privateUnlocked = true
                                tabIndex = i
                            }
                        })
                    }

                    val onClear = cardStyle == DrawerBackground.CLEAR
                    val newApps = remember(visible, launchCounts) {
                        newlyInstalled(visible, launchCounts, System.currentTimeMillis())
                    }
                    val menuOf = { app: AppInfo -> menuFor(app) + folderActions(app, inFolder = false) }
                    val appCell: @Composable (AppInfo, Modifier, CellKind) -> Unit = { app, cellModifier, kind ->
                        AppIcon(
                            app = app,
                            iconSize = if (kind == CellKind.ROW) 40.dp else drawerIconDp(settings),
                            // Results always say what they are, and so does the list.
                            showLabel = settings.drawerLabels || listStyle || searching,
                            // A card has its own tone behind the names, whatever the wallpaper.
                            onWallpaper = onClear && kind != CellKind.CARD,
                            drag = drag,
                            dragSource = DragSource.Drawer,
                            onOpen = {
                                used()
                                onOpenApp(app, it)
                            },
                            menuActions = menuOf(app),
                            onDragStarted = onDragStarted,
                            labelSize = settings.labelSize.sp.sp,
                            inRow = kind == CellKind.ROW,
                            draggable = !settings.lockLayout,
                            isNew = app.key in newApps,
                            modifier = cellModifier.padding(vertical = if (kind == CellKind.GRID) ROW_SPACING else 4.dp),
                        )
                    }
                    val folderCell: @Composable (Entry.Folder, Modifier) -> Unit = { entry, cellModifier ->
                        val open = { bounds: Rect? ->
                            folderOrigin = bounds?.center
                            openFolderId = entry.folder.id
                        }
                        DrawerFolderIcon(
                            entry.folder,
                            entry.apps,
                            iconSize = if (listStyle) 40.dp else drawerIconDp(settings),
                            showLabel = settings.drawerLabels,
                            inRow = listStyle,
                            onWallpaper = onClear,
                            labelSize = settings.labelSize.sp.sp,
                            onOpen = open,
                            menuActions = listOf(
                                IconMenuAction("Open") { open(null) },
                                IconMenuAction("Delete folder") {
                                    onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.filter { it.id != entry.folder.id }) }
                                },
                            ),
                            modifier = cellModifier.padding(vertical = if (listStyle) 4.dp else ROW_SPACING),
                        )
                    }

                    if (paged && recent.isNotEmpty()) {
                        RecentSearches(recent, sidePadding = PaddingValues(horizontal = 20.dp), onPick = onQueryChange, onClear = onClearHistory)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(afterField),
                    ) {
                        if (paged) {
                            PagedApps(
                                entries = entries,
                                suggested = if (onAllTab) suggested else emptyList(),
                                settings = settings,
                                shown = shown,
                                appCell = appCell,
                                folderCell = folderCell,
                                onPullDown = { currentOnClose.value() },
                                onDragStart = ::hideKeyboardForScroll,
                            )
                        } else {
                            // Results line up with the search field. Apps have air of their own round their icons.
                            val side = if (searching) 20.dp else 12.dp
                            val besideField = Modifier.padding(start = 8.dp, end = if (settings.drawerSort == DrawerSort.A_TO_Z) 0.dp else 8.dp)
                            val scrubber = settings.drawerSort == DrawerSort.A_TO_Z && !searching
                            val storeName = remember { AppStore.find(context, "").label }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (listStyle) 1 else settings.drawerColumns),
                                state = gridState,
                                contentPadding = PaddingValues(start = side, end = if (scrubber) SCRUBBER_ROOM else side, bottom = 20.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(pullToClose),
                            ) {
                                items(
                                    entries,
                                    key = { it.key },
                                    span = { GridItemSpan(if (it.fullWidth) maxLineSpan else 1) },
                                    contentType = { it::class },
                                ) { entry ->
                                    when (entry) {
                                        Entry.Top -> Spacer(Modifier.height(4.dp))
                                        is Entry.Header -> if (entry.letter) LetterLabel(entry.title) else SectionLabel(entry.title, if (searching) glide() else Modifier.padding(start = 4.dp))
                                        is Entry.App -> appCell(entry.app, Modifier, if (listStyle) CellKind.ROW else CellKind.GRID)
                                        is Entry.Folder -> folderCell(entry, Modifier)
                                        is Entry.Suggested -> SuggestedCard(entry.apps, settings.drawerColumns, besideField) { app, m -> appCell(app, m, CellKind.CARD) }
                                        is Entry.Recent -> RecentSearches(entry.searches, besideField.padding(bottom = 12.dp), onPick = onQueryChange, onClear = onClearHistory)
                                        is Entry.TopHit -> TopHitCard(
                                            app = entry.app,
                                            guess = entry.guess,
                                            drag = drag,
                                            draggable = !settings.lockLayout,
                                            iconBounds = topHitBounds,
                                            menuActions = menuOf(entry.app),
                                            onOpen = {
                                                used()
                                                onOpenApp(entry.app, it)
                                            },
                                            onOpenShortcut = {
                                                used()
                                                onOpenShortcut(it)
                                            },
                                            onDragStarted = onDragStarted,
                                            modifier = glide(),
                                        )
                                        is Entry.MoreApps -> MoreAppsRow(entry.apps, settings.drawerColumns, glide().padding(top = 8.dp)) { app ->
                                            appCell(app, Modifier, CellKind.CARD)
                                        }
                                        is Entry.Result -> SearchResultRow(entry, text, glide()) { openResult(entry.result) }
                                        is Entry.Store -> ResultTile(
                                            title = "Find apps for “${entry.query}”",
                                            subtitle = storeName,
                                            first = true,
                                            last = entry.last,
                                            onClick = { searchElsewhere(SearchElsewhere.STORE) },
                                            modifier = glide(),
                                            leading = { IconPlate(Icons.Rounded.ShoppingBag) },
                                        )
                                        is Entry.Web -> ResultTile(
                                            title = "Search for “${entry.query}”",
                                            subtitle = if (settings.webEngine.url == null) "Web" else settings.webEngine.label,
                                            first = entry.first,
                                            last = true,
                                            onClick = ::searchWeb,
                                            modifier = glide(),
                                            leading = { IconPlate(Icons.Rounded.Search) },
                                        )
                                        is Entry.Elsewhere -> ElsewhereChips(entry.places, storeName, glide(), onPick = ::searchElsewhere)
                                        is Entry.Message -> EmptyState(entry, searching, if (searching) glide() else Modifier)
                                        Entry.Loading -> LoadingSkeleton(
                                            if (listStyle) 1 else settings.drawerColumns,
                                            if (listStyle) 40.dp else drawerIconDp(settings),
                                            listStyle,
                                        )
                                    }
                                }
                            }
                            if (scrubber) {
                                val letters = remember(entries) {
                                    entries.mapIndexedNotNull { i, e ->
                                        when {
                                            e is Entry.Header && e.letter -> e.title to i
                                            e is Entry.App && !e.key.startsWith("p:") -> indexLetter(e.app.label) to i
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
                    // Grow out of its icon like the home folders do.
                    val appear = remember(openFolder.folder.id) { Animatable(0f) }
                    LaunchedEffect(openFolder.folder.id) { appear.animateTo(1f, KirieMotion.spatial()) }
                    FolderPopup(
                        folderId = openFolder.folder.id,
                        folderName = openFolder.folder.name,
                        apps = openFolder.apps,
                        dragSource = remember(openFolder.folder.id) { DragSource.InDrawerFolder(openFolder.folder.id) },
                        settings = settings,
                        drag = drag,
                        onOpenApp = { app, bounds ->
                            openFolderId = null
                            onOpenApp(app, bounds)
                        },
                        menuFor = { app -> menuFor(app) + folderActions(app, inFolder = true) },
                        onRename = { name ->
                            onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.edit(openFolder.folder.id) { it.copy(name = name.trim()) }) }
                        },
                        onDragStarted = {
                            folderHiddenForDrag = true
                            onDragStarted()
                        },
                        onDismiss = { openFolderId = null },
                        modifier = Modifier.graphicsLayer {
                            alpha = if (folderHiddenForDrag) 0f else appear.value.coerceIn(0f, 1f)
                        },
                        origin = folderOrigin,
                        progress = { appear.value },
                        onReorder = { app, there ->
                            onSettingsChange { s -> s.copy(drawerFolders = s.drawerFolders.moveWithin(openFolder.folder.id, app, there)) }
                        },
                    )
                }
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

/** Results fade in where they belong and slide on springs when something arrives above them. */
private fun LazyGridItemScope.glide(): Modifier =
    Modifier.animateItem(fadeInSpec = KirieMotion.effects(), placementSpec = KirieMotion.spatial(), fadeOutSpec = null)

/**
 * The drawer's background in the chosen [style]: a sheet (solid, glass or dark ink), or for
 * CLEAR no sheet at all, only the wallpaper dimmed by [strength].
 */
@Composable
private fun DrawerCard(
    style: DrawerBackground,
    strength: Float,
    corner: Dp,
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
        DrawerBackground.PAPER -> KirieSheet(modifier.padding(top = 12.dp), shape = shape) { tinted() }
        DrawerBackground.TRANSLUCENT, DrawerBackground.INK ->
            KirieSheet(modifier.padding(top = 12.dp), shape = shape, opacity = strength.coerceAtLeast(0.1f)) { tinted() }
    }
}

/** The colour washed over the drawer card, or null for none. */
@Composable
private fun drawerTintColor(tint: DrawerTint): Color? = when (tint) {
    DrawerTint.NONE -> null
    DrawerTint.ACCENT -> KirieTheme.colors.accent
    else -> Color(tint.color)
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Kirie", text))
    // Android 13 and later show what was copied themselves.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, "Copied $text", Toast.LENGTH_SHORT).show()
}
