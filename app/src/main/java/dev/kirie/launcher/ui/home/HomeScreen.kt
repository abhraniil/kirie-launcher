package dev.kirie.launcher.ui.home

import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.width
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.absoluteValue
import kotlin.math.sin
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import dev.kirie.launcher.ui.common.LocalIconStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import android.content.ComponentName
import android.os.Process
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.cells
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction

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
    onDoubleTap: () -> Unit,
    onSearch: () -> Unit,
    onBarExtra: (HomeBarExtra) -> Unit = {},
    resizing: ResizeState = ResizeState(null, { _, _, _, _, _, _ -> }, {}),
) {
    val currentGesture by rememberUpdatedState(onGesture)
    val iconSize = settings.iconSizeDp.dp
    val edgePx = with(LocalDensity.current) { settings.edgePadding.dp.dp.toPx() }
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
    val dockBySlot = remember(items) { items.filter { it.slot is Slot.Dock }.associateBy { it.slot } }
    // Measure one line of label in the chosen font and size, so tall fonts (Mincho at L) and
    // large system font scales are never clipped by a fixed dock height.
    val labelFont = LocalIconStyle.current.labelFont
    val measurer = rememberTextMeasurer()
    val baseTextStyle = LocalTextStyle.current
    val density = LocalDensity.current
    val dockLabelHeight = remember(labelFont, settings.labelSize, baseTextStyle, density) {
        val style = baseTextStyle.merge(TextStyle(fontSize = settings.labelSize.sp.sp, fontFamily = labelFont))
        with(density) { measurer.measure("Ágy", style, maxLines = 1).size.height.toDp() } + 2.dp
    }
    val searchBar: @Composable (HomeBarPosition) -> Unit = { position ->
        if (settings.homeSearchBar && settings.homeBarPosition == position) {
            HomeSearchBar(
                settings = settings,
                onSearch = onSearch,
                onExtra = onBarExtra,
                modifier = Modifier.padding(
                    horizontal = 12.dp + settings.edgePadding.dp.dp,
                    vertical = if (position == HomeBarPosition.TOP) 8.dp else 4.dp,
                ),
            )
        }
    }

    val editProgress by animateFloatAsState(if (editMode) 1f else 0f, tween(260), label = "edit")
    val fadeInEdit = Modifier.graphicsLayer { alpha = 1f - editProgress }
    Column(
        Modifier
            .fillMaxSize()
            .homeGestures { currentGesture(it) }
            .systemBarsPadding(),
    ) {
        Box(fadeInEdit) { searchBar(HomeBarPosition.TOP) }
        HorizontalPager(
            state = pagerState,
            // Keep every page composed so an item dragged across pages keeps its gesture alive.
            beyondViewportPageCount = pageMap.count,
            // While looping there is no edge to stretch at.
            overscrollEffect = if (pageMap.loop) null else rememberOverscrollEffect(),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // The edge padding goes inside each page instead (below), so a page slides all
                // the way to the screen edge rather than being cut off at the padding mid-swipe.
                .padding(vertical = 8.dp)
                .onGloballyPositioned {
                    val pad = edgePx
                    val b = it.boundsInRoot()
                    onGridBounds(Rect(b.left + pad, b.top, b.right - pad, b.bottom))
                },
        ) { index ->
            if (pageMap.isPlus(index)) {
                Box(Modifier.fillMaxSize().editZoom(pagerState, index) { editProgress }) { PlusPage(homeEdit.addPage) }
                return@HorizontalPager
            }
            val page = pageMap.real(index)
            // While looping, each real page is drawn at one index only (see PageMap.hosts).
            val hosted = !pageMap.loop || pageMap.hosts(index, loopWindow.anchor, loopWindow.leftSide)
            Box(
                Modifier
                    .fillMaxSize()
                    .pageEffect(if (editMode) PageEffect.SLIDE else settings.pageEffect, pagerState, index)
                    .editZoom(pagerState, index) { editProgress }
                    .padding(horizontal = settings.edgePadding.dp.dp),
            ) {
                if (hosted && page == 0 && showEmptyHint) {
                    Text(
                        text = "Swipe up for all apps\nLong-press an empty spot for widgets and settings",
                        textAlign = TextAlign.Center,
                        color = Color.White.copy(alpha = 0.85f),
                        style = TextStyle(
                            fontSize = 14.sp,
                            shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 4f),
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (hosted) PageGrid(
                    page = page,
                    items = homeByPage[page].orEmpty(),
                    appsByKey = appsByKey,
                    settings = settings,
                    drag = drag,
                    callbacks = callbacks,
                    onLongPressEmpty = homeEdit.enter,
                    onEmptyTap = onEmptyTap,
                    resizing = resizing,
                )
                if (hosted && editMode) {
                    // Only the page in front has arrows: a neighbour's would overlap them in the gap.
                    val inFront = index == pagerState.currentPage
                    EditPageFrame(
                        page = page,
                        isHome = page == homePage.coerceAtMost(pageMap.count - 1),
                        removable = pageMap.count > 1 && homeByPage[page].isNullOrEmpty(),
                        edit = homeEdit,
                        canMoveEarlier = inFront && page > 0,
                        canMoveLater = inFront && page < pageMap.count - 1,
                    )
                }
            }
        }

        Column(fadeInEdit) {

        if (settings.showPageIndicator) {
            PageIndicator(pagerState, pageMap)
        } else {
            Box(Modifier.height(8.dp))
        }

        // With the dock hidden, "above" and "below" the dock are the same spot.
        searchBar(HomeBarPosition.ABOVE_DOCK)
        if (settings.dockSlots == 0) searchBar(HomeBarPosition.BELOW_DOCK)

        if (settings.dockSlots > 0) {
            if (settings.dockDivider) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp + settings.edgePadding.dp.dp)
                        .padding(top = 4.dp)
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.4f)),
                )
            }
            val dockShape = RoundedCornerShape(26.dp)
            val sheet = KirieTheme.colors.sheet
            // Each look is a fill plus a hairline edge; Glass adds a soft top-lit gradient,
            // the way frosted docks on iOS and One UI catch the light.
            val dockLook = remember(settings.dockBackground, sheet) {
                when (settings.dockBackground) {
                    DockBackground.NONE -> null
                    DockBackground.PAPER -> Brush.verticalGradient(listOf(sheet.copy(alpha = 0.94f), sheet.copy(alpha = 0.94f))) to Color.Black.copy(alpha = 0.06f)
                    DockBackground.TRANSLUCENT -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.16f))) to Color.White.copy(alpha = 0.22f)
                    DockBackground.GLASS -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.12f))) to Color.White.copy(alpha = 0.38f)
                    DockBackground.INK -> Brush.verticalGradient(listOf(Color(0xFF1B1A1E).copy(alpha = 0.62f), Color(0xFF1B1A1E).copy(alpha = 0.70f))) to Color.White.copy(alpha = 0.08f)
                }
            }
            // Dark labels on the paper dock in light mode, white everywhere else.
            val onPaperDock = settings.dockBackground == DockBackground.PAPER
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp + settings.edgePadding.dp.dp, vertical = 8.dp)
                    .then(
                        dockLook?.let { (fill, edge) ->
                            Modifier
                                .background(fill, dockShape)
                                .border(1.dp, edge, dockShape)
                        } ?: Modifier,
                    ),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (settings.showDockLabels) 6.dp else 10.dp)
                        .onGloballyPositioned { onDockBounds(it.boundsInRoot()) },
                ) {
                    repeat(settings.dockSlots) { index ->
                        val slot = Slot.Dock(index)
                        val item = dockBySlot[slot]
                        Box(
                            Modifier
                                .weight(1f)
                                .height(iconSize + if (settings.showDockLabels) 12.dp + dockLabelHeight else 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item != null) {
                                PlacedItem(
                                    item = item,
                                    appsByKey = appsByKey,
                                    settings = settings,
                                    drag = drag,
                                    callbacks = callbacks,
                                    showLabel = settings.showDockLabels,
                                    onWallpaper = !onPaperDock,
                                )
                            } else {
                                EmptyCell(homeEdit.enter, onEmptyTap)
                            }
                        }
                    }
                }
            }
            if (settings.homeSearchBar && settings.homeBarPosition == HomeBarPosition.BELOW_DOCK) {
                searchBar(HomeBarPosition.BELOW_DOCK)
                Box(Modifier.height(8.dp))
            }
        } else {
            // Leave room below the indicator so the bottom row isn't flush with the nav bar.
            Box(Modifier.height(8.dp))
        }
        }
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
    resizing: ResizeState,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellW = maxWidth / settings.gridColumns
        val cellH = maxHeight / settings.gridRows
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
                        .size(cellW * item.spanX, cellH * item.spanY),
                    contentAlignment = Alignment.Center,
                ) {
                    PlacedItem(
                        item = item,
                        appsByKey = appsByKey,
                        settings = settings,
                        drag = drag,
                        callbacks = callbacks,
                        showLabel = settings.showHomeLabels,
                        onWallpaper = true,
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

/** True when [item] (or the stack it is) is what was dropped. */
private fun DragSource?.isFor(item: HomeItem): Boolean {
    val id = (this as? DragSource.Placed)?.itemId ?: return false
    return item.id == id || (item is HomeItem.Stack && item.widgets.any { it.id == id })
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
        if (jump) at.snapTo(target) else at.animateTo(target, spring(dampingRatio = 0.82f, stiffness = 420f))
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
) {
    val draggable = !settings.lockLayout
    val menuActions = callbacks.menuFor(item, stack)
    // A stack is resized as a whole.
    val startResize = { if (draggable) callbacks.startResize(stack ?: item) }
    val iconSize = settings.iconSizeDp.dp
    val labelSize = settings.labelSize.sp.sp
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
            )
        }
        is HomeItem.Folder -> FolderIcon(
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
        is HomeItem.Stack -> StackWidget(item, drag) { widget ->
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
            val icon = shortcut?.icon ?: appsByKey.values.firstOrNull { it.packageName == item.packageName }?.icon ?: return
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
 * The page dots. The current page is a short white pill that slides and stretches with the
 * finger as you swipe (as on Pixel), drawn on one canvas that reads the pager only while
 * drawing, so swiping redraws the dots without recomposing anything.
 */
@Composable
private fun PageIndicator(pagerState: PagerState, pageMap: PageMap) {
    val pageCount = pageMap.count
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        if (pageCount > 1) {
            androidx.compose.foundation.Canvas(
                Modifier
                    .width(DOT_GAP * pageCount)
                    .height(16.dp),
            ) {
                val gap = DOT_GAP.toPx()
                val r = 3.dp.toPx()
                val cy = size.height / 2
                fun cx(i: Int) = gap * i + gap / 2
                val halo = Color.Black.copy(alpha = 0.18f)
                val haloR = 0.75.dp.toPx()
                // Resting dots, with a faint dark halo so they read on bright wallpapers too.
                for (i in 0 until pageCount) {
                    drawCircle(halo, r + haloR, Offset(cx(i), cy))
                    drawCircle(Color.White.copy(alpha = 0.45f), r, Offset(cx(i), cy))
                }
                // Where the pill is: between the current page and the one being swiped to.
                val fraction = pagerState.currentPageOffsetFraction
                val from = pageMap.real(pagerState.currentPage)
                val to = when {
                    fraction > 0f -> pageMap.real(pagerState.currentPage + 1)
                    fraction < 0f -> pageMap.real(pagerState.currentPage - 1)
                    else -> from
                }
                val f = kotlin.math.abs(fraction)
                // Neighbours slide; a wrap-around (endless pages) jumps half way through.
                val adjacent = kotlin.math.abs(to - from) == 1
                val head = if (adjacent) cx(from) + (cx(to) - cx(from)) * f else if (f < 0.5f) cx(from) else cx(to)
                val stretch = if (adjacent) (1f - kotlin.math.abs(1f - 2f * f)) * gap * 0.6f else 0f
                val pillR = 4.dp.toPx()
                val left = head - pillR - stretch / 2
                val width = pillR * 2 + stretch
                drawRoundRect(
                    halo,
                    Offset(left - haloR, cy - pillR - haloR),
                    androidx.compose.ui.geometry.Size(width + haloR * 2, pillR * 2 + haloR * 2),
                    androidx.compose.ui.geometry.CornerRadius(pillR + haloR),
                )
                drawRoundRect(
                    Color.White.copy(alpha = 0.95f),
                    Offset(left, cy - pillR),
                    androidx.compose.ui.geometry.Size(width, pillR * 2),
                    androidx.compose.ui.geometry.CornerRadius(pillR),
                )
            }
        }
    }
}

/** Space each page dot takes. */
private val DOT_GAP = 14.dp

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
    val p = progress()
    if (p > 0f) {
        val offset = index - (state.currentPage + state.currentPageOffsetFraction)
        val scale = 1f - (1f - EDIT_SCALE) * p
        scaleX = scale
        scaleY = scale
        translationX = -offset * size.width * EDIT_PULL * p
    }
}
