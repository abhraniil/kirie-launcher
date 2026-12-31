package dev.kirie.launcher.ui.home

import dev.kirie.launcher.data.SECOND_DOCK
import dev.kirie.launcher.ui.common.LocalPlatedIcons
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.snap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import android.content.ComponentName
import android.os.Process
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.cells
import dev.kirie.launcher.ui.common.focusLayer
import dev.kirie.launcher.ui.common.outOfReach
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.LocalNarrowCells
import dev.kirie.launcher.ui.common.homeLabelSize
import dev.kirie.launcher.ui.common.isFor
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the home screen's items do when touched. Built once by the root screen. */
class HomeCallbacks(
    val openApp: (AppInfo, Rect) -> Unit,
    /** The rectangle is the folder icon on screen, which the folder grows out of. */
    val openFolder: (HomeItem.Folder, Rect) -> Unit,
    /** Long-press menu of an item; the second argument is the stack it is in, if any. */
    val menuFor: (HomeItem, HomeItem.Stack?) -> List<IconMenuAction>,
    val openClock: () -> Unit,
    /** The live details of a pinned shortcut, or null while loading or if the app removed it. */
    val shortcutFor: (HomeItem.Shortcut) -> AppShortcut? = { null },
    val openShortcut: (HomeItem.Shortcut) -> Unit = {},
    /** What a swipe up on this icon or folder does, or null to leave it to the home screen. */
    val swipeUpOn: (HomeItem) -> (() -> Unit)? = { null },
    /** What a swipe down on an item opens (Ultimate); null lets the home screen's own swipe run. */
    val swipeDownOn: (HomeItem) -> (() -> Unit)? = { null },
    /** Shows the resize frame on a widget (after a long press, when the layout isn't locked). */
    val startResize: (HomeItem) -> Unit = {},
    /** Adds a restored or imported widget into its "tap to add" placeholder. */
    val setUpWidget: (HomeItem.Widget) -> Unit = {},
)

/** The widget whose resize frame is showing, and what to do with it. */
class ResizeState(
    val itemId: String?,
    val resize: (itemId: String, x: Int, y: Int, spanX: Int, spanY: Int, result: (Boolean) -> Unit) -> Unit,
    val dismiss: () -> Unit,
)

/**
 * The home screen: pages of icons, folders and widgets on the wallpaper, a page indicator and
 * the dock. Swiping up or down anywhere runs the gesture actions from settings.
 */
@Composable
fun HomeScreen(
    items: List<HomeItem>,
    appsByKey: Map<String, AppInfo>,
    settings: LauncherSettings,
    pagerState: PagerState,
    pageMap: PageMap,
    loopWindow: LoopWindow,
    drag: DragController,
    showEmptyHint: Boolean,
    callbacks: HomeCallbacks,
    editMode: Boolean,
    homeEdit: HomeEdit,
    homePage: Int,
    onGridBounds: (Rect) -> Unit,
    onDockBounds: (Rect) -> Unit,
    onGesture: (Gesture) -> Unit,
    /** What a swipe up pulls along with the finger (the drawer); null reports it to [onGesture] instead. */
    swipeUp: SwipeUpTarget? = null,
    onDoubleTap: () -> Unit,
    /** The search bar was tapped; it gets where the bar is, for what opens to grow out of it. */
    onSearch: (Rect) -> Unit,
    /** How much of the search bar shows. Read while drawing only. */
    barAlpha: () -> Float = { 1f },
    onBarExtra: (HomeBarExtra) -> Unit = {},
    resizing: ResizeState = ResizeState(null, { _, _, _, _, _, _ -> }, {}),
    /** The page whose icons were just lined up, so that can still be taken back. */
    tidiedPage: Int? = null,
    /** The ready-made page being looked at, shown on the "+" card. */
    readyPage: ReadyPicture? = null,
) {
    val currentGesture by rememberUpdatedState(onGesture)
    val iconSize = settings.iconSizeDp.dp
    // More than the chosen padding on wide screens, where the cells would be stretched.
    val window = windowSize()
    val edge = homeSidePadding(settings, window)
    val narrow = (window.width - edge * 2) / settings.gridColumns < 62.dp
    val edgePx = with(LocalDensity.current) { edge.toPx() }
    val doubleTapTimeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var lastEmptyTap by remember { mutableLongStateOf(0L) }
    val onEmptyTap: () -> Unit = {
        val now = SystemClock.uptimeMillis()
        if (now - lastEmptyTap < doubleTapTimeout) {
            lastEmptyTap = 0L
            onDoubleTap()
        } else {
            lastEmptyTap = now
        }
    }
    val homeByPage = remember(items) { items.filter { it.slot is Slot.Home }.groupBy { (it.slot as Slot.Home).page } }
    val hasGaps = { page: Int ->
        val layout = HomeLayout(items)
        LayoutOps.tidyPage(layout, page, settings.gridColumns, settings.gridRows, appsByKey.keys) !== layout
    }
    val dockBySlot = remember(items) { items.filter { it.slot is Slot.Dock }.associateBy { it.slot } }
    // Measure one line of label in the chosen font and size, so tall fonts (Brand at L) and
    // large system font scales are never clipped by a fixed dock height.
    val labelFont = LocalIconStyle.current.labelFont
    val labelSize = homeLabelSize(settings.labelSize.sp.sp)
    val measurer = rememberTextMeasurer()
    val baseTextStyle = LocalTextStyle.current
    val density = LocalDensity.current
    val dockLabelHeight = remember(labelFont, labelSize, baseTextStyle, density) {
        val style = baseTextStyle.merge(TextStyle(fontSize = labelSize, fontFamily = labelFont))
        with(density) { measurer.measure("Ágy", style, maxLines = 1).size.height.toDp() } + 2.dp
    }
    val barBounds = rememberLiveBounds()
    val searchBar: @Composable (Modifier) -> Unit = { modifier ->
        HomeSearchBar(settings = settings, onSearch = { onSearch(barBounds.current()) }, onExtra = onBarExtra, modifier = modifier.graphicsLayer { alpha = barAlpha() }.liveBounds(barBounds))
    }
    val barByDock = settings.homeSearchBar && settings.homeBarPosition != HomeBarPosition.TOP
    val sideMargin = 4.dp + edge

    val editProgress by animateFloatAsState(if (editMode) 1f else 0f, KirieMotion.spatial(), label = "edit")
    // The bar and the dock make way for edit mode's own buttons.
    val pages = remember { FocusRequester() }
    val fadeInEdit = Modifier
        .graphicsLayer { alpha = (1f - editProgress).coerceIn(0f, 1f) }
        .outOfReach(editMode, pages)
        .then(if (editMode) Modifier.inert() else Modifier)
    Column(
        Modifier
            .fillMaxSize()
            .homeGestures(swipeUp) { currentGesture(it) }
            .edgeSwipes(
                left = { currentGesture(Gesture.EDGE_LEFT) }.takeIf { settings.edgeLeftAction != GestureAction.NONE && !editMode },
                right = { currentGesture(Gesture.EDGE_RIGHT) }.takeIf { settings.edgeRightAction != GestureAction.NONE && !editMode },
            )
            // The cutout too: with the status bar hidden, its inset alone is zero.
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
    ) {
        if (settings.homeSearchBar && settings.homeBarPosition == HomeBarPosition.TOP) {
            Box(fadeInEdit) { searchBar(Modifier.padding(horizontal = sideMargin + BAR_INSET, vertical = 8.dp)) }
        }
        HorizontalPager(
            state = pagerState,
            // Keep every page composed so an item dragged across pages keeps its gesture alive.
            beyondViewportPageCount = pageMap.count,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = PageSpring,
                // A page turns after a third of the way, not only past the middle.
                snapPositionalThreshold = 0.35f,
            ),
            // While looping there is no edge to stretch at.
            overscrollEffect = if (pageMap.loop) null else rememberOverscrollEffect(),
            modifier = Modifier
                .focusLayer(pages)
                .weight(1f)
                .fillMaxWidth()
                // The edge padding goes inside each page instead (below), so a page slides all
                // the way to the screen edge rather than being cut off at the padding mid-swipe.
                .padding(top = 8.dp, bottom = 4.dp)
                .onGloballyPositioned {
                    val pad = edgePx
                    val b = it.boundsInRoot()
                    onGridBounds(Rect(b.left + pad, b.top, b.right - pad, b.bottom))
                },
        ) { index ->
            if (pageMap.isPlus(index)) {
                Box(Modifier.fillMaxSize().editZoom(pagerState, index) { editProgress }) {
                    PlusPage(
                        homeEdit.addPage,
                        if (readyPage != null) Modifier.padding(horizontal = edge) else Modifier,
                        preview = readyPage?.let { ready -> { ReadyPageFace(ready, settings, appsByKey) } },
                    )
                }
                return@HorizontalPager
            }
            val page = pageMap.real(index)
            // While looping, each real page is drawn at one index only (see PageMap.hosts).
            val hosted = !pageMap.loop || pageMap.hosts(index, loopWindow.anchor, loopWindow.leftSide)
            Box(
                Modifier
                    .fillMaxSize()
                    .pageEffect(if (editMode) PageEffect.SLIDE else settings.pageEffect, pagerState, index)
                    .editZoom(pagerState, index) { editProgress },
            ) {
                // The margins and the gaps between what is on the page work as its empty cells do, or a full
                // page would have no place to hold for edit mode.
                if (hosted && !editMode) EmptyCell(homeEdit.enter, onEmptyTap)
                Box(Modifier.fillMaxSize().padding(horizontal = edge)) {
                    if (hosted && page == 0 && showEmptyHint) {
                        EmptyHint(swipeUpOpensDrawer = settings.swipeUpAction == GestureAction.OPEN_DRAWER, modifier = Modifier.align(Alignment.Center))
                    }
                    // The page's card in edit mode, under what is on it so that stays clear.
                    if (hosted && editMode) {
                        Box(Modifier.matchParentSize().graphicsLayer { alpha = editProgress.coerceIn(0f, 1f) }.background(PageTone, PageShape))
                    }
                    if (hosted) CompositionLocalProvider(LocalNarrowCells provides narrow) {
                        PageGrid(
                            page = page,
                            items = homeByPage[page].orEmpty(),
                            appsByKey = appsByKey,
                            settings = settings,
                            drag = drag,
                            callbacks = callbacks,
                            onLongPressEmpty = homeEdit.enter,
                            onEmptyTap = onEmptyTap,
                            labelHeight = if (settings.showHomeLabels) dockLabelHeight - 2.dp else 0.dp,
                            resizing = resizing,
                        )
                    }
                    if (hosted && editMode) {
                        // Only the page in front has arrows: a neighbour's would overlap them in the gap.
                        val inFront = index == pagerState.currentPage
                        EditPageFrame(
                            page = page,
                            isHome = page == homePage.coerceAtMost(pageMap.count - 1),
                            removable = pageMap.count > 1 && homeByPage[page].isNullOrEmpty(),
                            edit = homeEdit,
                            canMoveEarlier = !settings.lockLayout && inFront && page > 0,
                            canMoveLater = !settings.lockLayout && inFront && page < pageMap.count - 1,
                            tidy = when {
                                !inFront || settings.lockLayout -> null
                                page == tidiedPage -> TidyStep.UNDO
                                hasGaps(page) -> TidyStep.LINE_UP
                                else -> null
                            },
                        )
                    }
                }
            }
        }

        Column(fadeInEdit) {
            if (settings.showPageIndicator) PageIndicator(pagerState, pageMap, homeEdit.enter, resizing.dismiss.takeIf { resizing.itemId != null }) else Spacer(Modifier.height(4.dp))

            if (settings.dockSlots == 0) {
                // With the dock hidden, "above" and "below" the dock are the same spot.
                if (barByDock) searchBar(Modifier.padding(horizontal = sideMargin + BAR_INSET, vertical = 4.dp))
                // Room below, so nothing is flush with the navigation bar.
                Spacer(Modifier.height(8.dp))
            } else {
                // The tray holds the dock's icons alone. A search bar next to it stands on its own,
                // as wide as the tray and a clear gap away from it.
                val tray = dockTray(settings.dockBackground)
                val barAbove = barByDock && settings.homeBarPosition == HomeBarPosition.ABOVE_DOCK
                val barBelow = barByDock && settings.homeBarPosition == HomeBarPosition.BELOW_DOCK
                val barSides = if (tray != null) 0.dp else BAR_INSET
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = sideMargin, end = sideMargin, bottom = 8.dp),
                ) {
                    if (barAbove) searchBar(Modifier.padding(start = barSides, end = barSides, bottom = BAR_GAP))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(if (tray != null) Modifier.background(tray, RoundedCornerShape(28.dp)) else Modifier)
                            .padding(vertical = if (settings.showDockLabels) 6.dp else 10.dp)
                            .onGloballyPositioned { onDockBounds(it.boundsInRoot()) },
                    ) {
                        // The second row (Ultimate) stands over the first.
                        for (base in if (settings.secondDock) listOf(SECOND_DOCK, 0) else listOf(0)) {
                            // A row that isn't full sits in the middle. While something is dragged, its real
                            // places show, and they are where the drop lands.
                            val used = remember(dockBySlot, settings.dockSlots, base) {
                                (0 until settings.dockSlots).filter { Slot.Dock(base + it) in dockBySlot }
                            }
                            val centred = !drag.isDragging && drag.landing == null && used.isNotEmpty()
                            val middle = if (centred) (settings.dockSlots - 1 - used.last() - used.first()) / 2f else 0f
                            // At start-up the apps arrive after the empty dock. They are drawn in the middle at
                            // once; an animation, even a snap, would show them off to the side for a frame.
                            var dockShown by remember { mutableStateOf(false) }
                            LaunchedEffect(used.isNotEmpty(), drag.isDragging) {
                                if (used.isEmpty() && !drag.isDragging) return@LaunchedEffect
                                repeat(2) { withFrameNanos { } }
                                dockShown = true
                            }
                            val glide by animateFloatAsState(middle, if (dockShown) KirieMotion.spatial() else snap(), label = "dockShift")
                            val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
                            Row(Modifier.fillMaxWidth()) {
                                repeat(settings.dockSlots) { index ->
                                    val item = dockBySlot[Slot.Dock(base + index)]
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .graphicsLayer { translationX = (if (dockShown) glide else middle) * size.width * towardsEnd }
                                            .height(iconSize + if (settings.showDockLabels) 12.dp + dockLabelHeight else 8.dp)
                                            .then(if (item != null) Modifier.hiddenWhileLanding(item, drag) else Modifier),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (item != null) {
                                            OnDock(settings) {
                                                PlacedItem(
                                                    item = item,
                                                    appsByKey = appsByKey,
                                                    settings = settings,
                                                    drag = drag,
                                                    callbacks = callbacks,
                                                    showLabel = settings.showDockLabels,
                                                    // Dark labels on the solid dock in light mode, white everywhere else.
                                                    onWallpaper = settings.dockBackground != DockBackground.PAPER,
                                                )
                                            }
                                        } else {
                                            EmptyCell(homeEdit.enter, onEmptyTap)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (barBelow) searchBar(Modifier.padding(start = barSides, end = barSides, top = BAR_GAP))
                }
            }
        }
    }
}

/** How much further in than the dock a search bar without a tray to line up with starts. */
private val BAR_INSET = 10.dp

/** Space between the dock and the search bar above or below it. */
private val BAR_GAP = 10.dp

/** How a page comes to rest: quick, with next to no overshoot, so no sliver of the next one shows. */
private val PageSpring = spring(dampingRatio = 0.92f, stiffness = 420f, visibilityThreshold = 0.5f)

/**
 * The ink dock is dark whatever the wallpaper is. Over a light one, names stay white there, and
 * see-through icons, whose symbols are dark then, keep their plates.
 */
@Composable
private fun OnDock(settings: LauncherSettings, content: @Composable () -> Unit) {
    val style = LocalIconStyle.current
    val ink = settings.dockBackground == DockBackground.INK
    CompositionLocalProvider(
        LocalIconStyle provides if (ink && style.darkLabels) {
            style.copy(labelColor = Color(LabelColor.WHITE.argb), labelShadow = true, darkLabels = false)
        } else style,
        LocalPlatedIcons provides (ink && style.lightWallpaper && settings.iconLook.seeThrough),
        content = content,
    )
}

/** The dock's fill for [look]: plain tone, no outline. Null for no tray at all. */
@Composable
private fun dockTray(look: DockBackground): Brush? {
    val colors = KirieTheme.colors
    return remember(look, colors) {
        val frost = lerp(Color.White, colors.accent, 0.12f)
        val night = if (colors.dark) colors.ground else colors.ink
        when (look) {
            DockBackground.NONE -> null
            DockBackground.PAPER -> SolidColor(colors.sheet.copy(alpha = 0.95f))
            DockBackground.TRANSLUCENT -> SolidColor(frost.copy(alpha = 0.22f))
            // Lit from the top, the way frosted docks on iOS and One UI catch the light.
            DockBackground.GLASS -> Brush.verticalGradient(listOf(frost.copy(alpha = 0.40f), frost.copy(alpha = 0.22f)))
            DockBackground.INK -> SolidColor(night.copy(alpha = 0.62f))
        }
    }
}

/** Faded out but still laid out: takes no touches. */
private fun Modifier.inert(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/** Keeps [item] out of sight while the picture that was dropped glides to its place (see [Landing]). */
private fun Modifier.hiddenWhileLanding(item: HomeItem, drag: DragController): Modifier =
    graphicsLayer { alpha = if (drag.landing?.hides(item) == true) 0f else 1f }

/** What to do on a home screen with nothing on it yet. */
@Composable
private fun EmptyHint(swipeUpOpensDrawer: Boolean, modifier: Modifier) {
    val icons = LocalIconStyle.current
    val color = if (icons.darkLabels) Color(LabelColor.INK.argb) else Color.White
    val style = TextStyle(
        fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = color,
        shadow = if (icons.darkLabels) null else Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 6f),
    )
    Column(modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        @Composable
        fun line(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            Text(text, style = style, modifier = Modifier.padding(start = 12.dp))
        }
        if (swipeUpOpensDrawer) line(Icons.Rounded.KeyboardArrowUp, "Swipe up for your apps")
        line(Icons.Rounded.TouchApp, "Hold an empty spot to add widgets")
    }
}

/**
 * One home page: empty cells (for the long-press menu and double tap) under every free
 * cell, and each item placed over its block of cells.
 */
@Composable
private fun PageGrid(
    page: Int,
    items: List<HomeItem>,
    appsByKey: Map<String, AppInfo>,
    settings: LauncherSettings,
    drag: DragController,
    callbacks: HomeCallbacks,
    onLongPressEmpty: () -> Unit,
    onEmptyTap: () -> Unit,
    /** How tall a name under an icon is; 0 without names. */
    labelHeight: Dp,
    resizing: ResizeState,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellW = maxWidth / settings.gridColumns
        val cellH = maxHeight / settings.gridRows
        // On a low screen the icons shrink, so their names aren't cut off.
        val shown = remember(settings, cellH, labelHeight) {
            settings.copy(iconSizeDp = iconForHeight(settings.iconSizeDp.dp, cellH, labelHeight).value.toInt())
        }
        val covered = remember(items) { items.flatMap { it.cells() }.toSet() }
        repeat(settings.gridRows) { y ->
            repeat(settings.gridColumns) { x ->
                if (Slot.Home(page, x, y) !in covered) {
                    Box(
                        Modifier
                            .offset(cellW * x, cellH * y)
                            .size(cellW, cellH),
                    ) { EmptyCell(onLongPressEmpty, onEmptyTap) }
                }
            }
        }
        items.forEach { item ->
            key(item.id) {
                Box(
                    Modifier
                        .glideTo(item.slot as Slot.Home, cellW, cellH, jump = item.id == resizing.itemId || drag.lastDropped.isFor(item))
                        .size(cellW * item.spanX, cellH * item.spanY)
                        .then(
                            if (settings.freeIcons && (item.dx != 0f || item.dy != 0f)) {
                                Modifier.graphicsLayer {
                                    translationX = item.dx * size.width
                                    translationY = item.dy * size.height
                                }
                            } else Modifier,
                        )
                        .hiddenWhileLanding(item, drag),
                    contentAlignment = Alignment.Center,
                ) {
                    PlacedItem(
                        item = item,
                        appsByKey = appsByKey,
                        settings = shown,
                        drag = drag,
                        callbacks = callbacks,
                        showLabel = settings.showHomeLabels,
                        onWallpaper = true,
                        resizing = item.id == resizing.itemId,
                    )
                }
            }
        }
        // Drawn last so its handles sit above every item on the page.
        items.firstOrNull { it.id == resizing.itemId && !drag.isDragging }?.let { item ->
            key(item.id, "resize") {
                ResizeFrame(
                    item = item,
                    cellW = cellW,
                    cellH = cellH,
                    columns = settings.gridColumns,
                    rows = settings.gridRows,
                    onResize = { x, y, sx, sy, result -> resizing.resize(item.id, x, y, sx, sy, result) },
                    onDismiss = resizing.dismiss,
                )
            }
        }
    }
}

/**
 * Places an item at its cell. When it moves to another cell because something else needed the
 * room (or it was swapped), it glides there; with [jump] it is simply there. The place is kept
 * in cells rather than pixels, so a rotation or a new grid size doesn't set everything sliding.
 */
@Composable
private fun Modifier.glideTo(slot: Slot.Home, cellW: Dp, cellH: Dp, jump: Boolean): Modifier {
    val target = Offset(slot.x.toFloat(), slot.y.toFloat())
    val at = remember { Animatable(target, Offset.VectorConverter) }
    LaunchedEffect(target, jump) {
        if (at.value == target && at.targetValue == target) return@LaunchedEffect
        if (jump) at.snapTo(target) else at.animateTo(target, KirieMotion.spatial())
    }
    return offset {
        val p = if (jump) target else at.value
        IntOffset((p.x * cellW.toPx()).roundToInt(), (p.y * cellH.toPx()).roundToInt())
    }
}

/** Draws one placed item of any kind. A widget inside a stack is drawn with that [stack]. */
@Composable
private fun PlacedItem(
    item: HomeItem,
    appsByKey: Map<String, AppInfo>,
    settings: LauncherSettings,
    drag: DragController,
    callbacks: HomeCallbacks,
    showLabel: Boolean,
    onWallpaper: Boolean,
    stack: HomeItem.Stack? = null,
    resizing: Boolean = false,
) {
    val draggable = !settings.lockLayout
    val menuActions = callbacks.menuFor(item, stack)
    // A stack is resized as a whole.
    val startResize = { if (draggable) callbacks.startResize(stack ?: item) }
    val iconSize = settings.iconSizeDp.dp
    val labelSize = homeLabelSize(settings.labelSize.sp.sp)
    when (item) {
        is HomeItem.App -> {
            val app = appsByKey[item.appKey] ?: return
            AppIcon(
                app = app,
                iconSize = iconSize,
                showLabel = showLabel,
                onWallpaper = onWallpaper,
                drag = drag,
                dragSource = DragSource.Placed(item.id),
                onOpen = { callbacks.openApp(app, it) },
                menuActions = menuActions,
                labelSize = labelSize,
                draggable = draggable,
                modifier = Modifier.swipeActions(callbacks.swipeUpOn(item), callbacks.swipeDownOn(item)),
            )
        }
        is HomeItem.Folder -> if (item.big) {
            BigFolder(
                folder = item,
                apps = item.appKeys.mapNotNull { appsByKey[it] },
                drag = drag,
                draggable = draggable,
                onOpen = { callbacks.openFolder(item, it) },
                onOpenApp = callbacks.openApp,
                menuActions = menuActions,
                showLabel = showLabel,
                labelSize = labelSize,
            )
        } else Box(Modifier.swipeActions(callbacks.swipeUpOn(item)), contentAlignment = Alignment.Center) {
            FolderIcon(
                folder = item,
                apps = item.appKeys.mapNotNull { appsByKey[it] },
                iconSize = iconSize,
                showLabel = showLabel,
                labelSize = labelSize,
                onWallpaper = onWallpaper,
                drag = drag,
                draggable = draggable,
                onOpen = { callbacks.openFolder(item, it) },
                menuActions = menuActions,
            )
        }
        is HomeItem.Stack -> StackWidget(item, drag, resizing) { widget ->
            PlacedItem(widget, appsByKey, settings, drag, callbacks, showLabel, onWallpaper, stack = item)
        }
        is HomeItem.Widget -> if (item.isPending) {
            PendingWidgetCell(item, drag, draggable, menuActions, onSetUp = { callbacks.setUpWidget(item) })
        } else {
            AppWidgetCell(item, drag, draggable, menuActions, inStack = stack != null, onLongPress = startResize)
        }
        is HomeItem.Builtin -> when (item.kind) {
            KirieWidget.CLOCK -> ClockWidget(item, drag, draggable, callbacks.openClock, menuActions, onLongPress = startResize)
            else -> BuiltinWidget(item, drag, draggable, menuActions, onLongPress = startResize)
        }
        is HomeItem.Shortcut -> {
            val shortcut = callbacks.shortcutFor(item)
            // Until the shortcut's own icon loads (or if the app dropped it), show the app's icon.
            val icon = shortcut?.icon ?: appsByKey.values.firstOrNull { it.packageName == item.packageName }?.iconOn(onWallpaper) ?: return
            // A stand-in AppInfo so the shortcut looks and behaves like an icon.
            val asApp = AppInfo(
                key = "shortcut:${item.id}",
                label = shortcut?.label ?: item.label,
                component = ComponentName(item.packageName, "shortcut"),
                user = shortcut?.user ?: Process.myUserHandle(),
                icon = icon,
                isSystemApp = true,
                installedAt = 0L,
            )
            AppIcon(
                app = asApp,
                iconSize = iconSize,
                showLabel = showLabel,
                onWallpaper = onWallpaper,
                drag = drag,
                dragSource = DragSource.Placed(item.id),
                onOpen = { callbacks.openShortcut(item) },
                menuActions = menuActions,
                labelSize = labelSize,
                draggable = draggable,
            )
        }
    }
}

/**
 * An empty cell. Long-pressing it opens the home menu (wallpaper, settings);
 * a plain tap is reported to [onTap] so the home screen can spot a double tap.
 */
@Composable
private fun EmptyCell(onLongPress: () -> Unit, onTap: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Hand-rolled instead of detectTapGestures so the down event is not consumed
                // and page swipes that start on an empty cell still work.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress == null) {
                        // Lifted before the long-press timeout. A swipe (page or gesture) consumes
                        // the pointer, so only an unconsumed lift counts as a tap.
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && !up.pressed && !up.isConsumed) currentOnTap()
                        return@awaitEachGesture
                    }
                    longPress.consume()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnLongPress()
                    // Swallow the rest of this touch so it doesn't also swipe.
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    )
}

/**
 * The page dots. The current page's dot is a pill; swiping hands its width over to the next dot
 * as the finger moves. Drawn on one canvas that reads the pager only while drawing, so swiping
 * redraws the dots without recomposing anything.
 */
@Composable
private fun PageIndicator(pagerState: PagerState, pageMap: PageMap, onEdit: () -> Unit, onTap: (() -> Unit)?) {
    val pageCount = pageMap.count
    val haptics = LocalHapticFeedback.current
    val currentOnEdit by rememberUpdatedState(onEdit)
    val currentOnTap by rememberUpdatedState(onTap)
    val darkDots = LocalIconStyle.current.darkLabels
    val color = if (darkDots) Color(LabelColor.INK.argb) else Color.White
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            // Held, they open edit mode as well: widgets that fill every page leave hardly any other place.
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnEdit()
                    },
                    onTap = { currentOnTap?.invoke() },
                )
            }
            .semantics {
                contentDescription = "Page ${pageMap.real(pagerState.currentPage) + 1} of $pageCount"
                // The only way in for TalkBack: it can't hold an empty spot.
                customActions = listOf(CustomAccessibilityAction("Edit home screen") { onEdit(); true })
            },
    ) {
        if (pageCount < 2) return@Canvas
        val fraction = pagerState.currentPageOffsetFraction
        val from = pageMap.real(pagerState.currentPage)
        val to = when {
            fraction > 0f -> pageMap.real(pagerState.currentPage + 1)
            fraction < 0f -> pageMap.real(pagerState.currentPage - 1)
            else -> from
        }
        val moved = if (to == from) 0f else fraction.absoluteValue

        // Shrunk to fit when there are very many pages.
        val natural = DOT.toPx() * pageCount + PILL_EXTRA.toPx() + DOT_GAP.toPx() * (pageCount - 1)
        val fit = minOf(1f, size.width * 0.9f / natural)
        val dot = DOT.toPx() * fit
        val gap = DOT_GAP.toPx() * fit
        val halo = 0.75.dp.toPx()
        var x = (size.width - natural * fit) / 2
        for (i in 0 until pageCount) {
            val page = if (layoutDirection == LayoutDirection.Rtl) pageCount - 1 - i else i
            // 1 for the page on screen, 0 for the others, in between while swiping.
            val here = when (page) {
                from -> 1f - moved
                to -> moved
                else -> 0f
            }
            val width = dot + PILL_EXTRA.toPx() * fit * here
            val top = (size.height - dot) / 2
            // A faint dark halo, so white dots read on bright wallpapers too.
            if (!darkDots) {
                drawRoundRect(
                    Color.Black.copy(alpha = 0.16f),
                    Offset(x - halo, top - halo),
                    Size(width + halo * 2, dot + halo * 2),
                    CornerRadius(dot / 2 + halo),
                )
            }
            drawRoundRect(color.copy(alpha = 0.45f + 0.5f * here), Offset(x, top), Size(width, dot), CornerRadius(dot / 2))
            x += width + gap
        }
    }
}

/** A resting page dot, the space between two, and how much longer the current page's pill is. */
private val DOT = 6.dp
private val DOT_GAP = 7.dp
private val PILL_EXTRA = 12.dp

/** Where pages turn in the Swing effect, in page heights from the top: below the screen. */
private const val SWING_PIVOT = 1.6f

/** How a page moves while the pager scrolls. [page]'s offset is 0 when it fills the screen. */
private fun Modifier.pageEffect(effect: PageEffect, state: PagerState, page: Int): Modifier =
    if (effect == PageEffect.SLIDE) this
    else graphicsLayer {
        val offset = (state.currentPage - page) + state.currentPageOffsetFraction
        val amount = offset.absoluteValue.coerceIn(0f, 1f)
        when (effect) {
            PageEffect.FADE -> {
                // Pin the page in place and cross-fade instead of sliding.
                translationX = offset * size.width
                alpha = 1f - amount
            }
            PageEffect.FOLD -> {
                // Hinge on the edge next to the page it is folding towards.
                transformOrigin = TransformOrigin(if (offset > 0f) 1f else 0f, 0.5f)
                rotationY = -offset.coerceIn(-1f, 1f) * 70f
                cameraDistance = 12f * density
                alpha = 1f - amount * 0.4f
            }
            PageEffect.STACK -> {
                // The page moving away to the left stays put and sinks back, so the next page
                // slides over it like a card dealt onto a pile (and lifts off it going back).
                if (offset > 0f) {
                    translationX = offset * size.width
                    val scale = 1f - 0.12f * amount
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - amount * 0.7f
                }
            }
            PageEffect.ZOOM -> {
                // Pages shrink a little as they slide, as if the camera pulls back mid-swipe.
                val scale = 1f - 0.18f * amount
                scaleX = scale
                scaleY = scale
                alpha = 1f - amount * 0.35f
            }
            PageEffect.SWING -> {
                // Pages swing round a point below the screen, like cards fanned in a hand.
                transformOrigin = TransformOrigin(0.5f, SWING_PIVOT)
                rotationZ = -offset.coerceIn(-1f, 1f) * 12f
                // The swing itself moves the page sideways. Take that off the pager's slide, or
                // both pages leave the screen halfway and the swipe shows an empty page.
                // Near the end it comes back, so a resting neighbour's corner stays out of sight.
                val swing = (SWING_PIVOT - 0.5f) * size.height * sin(Math.toRadians(rotationZ.toDouble()))
                translationX = -swing.toFloat() * (1f - amount * amount * amount)
                alpha = 1f - amount * 0.3f
            }
            PageEffect.SLIDE -> Unit
        }
    }

/**
 * Edit mode's zoom: each page shrinks to a card and its neighbours slide in closer, so the
 * next page peeks in at the side. [progress] is read only while drawing.
 */
private fun Modifier.editZoom(state: PagerState, index: Int, progress: () -> Float): Modifier = graphicsLayer {
    val p = progress().coerceAtLeast(0f)
    if (p > 0f) {
        val offset = index - (state.currentPage + state.currentPageOffsetFraction)
        val scale = 1f - (1f - EDIT_SCALE) * p
        scaleX = scale
        scaleY = scale
        translationX = -offset * size.width * EDIT_PULL * p
    }
}
