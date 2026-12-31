package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.data.SavedScreens
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.withFrameNanos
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
import dev.kirie.launcher.ui.home.LookTab
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.SettingsSky
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.roundToInt

/** Things settings can ask the rest of Kirie to do (open other screens, change the layout). */
class SettingsActions(
    /** Leaves settings for the widget picker. */
    val openWidgets: () -> Unit = {},
    /** Leaves settings for the themes, the icons or the wallpaper, over the home screen. */
    val openLook: (LookTab) -> Unit = {},
    val resetLayout: (() -> Unit) -> Unit = {},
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
    /** Puts the home screen aside, and back again (Ultimate). */
    val saveScreen: (() -> Unit) -> Unit = {},
    val removeSavedScreen: (Long, () -> Unit) -> Unit = { _, _ -> },
    val useScreen: (SavedScreens.Screen) -> Unit = {},
    /** Whether Kirie Ultimate is bought. What it adds is only offered then. */
    val ultimate: Boolean = false,
    /** Opens the screen that sells it. */
    val openUltimate: () -> Unit = {},
)

/** How the person's apps are used, by app key, so the drawer's picture can be in the drawer's order. */
@Immutable
class AppUsage(val launchCounts: Map<String, Int> = emptyMap(), val lastUsed: Map<String, Long> = emptyMap())

/** What is under the phone: a tab's list, or the search. */
private data class Shown(val tab: Int, val searching: Boolean = false)

/** The room kept under a whole phone at the usual text size: about six rows of the list. */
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

/** The part of the height that a whole phone keeps over a list that has to scroll. */
private const val WHOLE_PART = 0.33f

/** The least part of the height a whole phone takes so that a list doesn't have to scroll. */
private const val SMALL_PART = 0.27f

/** The most of the height that a close-up takes. */
private const val SHOT_PART = 0.42f

/** Over how much a phone that goes on past its view fades out, but over a quarter of the view at most. */
private val FADE = 56.dp

/**
 * Kirie settings, full screen. A live phone stands over each tab's list of topics and stays there: whole
 * while the list is closed, and as a close-up of the part that the open topic is about. A topic opens
 * in the list itself, with everything about it, so there are no further pages or dialogs behind it. The
 * four tabs stay at the end of every screen and are the way back too. Each control writes straight to
 * [LauncherSettings] through [onChange].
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
) = KirieSettingsTheme {
    val tabs = settingsTabs(settings, onChange, actions, apps, usage)
    var tab by remember { mutableIntStateOf(place.tab.coerceIn(tabs.indices)) }
    // The id of the topic each tab shows, or null while its list is closed.
    val open = remember {
        mutableStateListOf<String?>().apply {
            tabs.forEachIndexed { i, t -> add(place.topicOf(i)?.takeIf { id -> t.topics.any { it.id == id } }) }
        }
    }
    // What's typed in the settings search, or null when it is closed.
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    // The search page keeps what was typed while it fades out.
    val lastSearch = remember { arrayOf("") }
    search?.let { lastSearch[0] = it }

    // Counts the taps on the tab that shows: each brings its list back to the top.
    var toTop by remember { mutableIntStateOf(0) }

    fun show(i: Int, topic: String?) {
        search = null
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
    Column(modifier.fillMaxSize().background(KirieTheme.colors.ground).background(SettingsSky).pointerInput(Unit) {}) {
        Pages(
            tabs = tabs,
            shown = Shown(tab, search != null),
            open = open,
            place = place,
            toTop = toTop,
            query = lastSearch[0],
            onQuery = { search = it },
            openLook = actions.openLook.takeIf { actions.ultimate },
            onOpen = ::show,
            modifier = Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(PaddingValues(bottom = tabsHeight)),
        )
        NavBar(
            tabs.map { it.label }, tab,
            onSelect = { i ->
                if (i == tab) toTop++
                show(i, if (i == tab || search != null) null else open[i])
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .onSizeChanged { tabsHeight = with(density) { it.height.toDp() } }
                .widthIn(max = 640.dp)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(bottom = if (shortScreen()) 4.dp else 10.dp),
        )
    }
}

/** Everything over the tabs: the phone, and the list under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pages(
    tabs: List<SettingsTab>,
    shown: Shown,
    /** The id of each tab's open topic. */
    open: List<String?>,
    place: SettingsPlace,
    toTop: Int,
    query: String,
    onQuery: (String) -> Unit,
    openLook: ((LookTab) -> Unit)?,
    onOpen: (tab: Int, topic: String?) -> Unit,
    modifier: Modifier,
) {
    val tab = tabs[shown.tab]
    val topic = tab.topics.firstOrNull { it.id == open[shown.tab] }
    // How tall each tab's list is with what is open in it, once it has been laid out.
    val heights = remember { mutableStateMapOf<Int, Dp>() }
    val density = LocalDensity.current
    // The keyboard takes the phone's place, so what is typed and found has room. The phone goes and comes
    // back together with it, not after it.
    val ime = WindowInsets.ime
    val imeTarget = WindowInsets.imeAnimationTarget
    val typing by remember(imeTarget, density) { derivedStateOf { imeTarget.getBottom(density) > 0 } }
    BoxWithConstraints(
        modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
        contentAlignment = Alignment.TopCenter,
    ) {
        val room = maxHeight
        val wide = maxWidth >= WIDE && maxWidth > maxHeight * 0.75f
        // Beside the list the phone always stands.
        val preview = if (shown.searching && !wide) null else topic?.preview ?: tab.preview
        val largest = if (wide) minOf(room - PHONE_MARGIN * 2, (maxWidth / 2 - 64.dp) / PHONE_ASPECT, LARGEST_PHONE)
        else minOf(room - PHONE_MARGIN * 2 - CONTROLS_HEIGHT * density.fontScale.coerceAtLeast(1f), (maxWidth - 104.dp) / PHONE_ASPECT, LARGEST_PHONE)
        val roomy = largest >= SMALLEST_PHONE && (wide || density.fontScale < 1.4f)
        // The phone is laid out once, at the size of a close-up, and only drawn smaller when it shows whole.
        val phone = if (wide) largest * PHONE_ASPECT else minOf(maxWidth * SHOT_WIDTH, LARGEST_SHOT)
        // Beside the list there is room for all of it. What it showed last stays while the phone goes.
        val lastShot = remember { arrayOf(Shot(Crop.WHOLE)) }
        val shot = if (wide) Shot(Crop.WHOLE) else preview?.shot ?: lastShot[0]
        lastShot[0] = shot

        val full = largest + PHONE_MARGIN * 2
        // Until a list has been laid out, what the last one left for the phone will do.
        val lastHeight = remember { arrayOfNulls<Dp>(1) }
        val content = heights[shown.tab] ?: lastHeight[0]
        lastHeight[0] = content
        // What the phone takes while nothing is typed.
        val rest = when {
            preview == null || !roomy -> 0.dp
            wide -> full
            shot.crop != Crop.WHOLE -> minOf(shot.height * (phone / SHOT_PHONE), room * SHOT_PART)
            // The list comes first, and the phone gets what it leaves, unless that is too little.
            content != null && room - content >= room * SMALL_PART -> minOf(room - content, full)
            else -> minOf(room * WHOLE_PART, full)
        }
        val view = if (typing && !wide) 0.dp else rest
        // The first sizes are simply there: only what changes later moves.
        var settled by remember { mutableStateOf(false) }
        LaunchedEffect(content != null) {
            if (content != null) {
                withFrameNanos { }
                settled = true
            }
        }
        val height by animateDpAsState(view, if (settled) unfolding() else snap(), label = "view")
        // While the phone goes, it keeps its size.
        val lastScale = remember { floatArrayOf(1f) }
        if (view > 0.dp) lastScale[0] = if (shot.crop == Crop.WHOLE) (view - PHONE_MARGIN * 2) * PHONE_ASPECT / phone else 1f
        val scale by animateFloatAsState(lastScale[0], if (settled) unfolding() else snap(), label = "scale")
        val low by animateFloatAsState(if (shot.crop == Crop.BOTTOM) 1f else 0f, if (settled) unfolding() else snap(), label = "end")

        // On an open foldable half the screen is narrow for a list, and more than the phone needs.
        PhoneAndPage(wide, if (maxWidth < 840.dp) 0.44f else 0.5f, phone = {
            if (roomy) PhoneView(phone, { height }, { scale }, { low }) {
                val part = { if (shot.crop == Crop.WHOLE) 1f else ((maxOf(height, 88.dp) - PHONE_MARGIN) * PHONE_ASPECT / phone).coerceAtMost(1f) }
                CompositionLocalProvider(LocalPhonePart provides part) { Phone(preview, topic?.id) { id -> onOpen(shown.tab, id) } }
            }
        }) { modifier ->
            AnimatedContent(
                targetState = shown,
                transitionSpec = { fadeIn(KirieMotion.effects()) togetherWith fadeOut(KirieMotion.effects()) using null },
                label = "settings-page",
                modifier = modifier.clipToBounds(),
            ) { page ->
                // Until a list has come in, a finger on it was meant for the one before.
                val here = transition.animateFloat({ tween(200) }, label = "page-ready") { if (it == EnterExitState.Visible) 1f else 0f }
                val ready = Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (here.value < 1f) down.consume()
                    }
                }
                Box(ready) {
                    if (page.searching) SearchPage(query, onQuery, tabs, openLook, onOpen = { i, id ->
                        // The list comes up again where it was left, which can be far from this topic.
                        place.wanted = id
                        onOpen(i, id)
                    })
                    else {
                        val current = tabs[page.tab]
                        val scroll = rememberKeptScroll(place, "tab-${page.tab}")
                        val opened = open[page.tab]
                        val tops = remember { intArrayOf(toTop) }
                        LaunchedEffect(toTop) {
                            if (toTop == tops[0]) return@LaunchedEffect
                            tops[0] = toTop
                            scroll.animateScrollTo(0, unfolding())
                        }
                        Column {
                            // Where no phone is over the list, its name is, and stays there: beside it is the search.
                            if (wide || !roomy) PageTitle(current.label.title)
                            PageList(scroll) {
                                TopicList(
                                    current.topics, opened, place.wanted, { place.wanted = null }, scroll,
                                    room = { if (wide || !roomy) scroll.viewportSize else with(density) { (room - rest).roundToPx() } },
                                    resting = { !typing && ime.getBottom(density) == 0 && height == view },
                                    onHeight = { heights[page.tab] = with(density) { it.toDp() } + LIST_BOTTOM },
                                    onTap = { it.onTap?.invoke() ?: onOpen(page.tab, if (it.id == opened) null else it.id) },
                                    onOpen = { id -> onOpen(page.tab, id) },
                                )
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            // Beside a close-up there is no room for it, nor over a list that has the phone's place.
            visible = !shown.searching && (wide || !roomy || (shot.crop == Crop.WHOLE && !typing)),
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

/** Under the last row of a list. */
private val LIST_BOTTOM = 8.dp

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

/** The tab's name, where the phone isn't over its list. */
@Composable
private fun PageTitle(title: String) {
    Text(
        title,
        textAlign = TextAlign.Center,
        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, color = KirieTheme.colors.ink),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp).padding(top = 19.dp, bottom = 12.dp).semantics { heading() },
    )
}

/** What is under the phone. Rows fade out at its ends instead of being cut, where there is more to scroll to. */
@Composable
private fun PageList(scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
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
                val more = ((scroll.maxValue - scroll.value) / edge).coerceIn(0f, 1f)
                if (more > 0f) {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - more)), startY = size.height - edge, endY = size.height),
                        topLeft = Offset(0f, size.height - edge),
                        size = Size(size.width, edge),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
            // Before the scroll, so a field that is typed in comes into view over the keyboard.
            .imePadding()
            .verticalScroll(scroll)
            .padding(horizontal = 18.dp)
            .padding(bottom = LIST_BOTTOM),
        content = content,
    )
}

/** The search field and what it finds; the field takes the focus when it opens. */
@Composable
private fun SearchPage(query: String, onQuery: (String) -> Unit, tabs: List<SettingsTab>, openLook: ((LookTab) -> Unit)?, onOpen: (tab: Int, topic: String?) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column {
        SearchField(query, "Search settings", onQuery, Modifier.padding(horizontal = 20.dp, vertical = 10.dp).focusRequester(focus))
        Box(Modifier.weight(1f)) {
            PageList(rememberScrollState()) { SearchResults(query, tabs, openLook, onOpen) }
        }
    }
}

/** Every topic to choose from until something is typed, then each matching row, ready to use. */
@Composable
private fun SearchResults(query: String, tabs: List<SettingsTab>, openLook: ((LookTab) -> Unit)?, onOpen: (tab: Int, topic: String?) -> Unit) {
    if (query.isBlank()) {
        tabs.forEachIndexed { t, tab ->
            GroupLabel(tab.label.title)
            tab.topics.forEach { topic ->
                ActionRow(topic.title, onClick = { topic.onTap?.invoke() ?: onOpen(t, topic.id) })
            }
        }
        if (openLook != null) {
            GroupLabel("Look")
            LookTab.entries.forEach { look -> ActionRow(look.title, onClick = { openLook(look) }) }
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
            }
        }
        // These are not in settings but over the home screen; the search leads there.
        if (openLook != null) CompositionLocalProvider(LocalTabTitle provides "Look") {
            LookTab.entries.forEach { look ->
                Section(look.title, keywords = look.keywords) { ActionRow("Open ${look.title.lowercase()}", "Also on a long press on the home screen", onClick = { openLook(look) }) }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
}
