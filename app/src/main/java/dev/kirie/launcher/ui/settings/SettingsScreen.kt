package dev.kirie.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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

/** Stands for the search results where a tab's number is expected. */
private const val SEARCH = -1

/** How much of the way back a page follows the back gesture before it is let go. */
private const val BACK_PEEK = 0.4f

/** The floating bar with the tabs and the search button. */
private val BAR_HEIGHT = 60.dp
private val BAR_MARGIN = 10.dp

/** Screens at least this tall keep a page's preview in place while its settings scroll. */
private const val PIN_FROM_HEIGHT_DP = 600

/**
 * Kirie settings, full screen: four tabs with their settings right there, and a few lines that open
 * a page of their own for the subjects with many options. A live preview stays in place above the
 * settings that change it. The search looks through every tab and page.
 * Each control writes straight to [LauncherSettings] through [onChange].
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    /** Where to open (where it was last left), kept up to date from here. */
    place: SettingsPlace,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: SettingsActions = SettingsActions(),
    apps: List<AppInfo> = emptyList(),
) = KirieSettingsTheme(settings.accent, settings.settingsTheme) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val rotationStore = remember { RotationStore(context.applicationContext) }
    val rotation by remember { rotationStore.changes() }.collectAsState(initial = rotationStore.config() to rotationStore.status())
    val weather by remember { WeatherRepository.init(context) }.state.collectAsStateWithLifecycle()
    val weatherPlace = if (weather.useLocation) "Your location" else weather.place?.name
    val tabs = settingsTabs(settings, onChange, actions, apps, rotation.first.enabled, weatherPlace)

    var tab by remember { mutableIntStateOf(place.tab.coerceIn(tabs.indices)) }
    // The open page's id, or null while only the tabs show. A page that no longer exists is dropped.
    var pageId by remember { mutableStateOf(place.page?.takeIf { id -> tabs.any { t -> t.pages.any { it.id == id } } }) }
    // What's typed in the settings search, or null when it is closed.
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    // 0 while only the tabs show, 1 with a page fully open. Read only while drawing.
    val pageShown = remember { Animatable(if (pageId == null) 0f else 1f) }

    fun showTab(i: Int) {
        tab = i
        place.tab = i
    }
    fun openPage(id: String) {
        // Opened by hand, a page starts at its top.
        if (pageId != id) place.saveScroll(SettingsPlace.pageKey(id), 0)
        pageId = id
        place.page = id
        scope.launch { pageShown.animateTo(1f, KirieMotion.spatial()) }
    }
    fun closePage() {
        place.page = null
        scope.launch {
            // Opening a page again cancels this, so the page is only dropped once it is gone.
            pageShown.animateTo(0f, KirieMotion.effects())
            pageId = null
        }
    }

    BackHandler(enabled = search != null) { search = null }
    PredictiveBackHandler(enabled = search == null && pageId != null) { events ->
        // From where the page is now, in case it was still moving.
        val from = pageShown.value
        try {
            events.collect { pageShown.snapTo(from * (1f - it.progress * BACK_PEEK)) }
            closePage()
        } catch (e: CancellationException) {
            // The gesture was called off: the page springs back.
            scope.launch { pageShown.animateTo(1f, KirieMotion.spatial()) }
            throw e
        }
    }

    val page = pageId?.let { id -> tabs.firstNotNullOfOrNull { t -> t.pages.firstOrNull { it.id == id } } }

    val colourful = settings.settingsTheme == SettingsTheme.AUTO
    Box(modifier.fillMaxSize().settingsBackdrop(colourful)) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -0.08f * size.width * pageShown.value
                    alpha = (1f - pageShown.value).coerceIn(0f, 1f)
                }
                // Under an open page: not there for TalkBack.
                .then(if (page != null) Modifier.clearAndSetSemantics { } else Modifier),
        ) {
            TabsLayer(
                place = place,
                colourful = colourful,
                tabs = tabs,
                tab = tab,
                onTab = ::showTab,
                search = search,
                onSearch = { search = it },
                onOpenPage = { p ->
                    // From the search: the page belongs to a tab, and back should lead there.
                    if (search != null) {
                        search = null
                        showTab(tabs.indexOfFirst { t -> t.pages.any { it.id == p.id } }.coerceAtLeast(0))
                    }
                    openPage(p.id)
                },
                onClose = onClose,
            )
        }
        if (page != null) {
            key(page.id) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = 0.3f * size.width * (1f - pageShown.value)
                            alpha = (pageShown.value * 1.5f).coerceIn(0f, 1f)
                        }
                        .settingsBackdrop(colourful)
                        // Taps never reach the tabs underneath.
                        .pointerInput(Unit) { }
                        .semantics { paneTitle = page.title },
                ) {
                    ScreenColumn {
                        SettingsHeader(page.title, backLabel = "Back", onBack = ::closePage)
                        SettingsBody(rememberKeptScroll(place, SettingsPlace.pageKey(page.id)), page.preview) {
                            CompositionLocalProvider(LocalPageTitle provides page.title) { page.content() }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The chosen tab's settings under a header, with the tabs and the search button on glass over the
 * bottom, in reach of the thumb; or the search field and what it finds.
 */
@Composable
private fun TabsLayer(
    place: SettingsPlace,
    colourful: Boolean,
    tabs: List<SettingsTab>,
    tab: Int,
    onTab: (Int) -> Unit,
    search: String?,
    onSearch: (String?) -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
    onClose: () -> Unit,
) {
    // Kept here, so each tab is where it was left when coming back to it.
    val scrolls = tabs.indices.map { rememberKeptScroll(place, SettingsPlace.tabKey(it)) }
    val source = rememberGlassSource()
    Box(Modifier.fillMaxSize()) {
        // The backdrop again, so the glass has something behind it everywhere.
        Box(Modifier.fillMaxSize().glassSource(source).settingsBackdrop(colourful)) {
            ScreenColumn {
                Crossfade(search != null, animationSpec = KirieMotion.effects(), label = "settings-header") { searching ->
                    if (searching) SearchHeader(search.orEmpty(), onQuery = onSearch, onDone = { onSearch(null) })
                    else SettingsHeader("Settings", backLabel = "Close settings", onBack = onClose)
                }
                AnimatedContent(
                    targetState = if (search != null) SEARCH else tab,
                    transitionSpec = {
                        // The new tab comes from the side it is on; the search results only fade.
                        val from = if (initialState == SEARCH || targetState == SEARCH) 0 else if (targetState > initialState) 1 else -1
                        ContentTransform(
                            targetContentEnter = slideInHorizontally(KirieMotion.spatial()) { from * it / 6 } + fadeIn(KirieMotion.effects()),
                            initialContentExit = slideOutHorizontally(KirieMotion.spatial()) { -from * it / 6 } + fadeOut(KirieMotion.effects()),
                            sizeTransform = null,
                        )
                    },
                    label = "settings-tab",
                    modifier = Modifier.weight(1f),
                ) { shown ->
                    if (shown == SEARCH) {
                        // Above the keyboard, so the last results can be scrolled to.
                        SettingsList(rememberScrollState(), Modifier.imePadding()) { SearchResults(search.orEmpty(), tabs, onOpenPage) }
                    } else {
                        val t = tabs[shown]
                        Column(Modifier.fillMaxSize()) {
                            SettingsBody(scrolls[shown], t.preview, underBar = true) { t.content(onOpenPage) }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = search == null,
            enter = fadeIn(KirieMotion.effects()) + slideInVertically(KirieMotion.spatial()) { it / 2 },
            exit = fadeOut(KirieMotion.effects()) + slideOutVertically(KirieMotion.effects()) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(horizontal = 16.dp)
                    .padding(bottom = BAR_MARGIN)
                    .widthIn(max = 520.dp)
                    .height(BAR_HEIGHT),
            ) {
                TabBar(tabs.map { it.label }, tab, onTab, Modifier.weight(1f).fillMaxHeight().glass(source, KirieShapes.Pill))
                Box(
                    Modifier
                        .size(BAR_HEIGHT)
                        .glass(source, CircleShape)
                        .clickable(role = Role.Button) { onSearch("") },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Search, contentDescription = "Search settings", tint = KirieTheme.colors.ink, modifier = Modifier.size(24.dp)) }
            }
        }
    }
}

/**
 * The [preview], which stays where it is, over the settings, which scroll. On a screen too low for
 * both (split screen) the preview scrolls along instead.
 */
@Composable
private fun ColumnScope.SettingsBody(
    scroll: ScrollState,
    preview: (@Composable () -> Unit)?,
    /** Leaves room at the end for the bar that floats over the tabs. */
    underBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    val pinned = LocalConfiguration.current.screenHeightDp >= PIN_FROM_HEIGHT_DP
    if (preview != null && pinned) Box(Modifier.padding(horizontal = 16.dp)) { preview() }
    SettingsList(scroll, Modifier.weight(1f), bottomRoom = if (underBar) BAR_HEIGHT + BAR_MARGIN else 0.dp) {
        if (preview != null && !pinned) preview()
        content()
    }
}

/** Fills the screen inside its insets; on a wide screen the column stays readable and centred. */
@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize(), content = content)
    }
}

/** A scrolling list of settings; once scrolled, rows fade out at its top instead of being cut. */
@Composable
private fun SettingsList(scroll: ScrollState, modifier: Modifier = Modifier, bottomRoom: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            // On a layer of its own, so the fade shows the backdrop and not a hole.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val edge = 20.dp.toPx()
                val gone = (scroll.value / edge).coerceIn(0f, 1f)
                if (gone > 0f) {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - gone), Color.Black), startY = 0f, endY = edge),
                        size = Size(size.width, edge),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp + bottomRoom),
        content = content,
    )
}

/** The search field in place of the header and tabs; it takes the focus when it opens. */
@Composable
private fun SearchHeader(query: String, onQuery: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 20.dp),
    ) {
        BackButton("Close search", onDone)
        SearchField(query, "Search settings", onQuery, Modifier.weight(1f).padding(start = 4.dp).focusRequester(focus))
    }
}

/** Every page to choose from until something is typed, then each matching row, ready to use. */
@Composable
private fun SearchResults(query: String, tabs: List<SettingsTab>, onOpenPage: (SettingsPage) -> Unit) {
    if (query.isBlank()) {
        tabs.forEach { t -> if (t.pages.isNotEmpty()) PageRows(t.pages, onOpenPage, title = t.label.name) }
        return
    }
    val hits = remember { SearchHits() }
    val nothingFound by remember { derivedStateOf { hits.nothingFound } }
    if (nothingFound) {
        Text("Nothing found", style = titleStyle(), modifier = Modifier.padding(start = 16.dp, top = 32.dp))
        Text("Try another word, such as “icons” or “dock”.", style = supportingStyle(), modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp))
    }
    CompositionLocalProvider(LocalSettingsQuery provides query, LocalSearchHits provides hits) {
        tabs.forEach { t ->
            t.content(onOpenPage)
            t.pages.forEach { it.content() }
        }
    }
    Spacer(Modifier.height(16.dp))
}
