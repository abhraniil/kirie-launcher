package dev.kirie.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.common.Work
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
    /** How far that file is, and what the button says once it is saved. */
    val backupWork: Work = Work.IDLE,
    val backupDone: String = "Backup saved",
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

/** The room kept under a whole phone at the usual text size: a title and up to four controls. */
private val CONTROLS_HEIGHT = 256.dp

/** Space over and under the phone. */
private val PHONE_MARGIN = 8.dp

/** On a tablet a larger phone would only push its controls away. */
private val LARGEST_PHONE = 640.dp

/** How wide the phone of a close-up is where the heights of [Shot] count as they are. */
internal val SHOT_PHONE = 329.dp

/** The widest close-up; on a tablet it doesn't fill the page. */
private val LARGEST_SHOT = 400.dp

/** How much of the screen's width a close-up takes. */
private const val SHOT_WIDTH = 0.84f

/** From this width, on a screen that isn't tall, the phone stands beside its page (tablets, open foldables). */
private val WIDE = 600.dp

/** With less room than this for the phone (split screen, very large text) there is none. */
private val SMALLEST_PHONE = 200.dp

/** How small a long page can make a whole phone; under that it goes. For a close-up see [Shot.least]. */
private val SQUEEZED_PHONE = 172.dp

/** Over how much a phone that goes on past its view fades out, but over a quarter of the view at most. */
private val FADE = 56.dp

/** With less height than this over the tabs, rows stand closer together. */
private val SHORT = 600.dp

/**
 * Kirie settings, full screen. A live phone stands over each page and stays there: whole on a tab's
 * front page, and on a topic's page as a close-up of the part that the topic is about. Everything
 * about a topic is on its one page, with no dialogs or further pages behind it. The four tabs stay at
 * the end of every screen and are the way back too. A page that needs more room takes it from the
 * phone, so pages rarely scroll. Each control writes straight to [LauncherSettings] through [onChange].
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
    val page = remember { PageState() }
    val tabs = settingsTabs(settings, onChange, actions, apps, usage, page)
    var tab by remember { mutableIntStateOf(place.tab.coerceIn(tabs.indices)) }
    // The id of the topic each tab shows, or null for its front page.
    val open = remember {
        mutableStateListOf<String?>().apply {
            tabs.forEachIndexed { i, t -> add(place.topicOf(i)?.takeIf { id -> t.topics.any { it.id == id } }) }
        }
    }
    // What's typed in the settings search, or null when it is closed.
    var search by rememberSaveable { mutableStateOf<String?>(null) }

    fun show(i: Int, topic: String?) {
        search = null
        page.second = false
        tab = i
        place.tab = i
        open[i] = topic
        place.saveTopic(i, topic)
    }

    BackHandler(enabled = search != null || open[tab] != null) {
        if (search != null) search = null
        else show(tab, null)
    }

    // The keyboard covers the tabs, so over them the page gives way only to the rest of it.
    var tabsHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Column(modifier.fillMaxSize().background(KirieTheme.colors.ground)) {
        Pages(
            tabs = tabs,
            shown = Shown(tab, open[tab], search != null),
            place = place,
            query = search.orEmpty(),
            onQuery = { search = it },
            onOpen = ::show,
            modifier = Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(PaddingValues(bottom = tabsHeight)),
        )
        NavBar(
            tabs.map { it.label }, tab,
            onSelect = { i -> show(i, if (i == tab || search != null) null else open[i]) },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .onSizeChanged { tabsHeight = with(density) { it.height.toDp() } }
                .widthIn(max = 640.dp)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(bottom = 2.dp),
        )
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
    modifier: Modifier,
) {
    val topic = tabs[shown.tab].topics.firstOrNull { it.id == shown.topic }
    // How tall each page's own content is, once it has been laid out.
    val heights = remember { mutableStateMapOf<Shown, Dp>() }
    val density = LocalDensity.current
    // The keyboard takes the phone's place, so what is typed and found has room.
    val ime = WindowInsets.ime
    val typing by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    BoxWithConstraints(
        modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        contentAlignment = Alignment.TopCenter,
    ) {
        val room = maxHeight
        val wide = maxWidth >= WIDE && maxWidth > maxHeight * 0.75f
        // Beside its page the phone always stands: with the home screen where a page has no picture.
        val preview = (if (shown.searching) null else if (topic != null) topic.preview else tabs[shown.tab].preview) ?: if (wide) tabs[shown.tab].preview ?: tabs[0].preview else null
        val whole = if (wide) minOf(room - PHONE_MARGIN * 2, (maxWidth / 2 - 64.dp) / PHONE_ASPECT, LARGEST_PHONE)
        else minOf(room - PHONE_MARGIN * 2 - CONTROLS_HEIGHT * density.fontScale.coerceIn(1f, 1.3f), (maxWidth - 104.dp) / PHONE_ASPECT, LARGEST_PHONE)
        val roomy = whole >= SMALLEST_PHONE
        // The phone is laid out once, at the size of a close-up, and only drawn smaller when it shows whole.
        val phone = if (wide) whole * PHONE_ASPECT else minOf(maxWidth * SHOT_WIDTH, LARGEST_SHOT)
        // Beside the page there is room for all of it. What the last page showed stays while the phone goes.
        val lastShot = remember { arrayOf(Shot(Crop.WHOLE)) }
        val shot = if (wide) Shot(Crop.WHOLE) else preview?.shot ?: lastShot[0]
        lastShot[0] = shot

        val full = if (shot.crop == Crop.WHOLE) whole + PHONE_MARGIN * 2 else minOf(shot.height * (phone / SHOT_PHONE), room / 2)
        val least = minOf(full, if (shot.crop == Crop.WHOLE) SQUEEZED_PHONE else shot.least)
        val content = heights[shown]
        val view = when {
            preview == null || !roomy || (typing && !wide) -> 0.dp
            // A page that has to scroll anyway (every app, say) doesn't take the phone's room.
            wide || content == null || content > room -> full
            // Without a phone all of the page is in view, which beats a sliver of the phone and scrolling.
            room - content < least -> 0.dp
            else -> minOf(room - content, full)
        }
        val move = spring<Float>(dampingRatio = 1f, stiffness = 420f)
        val height by animateDpAsState(view, spring(dampingRatio = 1f, stiffness = 420f), label = "view")
        val scaleTo = if (shot.crop == Crop.WHOLE) (maxOf(view, least) - PHONE_MARGIN * 2) * PHONE_ASPECT / phone else 1f
        val scale by animateFloatAsState(scaleTo, move, label = "scale")
        val low by animateFloatAsState(if (shot.crop == Crop.BOTTOM) 1f else 0f, move, label = "end")

        // On an open foldable half the screen is narrow for a page, and more than the phone needs.
        PhoneAndPage(wide, if (maxWidth < 840.dp) 0.44f else 0.5f, phone = {
            if (roomy) PhoneView(phone, { height }, { scale }, { low }) {
                val part = { if (shot.crop == Crop.WHOLE) 1f else ((maxOf(height, least) - PHONE_MARGIN) * PHONE_ASPECT / phone).coerceAtMost(1f) }
                CompositionLocalProvider(LocalPhonePart provides part) { Phone(preview, shown.topic) { id -> onOpen(shown.tab, id) } }
            }
        }) { modifier ->
            CompositionLocalProvider(LocalShortPage provides (room < SHORT)) {
                AnimatedContent(
                    targetState = shown,
                    transitionSpec = { fadeIn(KirieMotion.effects()) togetherWith fadeOut(KirieMotion.effects()) using null },
                    label = "settings-page",
                    modifier = modifier.clipToBounds(),
                ) { page ->
                    // Until a page has come in, a finger on it was meant for the page before.
                    val here = transition.animateFloat({ tween(200) }, label = "page-ready") { if (it == EnterExitState.Visible) 1f else 0f }
                    val ready = Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (here.value < 1f) down.consume()
                        }
                    }
                    val measured = Modifier.onSizeChanged { heights[page] = with(density) { it.height.toDp() } }
                    val current = tabs[page.tab].topics.firstOrNull { it.id == page.topic }
                    val withPhone = roomy && (wide || (if (current != null) current.preview else tabs[page.tab].preview) != null)
                    Box(ready) {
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
                                else TopicTiles(t.topics) { it.onTile?.invoke() ?: onOpen(page.tab, it.id) }
                            }
                        }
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

/** The phone over its page, or on a [wide] screen beside it with [phonePart] of the width. */
@Composable
private fun PhoneAndPage(wide: Boolean, phonePart: Float, phone: @Composable () -> Unit, page: @Composable (Modifier) -> Unit) {
    if (wide) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(phonePart)) { phone() }
            Box(Modifier.weight(1f - phonePart).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { page(Modifier.widthIn(max = 480.dp).fillMaxSize()) }
        }
    } else {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            phone()
            page(Modifier.weight(1f))
        }
    }
}

/**
 * The view of the phone: [height] high, with a phone of [width] drawn at [scale] in it. A phone that
 * is taller than the view shows its top ([low] 0) or its end (1), and fades out where it is cut.
 * The values are read while laying out and drawing, so moving the view composes nothing again.
 */
@Composable
private fun PhoneView(width: Dp, height: () -> Dp, scale: () -> Float, low: () -> Float, phone: @Composable () -> Unit) {
    val tall = width / PHONE_ASPECT
    /** Where the phone's top is in a view [view] high. */
    fun Density.top(view: Float) = PHONE_MARGIN.toPx() + (view - PHONE_MARGIN.toPx() * 2 - tall.toPx() * scale()) * low()
    Box(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val h = height().roundToPx().coerceAtLeast(0)
                val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                layout(placeable.width, h) { placeable.place(0, 0) }
            }
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val edge = minOf(FADE.toPx(), size.height / 4).coerceAtLeast(1f)
                val top = top(size.height)
                val over = (-top / edge).coerceIn(0f, 1f)
                val under = ((top + tall.toPx() * scale() - size.height) / edge).coerceIn(0f, 1f)
                if (over > 0f) {
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - over), Color.Black), startY = 0f, endY = edge), size = Size(size.width, edge), blendMode = BlendMode.DstIn)
                }
                if (under > 0f) {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - under)), startY = size.height - edge, endY = size.height),
                        topLeft = Offset(0f, size.height - edge), size = Size(size.width, edge), blendMode = BlendMode.DstIn,
                    )
                }
            },
    ) {
        Box(
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixed(width.roundToPx(), tall.roundToPx()))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val s = scale()
                    placeable.placeWithLayer(((constraints.maxWidth - placeable.width * s) / 2).roundToInt(), top(constraints.maxHeight.toFloat()).roundToInt()) {
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            },
        ) { phone() }
    }
}

/** The phone's picture. Between two pages with the same one only the mark on it changes. */
@Composable
private fun Phone(preview: TopicPreview?, ring: String?, onPart: (String) -> Unit) {
    // Each picture as it last was, for while it goes: the phone closes, or another picture covers it.
    val pictures = remember { mutableMapOf<String, Pair<TopicPreview, String?>>() }
    val last = remember { arrayOfNulls<String>(1) }
    if (preview != null) {
        pictures[preview.key] = preview to ring
        last[0] = preview.key
    }
    AnimatedContent(
        targetState = last[0],
        // The new picture fades in over the old one, which stays until it is covered: with both half gone the phone would blink.
        transitionSpec = { fadeIn(KirieMotion.effects()) togetherWith fadeOut(snap(delayMillis = 400)) using null },
        label = "settings-preview",
        modifier = Modifier.fillMaxSize(),
    ) { key ->
        val (picture, mark) = (if (preview != null && key == preview.key) preview to ring else pictures[key]) ?: return@AnimatedContent
        picture.content(mark, onPart)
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
            // Before the scroll, so a field that is typed in comes into view over the keyboard.
            .imePadding()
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
        Box(Modifier.weight(1f)) {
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
            tab.topics.forEach { topic ->
                NavRow(topic.title, icon = topic.icon, hue = topic.hue) { topic.onTile?.invoke() ?: onOpen(t, topic.id) }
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
