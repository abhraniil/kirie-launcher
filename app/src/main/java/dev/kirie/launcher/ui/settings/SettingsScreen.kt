package dev.kirie.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.KirieMotion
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

/**
 * Kirie settings, full screen: four tabs, each with a few essentials and then lines that open a
 * page of their own. Keeping most options one tap away is what stops a tab from being a long wall
 * of switches. The search looks through every page.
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
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    // The open page's id, or null while only the tabs show.
    var pageId by rememberSaveable { mutableStateOf<String?>(null) }
    // What's typed in the settings search, or null when it is closed.
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    // 0 while only the tabs show, 1 with a page fully open. Read only while drawing.
    val pageShown = remember { Animatable(if (pageId == null) 0f else 1f) }

    fun openPage(id: String) {
        pageId = id
        scope.launch { pageShown.animateTo(1f, KirieMotion.spatial()) }
    }
    fun closePage() {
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

    val context = LocalContext.current
    val rotationStore = remember { RotationStore(context.applicationContext) }
    val rotation by remember { rotationStore.changes() }.collectAsState(initial = rotationStore.config() to rotationStore.status())
    val weather by remember { WeatherRepository.init(context) }.state.collectAsStateWithLifecycle()
    val weatherPlace = if (weather.useLocation) "Your location" else weather.place?.name
    val tabs = settingsTabs(settings, onChange, actions, apps, rotation.first.enabled, weatherPlace)
    val page = pageId?.let { id -> tabs.firstNotNullOfOrNull { t -> t.pages.firstOrNull { it.id == id } } }

    Box(modifier.fillMaxSize().background(KirieTheme.colors.ground)) {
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
                tabs = tabs,
                tab = tab,
                onTab = { tab = it },
                search = search,
                onSearch = { search = it },
                onOpenPage = { p ->
                    // From the search: the page belongs to a tab, and back should lead there.
                    if (search != null) {
                        search = null
                        tab = tabs.indexOfFirst { t -> t.pages.any { it.id == p.id } }.coerceAtLeast(0)
                    }
                    openPage(p.id)
                },
                onClose = onClose,
            )
        }
        if (page != null) {
            key(page.id) {
                val title = rememberCollapsingTitle()
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = 0.3f * size.width * (1f - pageShown.value)
                            alpha = (pageShown.value * 1.5f).coerceIn(0f, 1f)
                        }
                        .background(KirieTheme.colors.ground)
                        // Taps never reach the tabs underneath.
                        .pointerInput(Unit) { }
                        .semantics { paneTitle = page.title },
                ) {
                    ScreenColumn(Modifier.nestedScroll(title.connection)) {
                        SettingsHeader(page.title, title, backLabel = "Back", onBack = ::closePage)
                        SettingsList(rememberScrollState()) {
                            CompositionLocalProvider(LocalPageTitle provides page.title) { page.content() }
                        }
                    }
                }
            }
        }
    }
}

/** The header, the tabs and the chosen tab's settings; or the search field and what it finds. */
@Composable
private fun TabsLayer(
    tabs: List<SettingsTab>,
    tab: Int,
    onTab: (Int) -> Unit,
    search: String?,
    onSearch: (String?) -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
    onClose: () -> Unit,
) {
    val title = rememberCollapsingTitle()
    // Kept here, so each tab is where it was left when coming back to it.
    val scrolls = tabs.map { rememberScrollState() }
    ScreenColumn(Modifier.nestedScroll(title.connection)) {
        Crossfade(search != null, animationSpec = KirieMotion.effects(), label = "settings-header") { searching ->
            if (searching) {
                SearchHeader(search.orEmpty(), onQuery = onSearch, onDone = { onSearch(null) })
            } else {
                Column {
                    SettingsHeader("Settings", title, backLabel = "Close settings", onBack = onClose) {
                        IconButton(onClick = { onSearch("") }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search settings", tint = KirieTheme.colors.ink, modifier = Modifier.size(24.dp))
                        }
                    }
                    TabBar(tabs.map { it.label }, tab, onTab, Modifier.padding(horizontal = 20.dp))
                }
            }
        }
        AnimatedContent(
            targetState = if (search != null) SEARCH else tab,
            transitionSpec = {
                // The new tab comes from the side it is on; the search results only fade.
                val from = if (initialState == SEARCH || targetState == SEARCH) 0 else if (targetState > initialState) 1 else -1
                ContentTransform(
                    targetContentEnter = slideInHorizontally(KirieMotion.spatial()) { from * it / 6 } + fadeIn(KirieMotion.effects()),
                    initialContentExit = slideOutHorizontally(KirieMotion.spatial()) { -from * it / 6 } + fadeOut(KirieMotion.effects()),
                    // The space changes with the folding title, and must follow the finger exactly.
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
                SettingsList(scrolls[shown]) {
                    val t = tabs[shown]
                    t.essentials()
                    t.groups.forEach { PageRows(it, onOpenPage) }
                }
            }
        }
    }
}

/** Fills the screen inside its insets; on a wide screen the column stays readable and centred. */
@Composable
private fun ScreenColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier.widthIn(max = 640.dp).fillMaxSize(), content = content)
    }
}

/** A scrolling list of settings; once scrolled, rows fade out under the header instead of being cut. */
@Composable
private fun SettingsList(scroll: ScrollState, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val ground = KirieTheme.colors.ground
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            content = content,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(20.dp)
                .graphicsLayer { alpha = (scroll.value / 20.dp.toPx()).coerceIn(0f, 1f) }
                .background(Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)))),
        )
    }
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
        tabs.forEach { t -> PageRows(PageGroup(t.label.name, t.pages), onOpenPage) }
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
            t.essentials()
            t.pages.forEach { it.content() }
        }
    }
    Spacer(Modifier.height(16.dp))
}
