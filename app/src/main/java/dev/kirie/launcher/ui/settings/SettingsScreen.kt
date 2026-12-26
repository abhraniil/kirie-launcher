package dev.kirie.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.roundToInt

/** Things settings can ask the rest of Kirie to do (open other screens, change the layout). */
class SettingsActions(
    /** Leaves settings for the widget picker. */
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

/** How the person's apps are used, by app key, so the drawer's picture can be in the drawer's order. */
@Immutable
class AppUsage(val launchCounts: Map<String, Int> = emptyMap(), val lastUsed: Map<String, Long> = emptyMap())

/** What the screen shows: a tab's front page ([topic] null), one of its topics, or the search. */
private data class Shown(val tab: Int, val topic: String?, val searching: Boolean = false)

/** The room kept under the phone at the usual text size: a title and up to four controls. */
private val CONTROLS_HEIGHT = 256.dp

/** Space over and under the phone. */
private val PHONE_MARGIN = 8.dp

/** On a tablet a larger phone would only push its controls away. */
private val LARGEST_PHONE = 640.dp

/** From this width, on a screen that isn't tall, the phone stands beside its page (tablets, open foldables). */
private val WIDE = 600.dp

/** With less room than this for the phone (split screen, very large text) there is none. */
private val SMALLEST_PHONE = 200.dp

/** How small a long page can make the phone before the page scrolls. */
private val SQUEEZED_PHONE = 156.dp

/**
 * Kirie settings, full screen. A live phone stands in the middle and stays there; under it are the
 * ways into the tab's topics, or the chosen topic's few controls. The four tabs stay at the end of
 * every screen and are the way back too. A topic with more controls than usual gets its room from
 * the phone, which then stands a little smaller, so pages rarely scroll. Each control writes
 * straight to [LauncherSettings] through [onChange].
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    /** Where to open (where it was last left), kept up to date from here. */
    place: SettingsPlace,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
    modifier: Modifier = Modifier,
    actions: SettingsActions = SettingsActions(),
    apps: List<AppInfo> = emptyList(),
    usage: AppUsage = AppUsage(),
) = KirieSettingsTheme(settings.settingsTheme) {
    val tabs = settingsTabs(settings, onChange, actions, apps, usage)
    var tab by remember { mutableIntStateOf(place.tab.coerceIn(tabs.indices)) }
    // The id of the topic each tab shows, or null for its front page.
    val open = remember {
        mutableStateListOf<String?>().apply {
            tabs.forEachIndexed { i, t -> add(place.topicOf(i)?.takeIf { id -> t.topics.any { it.id == id } }) }
        }
    }
    // What's typed in the settings search, or null when it is closed.
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    val sheets = remember { SheetHost() }

    fun show(i: Int, topic: String?) {
        search = null
        sheets.sheet?.onDismiss?.invoke()
        tab = i
        place.tab = i
        open[i] = topic
        place.saveTopic(i, topic)
    }

    BackHandler(enabled = search != null || open[tab] != null) {
        if (search != null) search = null
        else show(tab, tabs[tab].topics.firstOrNull { it.id == open[tab] }?.parent)
    }

    CompositionLocalProvider(LocalSheetHost provides sheets) {
        Column(modifier.fillMaxSize().background(KirieTheme.colors.ground)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Pages(
                    tabs = tabs,
                    shown = Shown(tab, open[tab], search != null),
                    place = place,
                    query = search.orEmpty(),
                    onQuery = { search = it },
                    onOpen = ::show,
                )
                SheetLayer(sheets)
            }
            NavBar(
                tabs.map { it.label }, tab,
                onSelect = { i -> show(i, if (i == tab || search != null) null else open[i]) },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 640.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(bottom = 2.dp),
            )
        }
    }
}

/** Everything over the tabs: the phone, and the page under it. */
@Composable
private fun Pages(
    tabs: List<SettingsTab>,
    shown: Shown,
    place: SettingsPlace,
    query: String,
    onQuery: (String) -> Unit,
    onOpen: (tab: Int, topic: String?) -> Unit,
) {
    val topic = tabs[shown.tab].topics.firstOrNull { it.id == shown.topic }
    // How tall each page's own content is, once it has been laid out.
    val heights = remember { mutableStateMapOf<Shown, Dp>() }
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        contentAlignment = Alignment.TopCenter,
    ) {
        val room = maxHeight - PHONE_MARGIN * 2
        val wide = maxWidth >= WIDE && maxWidth > maxHeight * 0.75f
        // Beside its page the phone always stands: with the home screen where a page has no picture.
        val preview = (if (shown.searching) null else if (topic != null) topic.preview else tabs[shown.tab].preview) ?: if (wide) tabs[0].preview else null
        // Beside the phone there is room for the search button.
        val full = if (wide) minOf(room, (maxWidth / 2 - 64.dp) / PHONE_ASPECT, LARGEST_PHONE)
        else minOf(room - CONTROLS_HEIGHT * density.fontScale.coerceIn(1f, 1.3f), (maxWidth - 104.dp) / PHONE_ASPECT, LARGEST_PHONE)
        val roomy = full >= SMALLEST_PHONE
        val fits = if (wide) full else heights[shown]?.let { room - it } ?: full
        val height = if (preview == null || !roomy) 0.dp else fits.coerceIn(minOf(full, SQUEEZED_PHONE), full)
        val tall = animateDpAsState(height, spring(dampingRatio = 1f, stiffness = 420f), label = "phone")

        PhoneAndPage(wide, phone = {
            if (roomy) {
                Phone(
                    preview,
                    ring = shown.topic?.substringBefore('/'),
                    onPart = { id -> onOpen(shown.tab, id) },
                    // Read while laying out, so only the phone moves with each frame.
                    modifier = Modifier.fillMaxWidth().layout { measurable, constraints ->
                        val margin = PHONE_MARGIN.toPx() * (tall.value / full).coerceIn(0f, 1f)
                        val h = (tall.value.toPx() + margin * 2).roundToInt()
                        val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                        layout(placeable.width, h) { placeable.place(0, 0) }
                    },
                )
            }
        }) { modifier ->
            AnimatedContent(
                targetState = shown,
                transitionSpec = { fadeIn(KirieMotion.effects()) togetherWith fadeOut(KirieMotion.effects()) using null },
                label = "settings-page",
                modifier = modifier.clipToBounds(),
            ) { page ->
                val measured = Modifier.onSizeChanged { heights[page] = with(density) { it.height.toDp() } }
                val current = tabs[page.tab].topics.firstOrNull { it.id == page.topic }
                val withPhone = roomy && (wide || (if (current != null) current.preview else tabs[page.tab].preview) != null)
                when {
                    page.searching -> SearchPage(query, onQuery, tabs, onOpen)
                    current != null -> PageList(rememberKeptScroll(place, current.id), measured, middle = wide) {
                        PageTitle(current.title, large = !withPhone)
                        CompositionLocalProvider(LocalPageTitle provides current.title) { current.content { id -> onOpen(page.tab, id) } }
                    }
                    else -> PageList(rememberKeptScroll(place, "tab-${page.tab}"), measured, middle = wide) {
                        val t = tabs[page.tab]
                        if (!withPhone) PageTitle(t.label.title, large = true)
                        if (t.front != null) t.front.invoke { id -> onOpen(page.tab, id) }
                        else TopicTiles(t.topics.filter { it.parent == null }) { it.onTile?.invoke() ?: onOpen(page.tab, it.id) }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = shown.topic == null && !shown.searching,
            enter = fadeIn(KirieMotion.effects()),
            exit = fadeOut(KirieMotion.effects()),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = PHONE_MARGIN, end = 2.dp),
        ) {
            IconButton({ onQuery("") }) {
                Icon(Icons.Outlined.Search, contentDescription = "Search settings", tint = KirieTheme.colors.ink, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/** The phone over its page, or on a [wide] screen beside it. */
@Composable
private fun PhoneAndPage(wide: Boolean, phone: @Composable () -> Unit, page: @Composable (Modifier) -> Unit) {
    if (wide) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { phone() }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { page(Modifier.widthIn(max = 480.dp).fillMaxSize()) }
        }
    } else {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            phone()
            page(Modifier.weight(1f))
        }
    }
}

/** The phone in the middle. Between two pages with the same picture only the mark on it changes. */
@Composable
private fun Phone(preview: TopicPreview?, ring: String?, onPart: (String) -> Unit, modifier: Modifier) {
    // The picture stays while the phone closes.
    val last = remember { arrayOfNulls<TopicPreview>(1) }
    val picture = preview ?: last[0]
    last[0] = picture
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        Crossfade(picture?.key, animationSpec = KirieMotion.effects(), label = "settings-preview") { key ->
            // An outgoing picture is no longer kept up to date, so it goes at once and the new one fades in.
            Box(Modifier.fillMaxHeight().padding(vertical = PHONE_MARGIN).aspectRatio(PHONE_ASPECT, matchHeightConstraintsFirst = true)) {
                if (picture != null && picture.key == key) picture.content(ring, onPart)
            }
        }
    }
}

/** A page's name: small over its controls when the phone is above, else like a screen's own title. */
@Composable
private fun PageTitle(title: String, large: Boolean) {
    Text(
        title,
        textAlign = if (large) TextAlign.Center else TextAlign.Start,
        style = TextStyle(
            fontFamily = Brand,
            fontWeight = if (large) FontWeight.SemiBold else FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            color = KirieTheme.colors.ink,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (large) 48.dp else 4.dp)
            .padding(top = if (large) 19.dp else 8.dp, bottom = if (large) 18.dp else 2.dp)
            .semantics { heading() },
    )
}

/** A page under the phone. Once scrolled, rows fade out at its top instead of being cut. */
@Composable
private fun PageList(scroll: ScrollState, measured: Modifier = Modifier, middle: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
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
            // The rows' own height, not the height of the room they have: that would keep a small phone small.
            .wrapContentHeight(if (middle) Alignment.CenterVertically else Alignment.Top)
            .then(measured)
            .padding(horizontal = 24.dp)
            .padding(bottom = 4.dp),
        content = content,
    )
}

/** The search field and what it finds; the field takes the focus when it opens. */
@Composable
private fun SearchPage(query: String, onQuery: (String) -> Unit, tabs: List<SettingsTab>, onOpen: (tab: Int, topic: String?) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column {
        SearchField(query, "Search settings", onQuery, Modifier.padding(horizontal = 20.dp, vertical = 10.dp).focusRequester(focus))
        // Above the keyboard, so the last results can be scrolled to.
        Box(Modifier.weight(1f).imePadding()) {
            PageList(rememberScrollState()) { SearchResults(query, tabs, onOpen) }
        }
    }
}

/** Every topic to choose from until something is typed, then each matching row, ready to use. */
@Composable
private fun SearchResults(query: String, tabs: List<SettingsTab>, onOpen: (tab: Int, topic: String?) -> Unit) {
    if (query.isBlank()) {
        tabs.forEachIndexed { t, tab ->
            GroupLabel(tab.label.title)
            tab.topics.filter { it.parent == null }.forEach { topic ->
                NavRow(topic.title, icon = topic.icon) { topic.onTile?.invoke() ?: onOpen(t, topic.id) }
            }
        }
        return
    }
    val hits = remember { SearchHits() }
    val nothingFound by remember { derivedStateOf { hits.nothingFound } }
    if (nothingFound) {
        Text("Nothing found", style = titleStyle(), modifier = Modifier.padding(start = 4.dp, top = 24.dp))
        Text("Try another word, such as “icons” or “dock”.", style = supportingStyle(), modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp))
    }
    CompositionLocalProvider(LocalSettingsQuery provides query, LocalSearchHits provides hits) {
        tabs.forEachIndexed { i, t ->
            CompositionLocalProvider(LocalTabTitle provides t.label.name) {
                t.topics.forEach { it.content { id -> onOpen(i, id) } }
                if (t.front != null) Section("Home app", keywords = "default launcher") { DefaultHomeRow() }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
}
