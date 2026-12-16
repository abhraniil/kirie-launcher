package dev.kirie.launcher.ui.settings

import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import dev.kirie.launcher.data.AppInfo
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.weather.WeatherRepository
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.needsAccessibility
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.data.AnimationSpeed
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.FolderPreviewStyle
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.ShortcutRepository
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.notifications.NotificationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerCorners
import dev.kirie.launcher.data.DrawerAnimation
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.data.DrawerIconSize
import dev.kirie.launcher.data.DrawerSpacing
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.EdgePadding
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.NotchAction
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.ui.theme.accentColor
import androidx.compose.foundation.isSystemInDarkTheme
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.gesture.NotchGestureService
import dev.kirie.launcher.system.ScreenLock
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

private val TAB_GLYPHS = listOf(TabGlyphHome, TabGlyphDrawer, TabGlyphGestures, TabGlyphExtras)

private val TABS = listOf("Home", "Drawer", "Gestures", "Extras")

/** Things settings can ask the rest of Kirie to do (open other screens, change the layout). */
class SettingsActions(
    val openWidgets: () -> Unit = {},
    val resetLayout: () -> Unit = {},
    val clearSearchHistory: () -> Unit = {},
    /** Asks where to save a backup file, then writes it. */
    val backup: () -> Unit = {},
    /**
     * Asks for a backup file (Kirie's own, or Nova, Lawnchair and other launchers'), then shows
     * what it holds before anything is replaced.
     */
    val restore: () -> Unit = {},
    /** Fills free spots on the dock and first page with the apps used most lately. */
    val fillMostUsed: () -> Unit = {},
)

/**
 * Kirie settings: a slim header, four small tabs, and on each tab a few essentials followed by
 * short lines that each open a page of their own. Keeping most options one tap away is what
 * stops a tab from being a long wall of switches. The search still looks through every page.
 * Each control writes straight to [LauncherSettings] through [onChange].
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    /** The tab shown when the screen opens (0 Home, 1 Drawer, 2 Gestures, 3 Extras). */
    initialTab: Int = 0,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: SettingsActions = SettingsActions(),
    apps: List<AppInfo> = emptyList(),
) {
    val colors = KirieTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    // The open page's id, or null for the tab's own list.
    var pageId by rememberSaveable { mutableStateOf<String?>(null) }
    // Settings search: null when closed. While open, every page's matching rows show in one list.
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = search != null) { search = null }
    androidx.activity.compose.BackHandler(enabled = search == null && pageId != null) { pageId = null }

    val context = LocalContext.current
    val rotationStore = remember { RotationStore(context.applicationContext) }
    val rotation by remember { rotationStore.changes() }.collectAsState(initial = rotationStore.config() to rotationStore.status())
    val weather by remember { WeatherRepository.init(context) }.state.collectAsStateWithLifecycle()
    val weatherPlace = if (weather.useLocation) "Following your location" else weather.place?.name
    val tabs = settingsTabs(settings, onChange, actions, apps, rotation.first.enabled, weatherPlace)
    val page = if (search == null) pageId?.let { id -> tabs[tab].pages.firstOrNull { it.id == id } } else null

    PaperSheet(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Header and tabs stay pinned; only the tab's (or page's) content scrolls under them.
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp)) {
                if (page != null) {
                    PageHeader(TABS[tab], page.title, onBack = { pageId = null }, onClose = onClose)
                } else {
                    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Seal(size = 28.dp)
                        Text(
                            "Settings",
                            style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, color = colors.ink),
                            modifier = Modifier.padding(start = 12.dp).weight(1f),
                        )
                        if (search == null) SearchButton { search = "" }
                        // Every change is saved the moment it's made, so this only closes the sheet.
                        CloseButton(onClose)
                    }
                    val query = search
                    if (query == null) {
                        TabBar(TABS, tab, onSelect = { tab = it; pageId = null }, icons = TAB_GLYPHS, modifier = Modifier.padding(top = 14.dp))
                    } else {
                        SettingsSearchField(query, onQuery = { search = it }, onDone = { search = null }, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }

            AnimatedContent(
                // "?" stands for the search results.
                targetState = when {
                    search != null -> "?"
                    page != null -> "$tab/${page.id}"
                    else -> "$tab"
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "settings-page",
                // Above the keyboard while searching, so the last results can be scrolled to.
                modifier = Modifier.weight(1f).imePadding(),
            ) { shown ->
                // Each tab and page keeps its own scroll position and opens at the top.
                val scroll = rememberScrollState()
                Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .navigationBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 28.dp),
                ) {
                    when {
                        shown == "?" -> CompositionLocalProvider(LocalSettingsQuery provides (search ?: "")) {
                            if ((search ?: "").isBlank()) {
                                Text(
                                    "Type to find a setting in any tab.",
                                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
                                    modifier = Modifier.padding(top = 20.dp, start = 4.dp),
                                )
                            } else {
                                tabs.forEach { t ->
                                    t.essentials()
                                    t.pages.forEach { p -> p.content() }
                                }
                            }
                        }
                        "/" in shown -> {
                            val (t, id) = shown.split("/", limit = 2)
                            tabs[t.toInt()].pages.firstOrNull { it.id == id }?.let { p ->
                                CompositionLocalProvider(LocalPageTitle provides p.title) { p.content() }
                            }
                        }
                        else -> {
                            val t = tabs[shown.toInt()]
                            t.essentials()
                            t.groups.forEach { g -> PageGroupCard(g) { pageId = it.id } }
                        }
                    }
                    Text(
                        "切り絵 · KIRIE LAUNCHER",
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 2.sp, color = colors.muted),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 32.dp),
                    )
                }
                // Once scrolled, rows fade softly into the paper under the tabs instead of being cut.
                if (scroll.value > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .background(Brush.verticalGradient(listOf(colors.sheet, colors.sheet.copy(alpha = 0f)))),
                    )
                }
                }
            }
        }
    }
}

private typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** One page of settings, opened from a line on its tab that shows [summary] (its current values). */
private class SettingsPage(
    val id: String,
    val title: String,
    val icon: Glyph,
    val summary: String,
    val content: @Composable () -> Unit,
)

/** Pages listed together on one card under a small heading. */
private class PageGroup(val title: String, val pages: List<SettingsPage>)

private class SettingsTab(
    /** The few settings changed most, shown on the tab itself. */
    val essentials: @Composable () -> Unit,
    val groups: List<PageGroup>,
) {
    val pages: List<SettingsPage> get() = groups.flatMap { it.pages }
}

private fun onOff(on: Boolean, what: String) = if (on) what else "No ${what.replaceFirstChar { it.lowercase() }}"

private fun settingsTabs(
    s: LauncherSettings,
    onChange: Change,
    actions: SettingsActions,
    apps: List<AppInfo>,
    rotationOn: Boolean,
    weatherPlace: String?,
): List<SettingsTab> {
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    val mindfulCount = apps.count { it.key in s.mindfulApps }
    val sources = listOf(s.searchCalculator, s.searchContacts, s.searchCalendar, s.searchSettings, s.searchShortcuts, s.searchQuickActions, s.searchWikipedia, s.webSearchFallback).count { it }
    return listOf(
        SettingsTab(
            essentials = { HomeEssentials(s, onChange) },
            groups = listOf(
                PageGroup(
                    "More",
                    listOf(
                        SettingsPage("layout", "Layout & pages", GlyphNewPage, listOf(
                            "${paddingWord(s.edgePadding)} padding",
                            onOff(s.showPageIndicator, "Page dots"),
                            if (s.loopPages) "Endless" else if (s.lockLayout) "Locked" else "",
                        ).filter { it.isNotEmpty() }.joinToString(" · ")) { HomeLayoutPage(s, onChange) },
                        SettingsPage("dock", "Dock", GlyphDock, listOf(
                            if (s.dockSlots == 0) "Hidden" else "${dockBackgroundName(s.dockBackground)} background",
                            onOff(s.showDockLabels, "Names"),
                        ).joinToString(" · ")) { HomeDockPage(s, onChange) },
                        SettingsPage("bar", "Search bar", GlyphSearch, if (!s.homeSearchBar) "Off" else listOf(
                            homeBarStyleWord(s), homeBarPositionWord(s.homeBarPosition), s.webEngine.label,
                        ).joinToString(" · ")) { SearchBarSections(listOf("一", "二", "三"), s, onChange) },
                        SettingsPage("widgets", "Widgets & reset", GlyphWidget, "Add a widget, or start the home screen over") { HomeWidgetsPage(actions) },
                    ),
                ),
            ),
        ),
        SettingsTab(
            essentials = { DrawerEssentials(s, onChange) },
            groups = listOf(
                PageGroup(
                    "More",
                    listOf(
                        SettingsPage("list", "Sorting & extras", GlyphGrid, listOf(
                            if (s.drawerSuggested == SuggestedApps.OFF) "No suggested row" else "Suggested: ${suggestedName(s.drawerSuggested)}",
                            onOff(s.drawerNewDot, "New-app dots"),
                        ).joinToString(" · ")) { DrawerListPage(s, onChange) },
                        SettingsPage("look", "Look", GlyphWallpaper, listOf(
                            "${drawerBackgroundName(s.drawerBackground)} card",
                            "${animationName(s.drawerAnimation)} in",
                        ).joinToString(" · ")) { DrawerLookPage(s, onChange) },
                        SettingsPage("tabs", "Tabs", GlyphApp, listOf(
                            if (s.drawerTabs.isEmpty()) "No tabs of your own" else "${s.drawerTabs.size} of your own",
                            if (s.drawerCategories) "Categories" else "",
                        ).filter { it.isNotEmpty() }.joinToString(" · ")) { DrawerTabsSection("一", s, onChange, apps) },
                        SettingsPage("apps", "Hidden & private", GlyphHidden, listOf(
                            if (hiddenCount == 0) "No hidden apps" else "$hiddenCount hidden",
                            onOff(s.privateTab, "Private tab"),
                        ).joinToString(" · ")) { DrawerAppsPage(s, onChange, apps) },
                        SettingsPage("search", "Search bar", GlyphSearch, positionName(s.searchBarPosition) +
                            if (s.searchBarPosition != SearchBarPosition.HIDDEN && s.autoOpenKeyboard) " · Keyboard opens" else "") { DrawerSearchPage(s, onChange) },
                    ),
                ),
            ),
        ),
        SettingsTab(
            essentials = { GestureRows("Main gestures", GESTURES.take(3), s, onChange, apps) },
            groups = listOf(
                PageGroup(
                    "More",
                    listOf(
                        SettingsPage("more", "More gestures", GlyphPinchOut,
                            GESTURES.drop(3).count { it.get(s) != GestureAction.NONE }.let { n -> if (n == 0) "Pinch, two fingers, Home button" else "$n set · Pinch, two fingers, Home" },
                        ) { GestureRows("More gestures", GESTURES.drop(3), s, onChange, apps) },
                        SettingsPage("notch", "Notch taps", GlyphNotch, if (s.notchTaps) "On in every app" else "Off") { NotchPage(s, onChange) },
                    ),
                ),
            ),
        ),
        SettingsTab(
            essentials = {},
            groups = listOf(
                PageGroup(
                    "Look",
                    listOf(
                        SettingsPage("icons", "Icons & folders", GlyphApp, listOf(
                            shapeName(s.iconShape), "${s.iconSizeDp} dp", if (s.iconPack.isEmpty()) "No icon pack" else "Icon pack",
                        ).joinToString(" · ")) { IconsPage(s, onChange) },
                        SettingsPage("accent", "Accent colour", GlyphColour, accentName(s.accent)) { AccentPage(s, onChange) },
                        SettingsPage("font", "Label font", GlyphFont, listOf(
                            fontName(s.labelFont), "Size ${labelSizeName(s.labelSize)}", onOff(s.labelShadow, "Shadow"),
                        ).joinToString(" · ")) { LabelFontPage(s, onChange) },
                        SettingsPage("motion", "Motion", GlyphMotion, "${speedName(s.animationSpeed)} · ${effectName(s.pageEffect)} pages") { MotionPage(s, onChange) },
                    ),
                ),
                PageGroup(
                    "Everyday",
                    listOf(
                        SettingsPage("search", "Search", GlyphSearch, "Apps + $sources more · " + if (s.searchHistory) "History on" else "History off") { SearchPage(s, onChange, actions) },
                        SettingsPage("wallpaper", "Wallpaper", GlyphWallpaper, listOf(
                            if (s.wallpaperDim == 0) "No dim" else "Dim ${s.wallpaperDim}%", onOff(s.topShade, "Top shade"), if (rotationOn) "Rotating" else "",
                        ).filter { it.isNotEmpty() }.joinToString(" · ")) { WallpaperPage(s, onChange) },
                        SettingsPage("weather", "Weather", GlyphWeather, weatherPlace ?: "Choose a place") { WeatherSection("一") },
                        SettingsPage("mindful", "Mindful pause", GlyphPause, if (mindfulCount == 0) "Off" else "$mindfulCount app${if (mindfulCount == 1) "" else "s"} · ${s.mindfulSeconds} seconds") { MindfulPage(s, onChange, apps) },
                        SettingsPage("dots", "Dots & shortcuts", GlyphDots, "Dots: ${dotName(s.notificationDots)}") { DotsPage(s, onChange) },
                    ),
                ),
                PageGroup(
                    "Keep safe",
                    listOf(
                        SettingsPage("backup", "Backup & import", GlyphBackup, listOf("Back up, import", onOff(s.hideStatusBar, "Hidden status bar").takeIf { s.hideStatusBar } ?: "").filter { it.isNotEmpty() }.joinToString(" · ")) { BackupPage(s, onChange, actions) },
                    ),
                ),
            ),
        ),
    )
}

/** A tab's pages as one card of lines; each line shows the page's current values and opens it. */
@Composable
private fun PageGroupCard(group: PageGroup, onOpen: (SettingsPage) -> Unit) {
    GroupLabel(group.title)
    PlainCard {
        group.pages.forEach { p -> ActionRow(p.title, p.summary, { onOpen(p) }, icon = p.icon) }
    }
}

// ---- Home ----

@Composable
private fun HomeEssentials(s: LauncherSettings, onChange: Change) {
    if (LocalSettingsQuery.current.isNotBlank()) {
        Section("", "Home screen grid", icon = GlyphGrid) {
            StepperRow("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, onValue = { v -> onChange { it.copy(gridColumns = v) } })
            StepperRow("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, onValue = { v -> onChange { it.copy(gridRows = v) } })
            StepperRow(if (s.dockSlots == 0) "Dock hidden" else "Dock icons", s.dockSlots, LauncherSettings.DOCK_RANGE, onValue = { v -> onChange { it.copy(dockSlots = v) } })
            SwitchRow("App names", "", s.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } }
        }
        return
    }
    GroupLabel("Essentials")
    PlainCard(tiles = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
            MiniStepperTile("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, Modifier.weight(1f)) { v -> onChange { it.copy(gridColumns = v) } }
            MiniStepperTile("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, Modifier.weight(1f)) { v -> onChange { it.copy(gridRows = v) } }
            MiniStepperTile(if (s.dockSlots == 0) "No dock" else "Dock icons", s.dockSlots, LauncherSettings.DOCK_RANGE, Modifier.weight(1f)) { v -> onChange { it.copy(dockSlots = v) } }
        }
    }) {
        SwitchRow("App names on home", "", s.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } }
    }
}

@Composable
private fun HomeLayoutPage(s: LauncherSettings, onChange: Change) {
    Section("", "Layout & pages", icon = GlyphGrid) {
        EnumSegments("Edge padding", s.edgePadding, ::paddingName) { v -> onChange { it.copy(edgePadding = v) } }
        SwitchRow("Lock layout", "No moving icons by accident", s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } }
        SwitchRow("Page dots", "", s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } }
        SwitchRow("Endless pages", "Swipe round from the last page to the first", s.loopPages) { v -> onChange { it.copy(loopPages = v) } }
    }
}

@Composable
private fun HomeDockPage(s: LauncherSettings, onChange: Change) {
    Section("", "Dock", icon = GlyphDock) {
        EnumSegments("Background", s.dockBackground, ::dockBackgroundName) { v -> onChange { it.copy(dockBackground = v) } }
        SwitchRow("Dock app names", "", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
        SwitchRow("Divider", "", s.dockDivider) { v -> onChange { it.copy(dockDivider = v) } }
    }
}

@Composable
private fun HomeWidgetsPage(actions: SettingsActions) {
    var confirmReset by remember { mutableStateOf(false) }
    Section("", "Widgets & reset", icon = GlyphWidget) {
        ActionRow("Add a widget", "Android widgets and Kirie clock", actions.openWidgets, icon = GlyphAdd)
        ActionRow("Reset home screen", "Clears icons, folders, widgets", { confirmReset = true }, danger = true, icon = GlyphReset)
    }
    if (confirmReset) {
        ConfirmDialog(
            title = "Reset home screen?",
            message = "Every icon, folder and widget is removed from the home screen and dock. Your apps stay installed and in the drawer.",
            confirm = "Reset",
            onConfirm = {
                confirmReset = false
                actions.resetLayout()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

// ---- Drawer ----

@Composable
private fun DrawerEssentials(s: LauncherSettings, onChange: Change) {
    Essentials("App drawer basics") {
        StepperRow("Drawer columns", s.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE, onValue = { v -> onChange { it.copy(drawerColumns = v) } })
        EnumSegments("Style", s.drawerStyle, ::styleName) { v -> onChange { it.copy(drawerStyle = v) } }
        EnumSegments("Sort", s.drawerSort, ::sortName) { v -> onChange { it.copy(drawerSort = v) } }
    }
}

@Composable
private fun DrawerListPage(s: LauncherSettings, onChange: Change) {
    Section("", "Sorting & extras", icon = GlyphGrid) {
        EnumSegments("Suggested", s.drawerSuggested, ::suggestedName, description = "A row of apps above the list") { v -> onChange { it.copy(drawerSuggested = v) } }
        SwitchRow("Mark new apps", "A dot before apps installed in the last 3 days until you open them", s.drawerNewDot) { v -> onChange { it.copy(drawerNewDot = v) } }
        if (s.drawerSort == DrawerSort.A_TO_Z && s.drawerStyle != DrawerStyle.PAGED) {
            SwitchRow("A–Z scrubber", "Slide along the letters to jump", s.drawerScrubber) { v -> onChange { it.copy(drawerScrubber = v) } }
        }
        if (s.drawerSort == DrawerSort.A_TO_Z && s.drawerStyle == DrawerStyle.LIST) {
            SwitchRow("Letter headers", "A, B, C… above each group of apps", s.drawerLetterHeaders) { v -> onChange { it.copy(drawerLetterHeaders = v) } }
        }
    }
}

@Composable
private fun DrawerLookPage(s: LauncherSettings, onChange: Change) {
    Section("", "Look", icon = GlyphWallpaper) {
        EnumSegments("Card", s.drawerBackground, ::drawerBackgroundName, description = drawerCardNote(s.drawerBackground)) { v ->
            onChange { it.copy(drawerBackground = v) }
        }
        if (s.drawerBackground != DrawerBackground.PAPER) {
            StepperRow(
                if (s.drawerBackground == DrawerBackground.CLEAR) "Dim" else "Opacity",
                s.drawerOpacity, LauncherSettings.DRAWER_OPACITY_RANGE,
                onValue = { v -> onChange { it.copy(drawerOpacity = v) } }, step = 10, unit = "%",
            )
        }
        if (s.drawerBackground != DrawerBackground.CLEAR) {
            EnumSegments("Corners", s.drawerCorners, ::drawerCornersName) { v -> onChange { it.copy(drawerCorners = v) } }
        }
        DotsRow("Tint", DrawerTint.entries, s.drawerTint, ::tintName, { v -> onChange { it.copy(drawerTint = v) } }) { tint, _, colors ->
            when (tint) {
                DrawerTint.NONE -> {
                    drawCircle(colors.line, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                    drawLine(colors.line, androidx.compose.ui.geometry.Offset(size.width * 0.2f, size.height * 0.8f), androidx.compose.ui.geometry.Offset(size.width * 0.8f, size.height * 0.2f), 1.5.dp.toPx())
                }
                DrawerTint.ACCENT -> drawCircle(colors.accent)
                else -> drawCircle(androidx.compose.ui.graphics.Color(tint.color))
            }
        }
        if (s.drawerBackground != DrawerBackground.PAPER) {
            SwitchRow(
                "Blur behind",
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) "Soften the wallpaper under the card" else "Needs Android 12 or newer",
                s.drawerBlur,
            ) { v -> onChange { it.copy(drawerBlur = v) } }
        }
        EnumSegments("Open", s.drawerAnimation, ::animationName, description = "How the drawer comes in") { v -> onChange { it.copy(drawerAnimation = v) } }
        if (s.drawerStyle != DrawerStyle.LIST) {
            EnumSegments("Icon size", s.drawerIconSize, ::drawerIconSizeName) { v -> onChange { it.copy(drawerIconSize = v) } }
            EnumSegments("Row spacing", s.drawerSpacing, ::drawerSpacingName) { v -> onChange { it.copy(drawerSpacing = v) } }
            SwitchRow("App names", "Show labels under icons", s.drawerLabels) { v -> onChange { it.copy(drawerLabels = v) } }
        }
    }
}

@Composable
private fun DrawerAppsPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var editingHidden by remember { mutableStateOf(false) }
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    Section("", "Hidden & private", note = "Long-press an app in the drawer to hide it, pin it to the top or put it in a folder.", icon = GlyphApp) {
        ActionRow("Hidden apps", "", { editingHidden = true }, value = if (hiddenCount == 0) "None" else "$hiddenCount hidden", icon = GlyphHidden)
        SwitchRow("Private tab", "Hidden apps in a tab at the end of the drawer", s.privateTab, icon = GlyphLock) { v -> onChange { it.copy(privateTab = v) } }
        if (s.privateTab) {
            val secure = remember { ScreenLock.isSecure(context) }
            SwitchRow(
                "Ask to unlock",
                if (secure) "Fingerprint, face or screen lock each time the drawer opens" else "Set a screen lock in Android settings first",
                s.privateLock && secure,
                enabled = secure,
            ) { v -> onChange { it.copy(privateLock = v) } }
        }
        if (s.pinnedApps.isNotEmpty()) {
            ActionRow("Unpin all", "", { onChange { it.copy(pinnedApps = emptyList()) } }, value = "${s.pinnedApps.size} pinned", icon = GlyphPin)
        }
        DrawerFoldersRow(s, onChange)
    }
    if (editingHidden) {
        HiddenAppsDialog(apps, s.hiddenApps, onToggle = { app, hide ->
            onChange { it.copy(hiddenApps = if (hide) it.hiddenApps + app.key else it.hiddenApps - app.key) }
        }, onDismiss = { editingHidden = false })
    }
}

@Composable
private fun DrawerSearchPage(s: LauncherSettings, onChange: Change) {
    Section("", "Search bar", icon = GlyphSearch) {
        EnumSegments("Position", s.searchBarPosition, ::positionName, description = if (s.searchBarPosition == SearchBarPosition.HIDDEN) "Shows only when you search from home" else "") { v -> onChange { it.copy(searchBarPosition = v) } }
        if (s.searchBarPosition != SearchBarPosition.HIDDEN) SwitchRow("Open keyboard", "Type as soon as the drawer opens", s.autoOpenKeyboard) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
    }
}

// ---- Gestures ----

private class GestureSetting(
    val gesture: Gesture,
    val label: String,
    val icon: Glyph,
    val get: (LauncherSettings) -> GestureAction,
    val set: (LauncherSettings, GestureAction) -> LauncherSettings,
)

private val GESTURES = listOf(
    GestureSetting(Gesture.SWIPE_UP, "Swipe up", GlyphSwipeUp, { it.swipeUpAction }, { s, v -> s.copy(swipeUpAction = v) }),
    GestureSetting(Gesture.SWIPE_DOWN, "Swipe down", GlyphSwipeDown, { it.swipeDownAction }, { s, v -> s.copy(swipeDownAction = v) }),
    GestureSetting(Gesture.DOUBLE_TAP, "Double tap", GlyphDoubleTap, { it.doubleTapAction }, { s, v -> s.copy(doubleTapAction = v) }),
    GestureSetting(Gesture.PINCH_IN, "Pinch in", GlyphPinchIn, { it.pinchInAction }, { s, v -> s.copy(pinchInAction = v) }),
    GestureSetting(Gesture.PINCH_OUT, "Pinch out", GlyphPinchOut, { it.pinchOutAction }, { s, v -> s.copy(pinchOutAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_UP, "Two fingers up", GlyphTwoUp, { it.twoFingerUpAction }, { s, v -> s.copy(twoFingerUpAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_DOWN, "Two fingers down", GlyphTwoDown, { it.twoFingerDownAction }, { s, v -> s.copy(twoFingerDownAction = v) }),
    GestureSetting(Gesture.HOME_BUTTON, "Home button again", GlyphGesture, { it.homeButtonAction }, { s, v -> s.copy(homeButtonAction = v) }),
)

/**
 * A picker row per gesture in [list]. As essentials (the tab itself) they sit on a plain card;
 * on a page they get a section with the note on where pinches work.
 */
@Composable
private fun GestureRows(title: String, list: List<GestureSetting>, s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        onPauseOrDispose { }
    }
    var picking by remember { mutableStateOf<GestureSetting?>(null) }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val needsService = list.any { g -> g.get(s).needsAccessibility }

    val rows: @Composable () -> Unit = {
        list.forEach { g ->
            val action = g.get(s)
            PickerRow(
                g.label,
                GestureAction.entries,
                action,
                name = ::gestureName,
                description = if (action == GestureAction.OPEN_APP) {
                    s.gestureApps[g.gesture]?.let { appsByKey[it]?.label }?.let { "Opens $it" } ?: "Choose an app"
                } else if (g.gesture == Gesture.HOME_BUTTON) {
                    "Pressing Home while already on the home page"
                } else {
                    ""
                },
                onSelect = { v ->
                    onChange { g.set(it, v) }
                    if (v == GestureAction.OPEN_APP) picking = g
                },
                icon = g.icon,
            )
        }
        if (needsService && !serviceOn) {
            LinkRow("Turn on Kirie gestures", "Lock, Recents, Screenshot and Power menu need Accessibility", warn = true) {
                SystemActions.openAccessibilitySettings(context)
            }
        }
    }
    if (list.first().gesture == Gesture.SWIPE_UP) {
        Essentials(title, rows)
    } else {
        Section("", title, note = "Pinches and two-finger swipes work anywhere on the home screen, even over icons.", icon = GlyphGesture, rows = rows)
    }

    picking?.let { g ->
        AppPickerDialog(
            title = "${g.label} opens",
            apps = apps,
            selected = s.gestureApps[g.gesture],
            onPick = { app -> onChange { it.copy(gestureApps = it.gestureApps + (g.gesture to app.key)) } },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun NotchPage(s: LauncherSettings, onChange: Change) {
    Section(
        "",
        "Notch taps",
        note = "Tap the notch (the camera cutout at the top of the screen) once, twice or three times. " +
            "A single tap waits a moment only when a longer tap is set. Pulling down there still opens notifications.",
        icon = GlyphNotch,
    ) {
        NotchTapRows(s, onChange)
    }
}

// ---- Extras ----

@Composable
private fun IconsPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
    val iconNote = buildString {
        if (packs.isEmpty()) append("No icon packs installed; any ADW or Nova pack works. ")
        append("To rename one app or change its icon, long-press it and tap Edit.")
    }
    Section("", "Icons & folders", note = iconNote, icon = GlyphApp) {
        StepperRow(
            "Icon size", s.iconSizeDp, LauncherSettings.ICON_SIZE_RANGE,
            step = LauncherSettings.ICON_SIZE_STEP, unit = "dp",
            onValue = { v -> onChange { it.copy(iconSizeDp = v) } },
        )
        DotsRow("Shape", IconShape.entries, s.iconShape, ::shapeName, { v -> onChange { it.copy(iconShape = v) } }) { shape, chosen, colors ->
            val path = IconRenderer.path(if (shape == IconShape.SYSTEM) IconShape.SQUIRCLE else shape, size.minDimension).asComposePath()
            val tint = if (chosen) colors.accent else colors.muted
            when {
                shape == IconShape.SYSTEM -> drawPath(path, tint, style = Stroke(1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                chosen -> drawPath(path, tint)
                else -> drawPath(path, tint, style = Stroke(1.4.dp.toPx()))
            }
        }
        val packOptions = listOf("") + packs.map { it.packageName }
        PickerRow(
            "Icon pack",
            packOptions,
            s.iconPack.takeIf { it in packOptions } ?: "",
            name = { pkg -> packs.firstOrNull { it.packageName == pkg }?.label ?: "None" },
            onSelect = { v -> onChange { it.copy(iconPack = v) } },
            enabled = packs.isNotEmpty(),
        )
        val themedSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        SwitchRow(
            "Themed icons",
            if (themedSupported) "Ink on paper, where apps offer it" else "Needs Android 13 or newer",
            s.themedIcons && themedSupported,
            enabled = themedSupported,
        ) { v -> onChange { it.copy(themedIcons = v) } }
        EnumSegments("Folders", s.folderPreview, { when (it) { FolderPreviewStyle.GRID -> "Grid"; FolderPreviewStyle.STACK -> "Stack"; FolderPreviewStyle.BIG -> "First app" } }) { v ->
            onChange { it.copy(folderPreview = v) }
        }
        EnumSegments(
            "Folder plate",
            s.folderFill,
            { when (it) { FolderFill.FROSTED -> "Frost"; FolderFill.PAPER -> "Paper"; FolderFill.ACCENT -> "Accent"; FolderFill.INK -> "Ink"; FolderFill.CLEAR -> "None" } },
            description = "Folders follow the icon shape",
        ) { v -> onChange { it.copy(folderFill = v) } }
    }
}

@Composable
private fun AccentPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val autoNote = when {
        s.accent != Accent.WALLPAPER -> null
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> "Auto takes the accent from your wallpaper."
        else -> "Auto needs Android 12 or newer; Kirie uses red until then."
    }
    Section("", "Accent colour", note = autoNote, icon = GlyphColour) {
        AccentPreviewRow(accentColor(context, s.accent, dark))
        DotsRow("Accent", Accent.entries, s.accent, ::accentName, { v -> onChange { it.copy(accent = v) } }) { accent, _, _ ->
            if (accent == Accent.WALLPAPER) {
                // Auto: a ring of every accent, since the colour comes from the wallpaper.
                val all = Accent.entries.filter { it != Accent.WALLPAPER }
                val sweep = 360f / all.size
                all.forEachIndexed { i, a -> drawArc(accentColor(context, a, dark), -90f + i * sweep, sweep, useCenter = true) }
            } else {
                drawCircle(accentColor(context, accent, dark))
            }
        }
    }
}

@Composable
private fun LabelFontPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    Section("", "Label font", icon = GlyphFont) {
        LabelPreviewRow(s, accentColor(context, s.accent, dark))
        EnumSegments("Font", s.labelFont, ::fontName) { v -> onChange { it.copy(labelFont = v) } }
        EnumSegments("Size", s.labelSize, ::labelSizeName) { v -> onChange { it.copy(labelSize = v) } }
        DotsRow("Colour", LabelColor.entries, s.labelColor, ::labelColorName, { v -> onChange { it.copy(labelColor = v) } }) { c, _, colors ->
            if (c == LabelColor.AUTO) {
                // Half white, half ink.
                drawArc(Color(LabelColor.WHITE.argb), 90f, 180f, useCenter = true)
                drawArc(Color(LabelColor.INK.argb), -90f, 180f, useCenter = true)
            } else {
                drawCircle(Color(c.argb))
            }
            drawCircle(colors.line, style = Stroke(1.dp.toPx()))
        }
        SwitchRow("Shadow", "", s.labelShadow) { v -> onChange { it.copy(labelShadow = v) } }
    }
}

@Composable
private fun MotionPage(s: LauncherSettings, onChange: Change) {
    Section("", "Motion", icon = GlyphMotion) {
        EnumSegments("Animation", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } }
        EnumSegments("Opening apps", s.openAnimation, ::openAnimationName, description = "How an app's window appears when you tap its icon") { v -> onChange { it.copy(openAnimation = v) } }
        PickerRow("Page effect", PageEffect.entries, s.pageEffect, ::effectName, { v -> onChange { it.copy(pageEffect = v) } })
    }
}

@Composable
private fun DotsPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    var dotsAllowed by remember { mutableStateOf(NotificationStore.isAccessGranted(context)) }
    var shortcutsAllowed by remember { mutableStateOf(ShortcutRepository(context).hasPermission()) }
    LifecycleResumeEffect(Unit) {
        dotsAllowed = NotificationStore.isAccessGranted(context)
        shortcutsAllowed = ShortcutRepository(context).hasPermission()
        onPauseOrDispose { }
    }
    Section("", "Notification dots", note = if (dotsAllowed) "Long-press an app to preview its newest notification." else null, icon = GlyphDots) {
        EnumSegments("Dots", s.notificationDots, ::dotName) { v -> onChange { it.copy(notificationDots = v) } }
        if (s.notificationDots != DotStyle.OFF && !dotsAllowed) {
            LinkRow("Allow notification access", "Needed to see which apps have news", warn = true) {
                SystemActions.openNotificationAccess(context)
            }
        }
    }

    if (shortcutsAllowed) {
        Section("", "App shortcuts", note = "Long-press an app for its shortcuts. Tap the pin beside one to put it on the home screen.", icon = GlyphShortcut, rows = null)
    } else {
        Section("", "App shortcuts", icon = GlyphShortcut) {
            LinkRow("Make Kirie your home app", "Android only shares shortcuts with it", warn = true) {
                SystemActions.openDefaultHomeSettings(context)
            }
        }
    }
}

@Composable
private fun SearchPage(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchContacts = granted) }
        if (!granted) android.widget.Toast.makeText(context, "Kirie can't search contacts without permission", android.widget.Toast.LENGTH_SHORT).show()
    }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchCalendar = granted) }
        if (!granted) android.widget.Toast.makeText(context, "Kirie can't search your calendar without permission", android.widget.Toast.LENGTH_SHORT).show()
    }
    val searchNote = if (s.searchWikipedia) "Apps are always searched. With Wikipedia on, what you type (3+ letters) is also sent to Wikipedia; everything else stays on your phone."
    else "Apps are always searched. Everything stays on your phone, except web searches you choose to open."
    Section("", "Search", note = searchNote, icon = GlyphSearch) {
        SwitchRow("Calculator & units", "12*7, 10 km to mi, 72 f to c", s.searchCalculator) { v -> onChange { it.copy(searchCalculator = v) } }
        SwitchRow("Contacts", "", s.searchContacts) { v ->
            if (v && !SearchProviders.hasContactsPermission(context)) askContacts.launch(android.Manifest.permission.READ_CONTACTS)
            else onChange { it.copy(searchContacts = v) }
        }
        SwitchRow("Calendar", "Upcoming events by title or place", s.searchCalendar) { v ->
            if (v && !SearchProviders.hasCalendarPermission(context)) askCalendar.launch(android.Manifest.permission.READ_CALENDAR)
            else onChange { it.copy(searchCalendar = v) }
        }
        SwitchRow("Android settings", "Wi‑Fi, Bluetooth, Battery…", s.searchSettings) { v -> onChange { it.copy(searchSettings = v) } }
        SwitchRow("App shortcuts", "Needs Kirie as home app", s.searchShortcuts) { v -> onChange { it.copy(searchShortcuts = v) } }
        SwitchRow("Quick actions", "Call, text, e-mail, open links, timers, alarms", s.searchQuickActions) { v -> onChange { it.copy(searchQuickActions = v) } }
        SwitchRow("Wikipedia", "Articles and short descriptions, online", s.searchWikipedia) { v -> onChange { it.copy(searchWikipedia = v) } }
        SwitchRow("Search the web", "", s.webSearchFallback) { v -> onChange { it.copy(webSearchFallback = v) } }
        PickerRow("Engine", WebEngine.entries, s.webEngine, { it.label }, { v -> onChange { it.copy(webEngine = v) } })
    }

    Section("", "Search history", icon = GlyphHistory) {
        SwitchRow("Remember searches", "", s.searchHistory) { v -> onChange { it.copy(searchHistory = v) } }
        ActionRow("Clear history", "", {
            actions.clearSearchHistory()
            android.widget.Toast.makeText(context, "Search history cleared", android.widget.Toast.LENGTH_SHORT).show()
        })
    }
}

@Composable
private fun WallpaperPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    Section("", "Wallpaper", icon = GlyphWallpaper) {
        PickerRow(
            "Dim wallpaper",
            LauncherSettings.WALLPAPER_DIMS,
            s.wallpaperDim,
            name = { if (it == 0) "Off" else "$it%" },
            onSelect = { v -> onChange { it.copy(wallpaperDim = v) } },
            description = "Darker behind home, so icons stand out",
        )
        SwitchRow("Top shade", "A soft fade behind the status bar", s.topShade) { v -> onChange { it.copy(topShade = v) } }
        LinkRow("Change wallpaper", icon = GlyphWallpaper) { SystemActions.pickWallpaper(context) }
    }
    WallpaperRotationSection("")
}

@Composable
private fun MindfulPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    var choosingMindful by remember { mutableStateOf(false) }
    val count = apps.count { it.key in s.mindfulApps }
    Section("", "Mindful pause", note = "A short countdown and how often you opened the app today. You can still open it, or put the phone down.", icon = GlyphPause) {
        ActionRow("Pause before opening", "", { choosingMindful = true }, value = if (count == 0) "None" else "$count app${if (count == 1) "" else "s"}")
        if (count > 0) {
            PickerRow("Pause length", LauncherSettings.MINDFUL_SECONDS, s.mindfulSeconds, { "$it seconds" }, { v -> onChange { it.copy(mindfulSeconds = v) } })
            PickerRow(
                "Daily limit",
                LauncherSettings.MINDFUL_LIMITS,
                s.mindfulDailyLimit,
                { if (it == 0) "None" else "$it opens" },
                { v -> onChange { it.copy(mindfulDailyLimit = v) } },
                description = if (s.mindfulDailyLimit == 0) "" else "Past it, the pause is longer. Counts each app on its own.",
            )
        }
    }
    if (choosingMindful) {
        AppSwitchDialog(
            title = "Mindful pause",
            description = "These apps open after a short pause.",
            apps = apps,
            chosen = s.mindfulApps,
            onText = "Pause first",
            offText = "Opens at once",
            onToggle = { app, on -> onChange { it.copy(mindfulApps = if (on) it.mindfulApps + app.key else it.mindfulApps - app.key) } },
            onDismiss = { choosingMindful = false },
        )
    }
}

@Composable
private fun BackupPage(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    Section(
        "",
        "Backup & import",
        note = "Import reads backups from Kirie, Nova Launcher, Lawnchair and other Android launchers, and shows what's inside before anything changes.",
        icon = GlyphBackup,
    ) {
        ActionRow("Back up now", "Settings, home screen, widgets and app edits", actions.backup, icon = GlyphBackup)
        ActionRow("Import a backup", "From Kirie or another launcher", actions.restore, icon = GlyphRestore)
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed, icon = GlyphApp)
    }
    Section("", "System", icon = GlyphSystem) {
        SwitchRow("Hide status bar", "Swipe down from the top to see it", s.hideStatusBar, icon = GlyphStatusBar) { v -> onChange { it.copy(hideStatusBar = v) } }
        LinkRow("Default home app", icon = GlyphHome) { SystemActions.openDefaultHomeSettings(context) }
    }
}

private fun paddingWord(v: EdgePadding) = when (v) {
    EdgePadding.NONE -> "No"; EdgePadding.SMALL -> "Small"; EdgePadding.MEDIUM -> "Medium"; EdgePadding.LARGE -> "Large"
}

private fun homeBarPositionWord(v: HomeBarPosition) = when (v) {
    HomeBarPosition.TOP -> "Top"; HomeBarPosition.ABOVE_DOCK -> "Above dock"; HomeBarPosition.BELOW_DOCK -> "Below dock"
}

private fun homeBarStyleWord(s: LauncherSettings) = s.homeBarStyle.name.lowercase().replaceFirstChar { it.uppercase() } + " style"

private fun shapeName(v: IconShape) = when (v) {
    IconShape.SYSTEM -> "Phone"; IconShape.CIRCLE -> "Circle"; IconShape.SQUIRCLE -> "Squircle"
    IconShape.ROUNDED -> "Rounded"; IconShape.SQUARE -> "Square"; IconShape.TEARDROP -> "Drop"
}

private fun labelColorName(v: LabelColor) = when (v) {
    LabelColor.WHITE -> "White"; LabelColor.WASHI -> "Washi"; LabelColor.INK -> "Ink"; LabelColor.VERMILION -> "Vermilion"
    LabelColor.AUTO -> "Auto: ink on light wallpapers, white on dark"
}

private fun dotName(v: DotStyle) = when (v) {
    DotStyle.OFF -> "Off"; DotStyle.DOT -> "Dot"; DotStyle.COUNT -> "Count"
}

private class NotchTapSetting(
    val label: String,
    val get: (LauncherSettings) -> NotchAction,
    val set: (LauncherSettings, NotchAction) -> LauncherSettings,
)

private val NOTCH_TAPS = listOf(
    NotchTapSetting("Tap once", { it.notchSingleTap }, { s, v -> s.copy(notchSingleTap = v) }),
    NotchTapSetting("Tap twice", { it.notchDoubleTap }, { s, v -> s.copy(notchDoubleTap = v) }),
    NotchTapSetting("Tap three times", { it.notchTripleTap }, { s, v -> s.copy(notchTripleTap = v) }),
)

/**
 * Notch taps: an action for one, two and three taps on the notch, in any app. The switch alone
 * isn't enough; Kirie's accessibility service must also be on, so this checks for it each time
 * settings comes back into view and offers the setup guide until it is.
 */
@Composable
private fun NotchTapRows(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        SwitchRow("Notch taps", "Needs Android 9 or newer", checked = false, enabled = false) {}
        return
    }
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        if (serviceOn) showSetup = false
        onPauseOrDispose { }
    }

    val description = when {
        !s.notchTaps -> "Off"
        serviceOn -> "On in every app"
        else -> "One more step: allow Kirie in Accessibility"
    }
    SwitchRow("Notch taps", description, s.notchTaps) { on ->
        onChange { it.copy(notchTaps = on) }
        if (on && !serviceOn) showSetup = true
    }
    if (s.notchTaps && !serviceOn) {
        LinkRow("Finish setup", "Two minutes, once. Shows each step", warn = true) { showSetup = true }
    }
    NOTCH_TAPS.forEach { t ->
        PickerRow(
            t.label,
            NotchAction.entries,
            t.get(s),
            name = ::notchActionName,
            onSelect = { v -> onChange { t.set(it, v) } },
            enabled = s.notchTaps,
        )
    }
    if (showSetup) {
        NotchSetupDialog(
            onOpenAccessibility = { SystemActions.openAccessibilitySettings(context) },
            onOpenAppInfo = { SystemActions.openKirieAppInfo(context) },
            onDismiss = { showSetup = false },
        )
    }
}

private fun notchActionName(action: NotchAction): String = when (action) {
    NotchAction.NONE -> "Nothing"
    NotchAction.TORCH -> "Torch"
    NotchAction.SCREENSHOT -> "Screenshot"
    NotchAction.LOCK_SCREEN -> "Lock screen"
    NotchAction.NOTIFICATIONS -> "Notifications"
    NotchAction.QUICK_SETTINGS -> "Quick settings"
    NotchAction.RECENTS -> "Recent apps"
}

private fun paddingName(v: EdgePadding) = when (v) {
    EdgePadding.NONE -> "None"; EdgePadding.SMALL -> "S"; EdgePadding.MEDIUM -> "M"; EdgePadding.LARGE -> "L"
}





private fun openAnimationName(v: dev.kirie.launcher.data.OpenAnimation) = when (v) {
    dev.kirie.launcher.data.OpenAnimation.REVEAL -> "From icon"
    dev.kirie.launcher.data.OpenAnimation.ZOOM -> "Zoom"
    dev.kirie.launcher.data.OpenAnimation.SYSTEM -> "Android"
}

private fun dockBackgroundName(v: DockBackground) = when (v) {
    DockBackground.NONE -> "None"; DockBackground.PAPER -> "Paper"; DockBackground.TRANSLUCENT -> "Clear"
    DockBackground.GLASS -> "Glass"; DockBackground.INK -> "Ink"
}

private fun sortName(v: DrawerSort) = when (v) {
    DrawerSort.A_TO_Z -> "A–Z"; DrawerSort.MOST_USED -> "Used"; DrawerSort.RECENT -> "Recent"; DrawerSort.NEWEST -> "New"; DrawerSort.COLOUR -> "Colour"
}

private fun styleName(v: DrawerStyle) = when (v) {
    DrawerStyle.GRID -> "Grid"; DrawerStyle.LIST -> "List"; DrawerStyle.PAGED -> "Pages"
}

private fun drawerBackgroundName(v: DrawerBackground) = when (v) {
    DrawerBackground.PAPER -> "Paper"; DrawerBackground.TRANSLUCENT -> "Glass"
    DrawerBackground.INK -> "Ink"; DrawerBackground.CLEAR -> "Clear"
}

private fun drawerCardNote(v: DrawerBackground) = when (v) {
    DrawerBackground.PAPER -> "Solid paper"
    DrawerBackground.TRANSLUCENT -> "See-through paper"
    DrawerBackground.INK -> "Dark sumi sheet"
    DrawerBackground.CLEAR -> "Dimmed wallpaper"
}

private fun suggestedName(v: SuggestedApps) = when (v) {
    SuggestedApps.OFF -> "Off"; SuggestedApps.MOST_USED -> "Most used"; SuggestedApps.RECENT -> "Recent"; SuggestedApps.FOR_NOW -> "For now"
}

private fun animationName(v: DrawerAnimation) = when (v) {
    DrawerAnimation.RISE -> "Rise"; DrawerAnimation.SLIDE -> "Slide"; DrawerAnimation.FADE -> "Fade"; DrawerAnimation.ZOOM -> "Zoom"
}

private fun tintName(v: DrawerTint) = when (v) {
    DrawerTint.NONE -> "None"; DrawerTint.ACCENT -> "Accent"; DrawerTint.SAKURA -> "Sakura"; DrawerTint.MATCHA -> "Matcha"
    DrawerTint.INDIGO -> "Indigo"; DrawerTint.KINCHA -> "Gold"; DrawerTint.SUMI -> "Sumi"
}

private fun drawerCornersName(v: DrawerCorners) = when (v) {
    DrawerCorners.SQUARE -> "Square"; DrawerCorners.SOFT -> "Soft"; DrawerCorners.ROUND -> "Round"
}

private fun drawerIconSizeName(v: DrawerIconSize) = when (v) {
    DrawerIconSize.SAME -> "As home"; DrawerIconSize.SMALL -> "S"; DrawerIconSize.MEDIUM -> "M"; DrawerIconSize.LARGE -> "L"
}

private fun drawerSpacingName(v: DrawerSpacing) = when (v) {
    DrawerSpacing.COMPACT -> "Tight"; DrawerSpacing.NORMAL -> "Normal"; DrawerSpacing.AIRY -> "Airy"
}

private fun positionName(v: SearchBarPosition) = when (v) {
    SearchBarPosition.TOP -> "Top"; SearchBarPosition.BOTTOM -> "Bottom"; SearchBarPosition.HIDDEN -> "Hidden"
}

private fun labelSizeName(v: LabelSize) = when (v) {
    LabelSize.SMALL -> "S"; LabelSize.MEDIUM -> "M"; LabelSize.LARGE -> "L"
}

private fun speedName(v: AnimationSpeed) = when (v) {
    AnimationSpeed.RELAXED -> "Relaxed"; AnimationSpeed.NORMAL -> "Normal"; AnimationSpeed.BRISK -> "Brisk"
}

private fun effectName(v: PageEffect) = when (v) {
    PageEffect.SLIDE -> "Slide"; PageEffect.FOLD -> "Fold"; PageEffect.FADE -> "Fade"
    PageEffect.STACK -> "Card stack"; PageEffect.ZOOM -> "Zoom out"; PageEffect.SWING -> "Swing"
}

private fun gestureName(action: GestureAction): String = when (action) {
    GestureAction.NONE -> "Nothing"
    GestureAction.OPEN_DRAWER -> "App drawer"
    GestureAction.SEARCH -> "Search"
    GestureAction.NOTIFICATIONS -> "Notifications"
    GestureAction.QUICK_SETTINGS -> "Quick settings"
    GestureAction.LOCK_SCREEN -> "Lock screen"
    GestureAction.RECENTS -> "Recent apps"
    GestureAction.WIDGETS -> "Widgets"
    GestureAction.KIRIE_SETTINGS -> "Kirie settings"
    GestureAction.OPEN_APP -> "Open an app"
    GestureAction.TORCH -> "Torch"
    GestureAction.SCREENSHOT -> "Screenshot"
    GestureAction.POWER_MENU -> "Power menu"
    GestureAction.NEXT_WALLPAPER -> "Next wallpaper"
}

private fun accentName(v: Accent) = when (v) {
    Accent.VERMILION -> "Red"; Accent.INDIGO -> "Indigo"; Accent.MATCHA -> "Matcha"
    Accent.SAKURA -> "Sakura"; Accent.KINCHA -> "Gold"; Accent.WALLPAPER -> "Auto"
}

private fun fontName(v: LabelFont) = when (v) {
    LabelFont.SYSTEM -> "Phone"; LabelFont.GOTHIC -> "Gothic"; LabelFont.MINCHO -> "Mincho"
}

/** A round "×" that closes settings. */
/** Magnifier in the header: opens the settings search. */
@Composable
private fun SearchButton(onClick: () -> Unit) {
    val ink = KirieTheme.colors.ink
    Box(
        Modifier
            .size(44.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Search settings", onClick = onClick)
            .semantics { contentDescription = "Search settings" },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(17.dp)) {
            val w = size.width
            val st = 1.8.dp.toPx()
            drawCircle(ink, w * 0.33f, androidx.compose.ui.geometry.Offset(w * 0.42f, w * 0.42f), style = androidx.compose.ui.graphics.drawscope.Stroke(st))
            drawLine(ink, androidx.compose.ui.geometry.Offset(w * 0.67f, w * 0.67f), androidx.compose.ui.geometry.Offset(w * 0.94f, w * 0.94f), st, androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

/** The search pill that replaces the tabs while searching; it takes the focus when it opens. */
@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val shape = RoundedCornerShape(22.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
        textStyle = TextStyle(fontFamily = Gothic, fontSize = 15.sp, color = colors.ink),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus),
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(shape)
                    .background(colors.well)
                    .padding(start = 16.dp, end = 4.dp),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search settings", style = TextStyle(fontFamily = Gothic, fontSize = 15.sp, color = colors.muted))
                    inner()
                }
                TextAction("Done", onDone)
            }
        },
    )
}

/** The header while a page is open: a back arrow, the tab's name over the page's, and close. */
@Composable
private fun PageHeader(tabName: String, title: String, onBack: () -> Unit, onClose: () -> Unit) {
    val colors = KirieTheme.colors
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .offset(x = (-10).dp)
                .size(44.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Back to $tabName", onClick = onBack)
                .semantics { contentDescription = "Back to $tabName" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
                val w = 1.8.dp.toPx()
                val x = size.width * 0.68f
                drawLine(colors.ink, androidx.compose.ui.geometry.Offset(x, size.height * 0.1f), androidx.compose.ui.geometry.Offset(size.width * 0.28f, size.height * 0.5f), w, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(colors.ink, androidx.compose.ui.geometry.Offset(size.width * 0.28f, size.height * 0.5f), androidx.compose.ui.geometry.Offset(x, size.height * 0.9f), w, androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
        Column(Modifier.weight(1f).offset(x = (-6).dp)) {
            Text(tabName, style = TextStyle(fontFamily = Gothic, fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 0.5.sp, color = colors.muted))
            Text(
                title,
                maxLines = 1,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 25.sp, color = colors.ink),
            )
        }
        CloseButton(onClose)
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val ink = KirieTheme.colors.ink
    Box(
        Modifier
            .size(44.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Close settings", onClick = onClick)
            .semantics { contentDescription = "Close settings" },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(14.dp)) {
            val w = 1.8.dp.toPx()
            drawLine(ink, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(size.width, size.height), w, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(ink, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(0f, size.height), w, androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}
