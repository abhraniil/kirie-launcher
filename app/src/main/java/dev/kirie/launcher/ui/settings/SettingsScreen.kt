package dev.kirie.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.flow.drop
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

/** The floating bar with the tabs and the search button. */
private val BAR_HEIGHT = 60.dp
private val BAR_MARGIN = 10.dp

/** Screens at least this tall show the previews. */
private const val PREVIEW_FROM_HEIGHT_DP = 600

/**
 * Kirie settings, full screen, made like an editor: a live preview that stays where it is, a strip
 * of topics under it, and only the chosen topic's few controls below, which can also be swiped
 * from one topic to the next. There are no pages to go into, so nothing is ever more than two taps
 * away. The four tabs and the search float on glass at the bottom; the search looks everywhere.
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
    val tabs = settingsTabs(settings, onChange, actions, apps)
    var tab by remember { mutableIntStateOf(place.tab.coerceIn(tabs.indices)) }
    // Kept here, so each tab stays at its topic when another one shows.
    val pagers = tabs.mapIndexed { i, t ->
        val pager = rememberPagerState(initialPage = t.topics.indexOfFirst { it.id == place.topicOf(i) }.coerceAtLeast(0)) { t.topics.size }
        LaunchedEffect(pager) {
            snapshotFlow { pager.currentPage }.drop(1).collect { place.saveTopic(i, t.topics[it].id) }
        }
        pager
    }
    // What's typed in the settings search, or null when it is closed.
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = search != null) { search = null }

    fun showTab(i: Int) {
        tab = i
        place.tab = i
    }

    val colourful = settings.settingsTheme == SettingsTheme.AUTO
    val source = rememberGlassSource()
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource(source).settingsBackdrop(colourful)) {
            ScreenColumn {
                Crossfade(if (search != null) SEARCH else tab, animationSpec = KirieMotion.effects(), label = "settings-header") { shown ->
                    if (shown == SEARCH) SearchHeader(search.orEmpty(), onQuery = { search = it }, onDone = { search = null })
                    else SettingsHeader(tabs[shown].label.title, backLabel = "Close settings", onBack = onClose)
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
                        SettingsList(rememberScrollState(), Modifier.imePadding()) {
                            SearchResults(search.orEmpty(), tabs) { t, topic ->
                                search = null
                                showTab(t)
                                scope.launch { pagers[t].scrollToPage(topic) }
                            }
                        }
                    } else {
                        TabEditor(tabs[shown].topics, pagers[shown], place)
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = search == null,
            enter = fadeIn(KirieMotion.effects()) + slideInVertically(KirieMotion.spatial()) { it / 2 },
            exit = fadeOut(KirieMotion.effects()) + slideOutVertically(KirieMotion.effects()) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { FloatingBar(source, tabs, tab, ::showTab, onSearch = { search = "" }) }
    }
}

/** One tab: the preview, the topics, and the chosen topic's controls. */
@Composable
private fun TabEditor(topics: List<SettingsTopic>, pager: PagerState, place: SettingsPlace) {
    val scope = rememberCoroutineScope()
    fun goTo(i: Int) {
        if (i >= 0) scope.launch { pager.animateScrollToPage(i) }
    }
    // On a screen too low for both (split screen) there is no preview, so the controls have room.
    val roomy = LocalConfiguration.current.screenHeightDp >= PREVIEW_FROM_HEIGHT_DP
    val preview = topics[pager.currentPage].preview?.key?.takeIf { roomy }
    Column(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = preview,
            transitionSpec = { fadeIn(KirieMotion.effects()) togetherWith fadeOut(KirieMotion.effects()) using SizeTransform { _, _ -> spring(dampingRatio = 1f, stiffness = 500f) } },
            label = "settings-preview",
        ) { key ->
            val shown = topics.firstOrNull { it.preview?.key == key }?.preview
            if (key != null && shown != null) {
                Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    shown.content { id -> goTo(topics.indexOfFirst { it.id == id }) }
                }
            } else {
                Spacer(Modifier.fillMaxWidth())
            }
        }
        // Where it is heading, so a chip lights up at once when it is tapped.
        TopicChips(topics, pager.targetPage, ::goTo)
        HorizontalPager(pager, Modifier.weight(1f), key = { topics[it].id }) { i ->
            val topic = topics[i]
            SettingsList(rememberKeptScroll(place, topic.id), bottomRoom = BAR_HEIGHT + BAR_MARGIN) {
                CompositionLocalProvider(LocalPageTitle provides topic.title) { topic.content() }
            }
        }
    }
}

/** The tabs and the search button, on glass over the end of the screen, in reach of the thumb. */
@Composable
private fun FloatingBar(source: GlassSource, tabs: List<SettingsTab>, tab: Int, onTab: (Int) -> Unit, onSearch: () -> Unit) {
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
                .clickable(role = Role.Button, onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Search, contentDescription = "Search settings", tint = KirieTheme.colors.ink, modifier = Modifier.size(24.dp)) }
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

/** Every topic to choose from until something is typed, then each matching row, ready to use. */
@Composable
private fun SearchResults(query: String, tabs: List<SettingsTab>, onOpen: (tab: Int, topic: Int) -> Unit) {
    if (query.isBlank()) {
        tabs.forEachIndexed { t, tab ->
            GroupLabel(tab.label.title)
            TwoUp(tab.topics.mapIndexed { i, topic -> { modifier -> TopicTile(topic.icon, topic.title, modifier) { onOpen(t, i) } } })
        }
        return
    }
    val hits = remember { SearchHits() }
    val nothingFound by remember { derivedStateOf { hits.nothingFound } }
    if (nothingFound) {
        Text("Nothing found", style = titleStyle(), modifier = Modifier.padding(start = 16.dp, top = 32.dp))
        Text("Try another word, such as “icons” or “dock”.", style = supportingStyle(), modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp))
    }
    CompositionLocalProvider(LocalSettingsQuery provides query, LocalSearchHits provides hits) {
        tabs.forEach { t -> t.topics.forEach { it.content() } }
    }
    Spacer(Modifier.height(16.dp))
}
