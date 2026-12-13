package dev.kirie.launcher.ui.drawer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import dev.kirie.launcher.search.SearchProviders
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

/** A drawer tab: all apps, one Android app category, or the work profile. */
@Immutable
private data class DrawerTab(val title: String, val matches: (AppInfo) -> Boolean)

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

    data class Result(val result: SearchResult, override val key: String) : Entry {
        override val fullWidth = true
    }

    data class Web(val query: String) : Entry {
        override val key = "web"
        override val fullWidth = true
    }

    data class Message(val text: String) : Entry {
        override val key = "msg"
        override val fullWidth = true
    }
}

/** Search sources that need a background thread (contacts, shortcuts). */
private class SlowResults(val contacts: List<SearchResult.Contact> = emptyList(), val shortcuts: List<AppShortcut> = emptyList())

/**
 * Every app on a paper sheet, in the order and style chosen in settings, with pinned apps
 * first, optional category tabs and an A–Z scrubber. Typing searches apps, and also
 * contacts, settings pages, app shortcuts, sums, unit conversions and the web. Pull down at
 * the top of the list (or press Back/Home) to close.
 */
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val scope = rememberCoroutineScope()
    val visible = remember(apps, settings.hiddenApps) { apps.filter { it.key !in settings.hiddenApps } }
    val ordered = remember(visible, settings.drawerSort, launchCounts, lastUsed) {
        orderForDrawer(visible, settings.drawerSort, { it.key }, { it.installedAt }, launchCounts, lastUsed)
    }
    val tabs = remember(visible, settings.drawerCategories) {
        if (!settings.drawerCategories) emptyList()
        else buildList {
            add(DrawerTab("All") { true })
            CATEGORY_TABS.forEach { (cat, title) ->
                if (visible.any { it.category == cat }) add(DrawerTab(title) { it.category == cat })
            }
            if (visible.any { it.isWork }) add(DrawerTab("Work") { it.isWork })
        }
    }
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    val tab = tabs.getOrNull(tabIndex)
    val searching = query.isNotBlank()

    val filtered = remember(ordered, query, tab) {
        ordered.filter { matchesQuery(it, query) && (searching || tab == null || tab.matches(it)) }
    }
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
            if (settings.searchSettings) addAll(SearchProviders.settings(context, query))
        }
    }
    val slow by produceState(SlowResults(), query, settings.searchContacts, settings.searchShortcuts) {
        if (!searching) {
            value = SlowResults()
            return@produceState
        }
        delay(150)
        value = withContext(Dispatchers.IO) {
            SlowResults(
                contacts = if (settings.searchContacts) SearchProviders.contacts(context, query) else emptyList(),
                shortcuts = if (settings.searchShortcuts) searchShortcuts(query) else emptyList(),
            )
        }
    }

    val entries: List<Entry> = remember(filtered, pinned, searching, quick, slow, query, webSearch, tab, visible.isEmpty()) {
        buildList {
            if (!searching && pinned.isNotEmpty() && (tab == null || tabIndex == 0)) {
                add(Entry.Header("Pinned"))
                pinned.forEach { add(Entry.App(it, "p:" + it.key)) }
                add(Entry.Header("All apps"))
            }
            filtered.forEach { add(Entry.App(it, it.key)) }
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
                if (filtered.isEmpty() && quick.isEmpty() && slow.contacts.isEmpty() && slow.shortcuts.isEmpty()) {
                    add(Entry.Message("Nothing matches “${query.trim()}”"))
                }
                if (webSearch) add(Entry.Web(query.trim()))
            } else if (filtered.isEmpty()) {
                add(Entry.Message(if (visible.isEmpty()) "Loading apps…" else "No apps here"))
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
            tabIndex = 0
            gridState.scrollToItem(0)
        }
    }
    val closeDistance = with(LocalDensity.current) { 96.dp.toPx() }
    val currentOnClose = rememberUpdatedState(onClose)

    // Closes the drawer when the list is already at the top and the user keeps pulling down.
    val pullToClose = remember(closeDistance) {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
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
        }
        used()
        if (result !is SearchResult.Calculation && result !is SearchResult.Conversion) onClose()
    }

    val cardStyle = settings.drawerBackground
    val strength = settings.drawerOpacity / 100f
    // Ink and Clear are dark surfaces: give them the dark palette even in light mode.
    KirieTheme(settings.accent, forceDark = cardStyle == DrawerBackground.INK || cardStyle == DrawerBackground.CLEAR) {
    DrawerCard(
        style = cardStyle,
        strength = strength,
        corner = settings.drawerCorners.dp.dp,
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
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    placeholder = { Text("Search apps, contacts, settings…") },
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val firstApp = filtered.firstOrNull()
                        val firstResult = entries.firstNotNullOfOrNull { (it as? Entry.Result)?.result }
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
                    trailingIcon = if (query.isNotEmpty()) {
                        { TextButton(onClick = { onQueryChange("") }) { Text("Clear") } }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .focusRequester(searchFocus)
                        .onFocusChanged { searchFocused = it.isFocused },
                )
            }

            if (settings.searchBarPosition == SearchBarPosition.TOP) searchField()

            if (!searching && searchFocused && settings.searchHistory && history.isNotEmpty()) {
                HistoryChips(history, onPick = onQueryChange, onClear = onClearHistory)
            }
            if (!searching && tabs.size > 1) {
                CategoryTabs(tabs.map { it.title }, tabIndex.coerceAtMost(tabs.lastIndex)) { tabIndex = it }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                val list = settings.drawerStyle == DrawerStyle.LIST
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
                            is Entry.Header -> SectionLabel(entry.title)
                            is Entry.Message -> Text(
                                entry.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                            )
                            is Entry.Web -> ResultRow(
                                glyph = "⌕",
                                title = "Search ${if (settings.webEngine.url == null) "the web" else settings.webEngine.label} for “${entry.query}”",
                                subtitle = null,
                                onClick = {
                                    used()
                                    SystemActions.webSearch(context, entry.query, settings.webEngine)
                                    onClose()
                                },
                            )
                            is Entry.Result -> SearchResultRow(entry.result, onClick = { openResult(entry.result) })
                            is Entry.App -> AppIcon(
                                app = entry.app,
                                iconSize = if (list) 40.dp else drawerIconDp(settings),
                                showLabel = list || settings.drawerLabels,
                                onWallpaper = cardStyle == DrawerBackground.CLEAR,
                                drag = drag,
                                dragSource = DragSource.Drawer,
                                onOpen = {
                                    used()
                                    onOpenApp(entry.app, it)
                                },
                                menuActions = menuFor(entry.app),
                                onDragStarted = onDragStarted,
                                labelSize = settings.labelSize.sp.sp,
                                inRow = list,
                                draggable = !settings.lockLayout,
                                modifier = Modifier.padding(vertical = if (list) 2.dp else settings.drawerSpacing.dp.dp),
                            )
                        }
                    }
                }
                if (showScrubber(settings, searching)) {
                    val letters = remember(entries) {
                        entries.mapIndexedNotNull { i, e -> if (e is Entry.App && !e.key.startsWith("p:")) indexLetter(e.app.label) to i else null }
                            .distinctBy { it.first }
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

            if (settings.searchBarPosition == SearchBarPosition.BOTTOM) searchField()
        }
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
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(topStart = corner, topEnd = corner)
    when (style) {
        DrawerBackground.CLEAR -> Box(
            modifier.background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.15f + 0.6f * strength)),
        ) { content() }
        DrawerBackground.PAPER -> PaperSheet(modifier.padding(top = 12.dp), shape = shape) { content() }
        // Below about 0.3 the sheet stops reading as paper; keep a floor so labels stay legible.
        DrawerBackground.TRANSLUCENT, DrawerBackground.INK ->
            PaperSheet(modifier.padding(top = 12.dp), shape = shape, opacity = strength.coerceAtLeast(0.1f)) { content() }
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
private fun SearchResultRow(result: SearchResult, onClick: () -> Unit) {
    val context = LocalContext.current
    when (result) {
        is SearchResult.Calculation -> BigAnswer(result.expression, result.answer, onClick)
        is SearchResult.Conversion -> BigAnswer(result.from, result.answer, onClick)
        is SearchResult.Contact -> ResultRow(
            glyph = result.name.take(1).uppercase(),
            title = result.name,
            subtitle = result.number,
            onClick = onClick,
            trailing = result.number?.let { number ->
                {
                    TextButton(onClick = {
                        SystemActions.startIntent(context, Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + android.net.Uri.encode(number))))
                    }) { Text("Call") }
                }
            },
        )
        is SearchResult.SettingsPage -> ResultRow(glyph = "⚙", title = result.label, subtitle = "Android settings", onClick = onClick)
        is SearchResult.Shortcut -> ResultRow(glyph = "↗", title = result.shortcut.label, subtitle = result.appLabel, icon = result.shortcut.icon, onClick = onClick)
        is SearchResult.QuickAction -> ResultRow(
            glyph = when (result.intent.data?.scheme) {
                "tel" -> "☏"
                "smsto" -> "✉"
                "mailto" -> "@"
                else -> "→"
            },
            title = result.label,
            subtitle = null,
            onClick = onClick,
        )
    }
}

/** A calculator or converter answer: the question small, the answer big in Mincho. Tap copies. */
@Composable
private fun BigAnswer(question: String, answer: String, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Column(
        Modifier
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.well)
            .clickable(onClickLabel = "Copy answer", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(question, style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted))
        Text("= $answer", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, color = colors.ink))
        Text("Tap to copy", style = TextStyle(fontFamily = Gothic, fontSize = 11.sp, color = colors.accent))
    }
}

@Composable
private fun ResultRow(
    glyph: String,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.ImageBitmap? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.well),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            else Text(glyph, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.accent))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink))
            if (subtitle != null) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, color = colors.muted))
        }
        trailing?.invoke()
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
private fun CategoryTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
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
                Text(
                    titles[i],
                    style = TextStyle(
                        fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.5.sp,
                        color = if (isSelected) colors.ink else colors.muted,
                    ),
                )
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
                Text(
                    letter,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 10.5.sp,
                        color = if (i == active) colors.accent else colors.muted,
                    ),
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
