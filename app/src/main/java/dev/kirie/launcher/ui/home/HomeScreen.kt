package dev.kirie.launcher.ui.home

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarPosition
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.absoluteValue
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
    val openFolder: (HomeItem.Folder) -> Unit,
    val menuFor: (HomeItem) -> List<IconMenuAction>,
    val openClock: () -> Unit,
    /** The live details of a pinned shortcut, or null while loading or if the app removed it. */
    val shortcutFor: (HomeItem.Shortcut) -> AppShortcut? = { null },
    val openShortcut: (HomeItem.Shortcut) -> Unit = {},
    /** Shows the resize frame on a widget (after a long press, when the layout isn't locked). */
    val startResize: (HomeItem) -> Unit = {},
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
    drag: DragController,
    showEmptyHint: Boolean,
    callbacks: HomeCallbacks,
    homeMenu: List<HomeMenuAction>,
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
    val loop = rememberLoopPages(pagerState, enabled = settings.loopPages && !drag.isDragging)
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

    Column(
        Modifier
            .fillMaxSize()
            .homeGestures { currentGesture(it) }
            .systemBarsPadding(),
    ) {
        searchBar(HomeBarPosition.TOP)
        HorizontalPager(
            state = pagerState,
            // Keep every page composed so an item dragged across pages keeps its gesture alive.
            beyondViewportPageCount = pagerState.pageCount,
            // With looping on, no edge stretch: a wrap cuts the stretch's release short, and the
            // leftover stretch would then swallow the next pull so it never reaches the threshold.
            overscrollEffect = if (settings.loopPages) null else rememberOverscrollEffect(),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(loop)
                // The edge padding goes inside each page instead (below), so a page slides all
                // the way to the screen edge rather than being cut off at the padding mid-swipe.
                .padding(vertical = 8.dp)
                .onGloballyPositioned {
                    val pad = edgePx
                    val b = it.boundsInRoot()
                    onGridBounds(Rect(b.left + pad, b.top, b.right - pad, b.bottom))
                },
        ) { page ->
            Box(
                Modifier
                    .fillMaxSize()
                    .pageEffect(settings.pageEffect, pagerState, page)
                    .padding(horizontal = settings.edgePadding.dp.dp),
            ) {
                if (page == 0 && showEmptyHint) {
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
                PageGrid(
                    page = page,
                    items = homeByPage[page].orEmpty(),
                    appsByKey = appsByKey,
                    settings = settings,
                    drag = drag,
                    callbacks = callbacks,
                    homeMenu = homeMenu,
                    onEmptyTap = onEmptyTap,
                    resizing = resizing,
                )
            }
        }

        if (settings.showPageIndicator) {
            PageIndicator(pagerState)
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
            val dockColor = when (settings.dockBackground) {
                DockBackground.NONE -> Color.Transparent
                DockBackground.PAPER -> KirieTheme.colors.sheet.copy(alpha = 0.94f)
                DockBackground.TRANSLUCENT -> Color.White.copy(alpha = 0.16f)
            }
            // Dark labels on the paper dock in light mode, white everywhere else.
            val onPaperDock = settings.dockBackground == DockBackground.PAPER
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp + settings.edgePadding.dp.dp, vertical = 8.dp)
                    .background(dockColor, RoundedCornerShape(26.dp)),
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
                                EmptyCell(homeMenu, onEmptyTap)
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

/**
 * Wrap-around paging: pulling past the last page (or before the first) by a clear distance
 * and letting go glides to the other end. Reads the pager's leftover scroll, so the pager's
 * own swiping and edge stretch are untouched.
 */
@Composable
private fun rememberLoopPages(pagerState: PagerState, enabled: Boolean): NestedScrollConnection {
    val scope = rememberCoroutineScope()
    val currentEnabled by rememberUpdatedState(enabled)
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    return remember(pagerState, threshold) {
        object : NestedScrollConnection {
            var pulled = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) pulled += available.x
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val pull = pulled
                pulled = 0f
                val last = pagerState.pageCount - 1
                if (!currentEnabled || last < 1) return Velocity.Zero
                // Finger moving left (negative) past the last page means "next", so go to the first.
                val target = when {
                    pull < -threshold && pagerState.currentPage == last -> 0
                    pull > threshold && pagerState.currentPage == 0 -> last
                    else -> null
                }
                if (target != null) scope.launch { pagerState.animateScrollToPage(target) }
                return Velocity.Zero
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
    homeMenu: List<HomeMenuAction>,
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
                    ) { EmptyCell(homeMenu, onEmptyTap) }
                }
            }
        }
        items.forEach { item ->
            val slot = item.slot as Slot.Home
            key(item.id) {
                Box(
                    Modifier
                        .offset(cellW * slot.x, cellH * slot.y)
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

/** Draws one placed item of any kind. */
@Composable
private fun PlacedItem(
    item: HomeItem,
    appsByKey: Map<String, AppInfo>,
    settings: LauncherSettings,
    drag: DragController,
    callbacks: HomeCallbacks,
    showLabel: Boolean,
    onWallpaper: Boolean,
) {
    val draggable = !settings.lockLayout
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
                menuActions = callbacks.menuFor(item),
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
            onOpen = { callbacks.openFolder(item) },
            menuActions = callbacks.menuFor(item),
        )
        is HomeItem.Widget -> AppWidgetCell(item, drag, draggable, callbacks.menuFor(item), onLongPress = { if (draggable) callbacks.startResize(item) })
        is HomeItem.Builtin -> when (item.kind) {
            KirieWidget.CLOCK -> ClockWidget(item, drag, draggable, callbacks.openClock, callbacks.menuFor(item), onLongPress = { if (draggable) callbacks.startResize(item) })
            else -> BuiltinWidget(item, drag, draggable, callbacks.menuFor(item), onLongPress = { if (draggable) callbacks.startResize(item) })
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
                menuActions = callbacks.menuFor(item),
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
private fun EmptyCell(menu: List<HomeMenuAction>, onTap: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var open by remember { mutableStateOf(false) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    val currentOnTap by rememberUpdatedState(onTap)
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
                    touch = longPress.position
                    open = true
                    // Swallow the rest of this touch so it doesn't also swipe.
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        HomeMenuPopup(open, touch, menu) { open = false }
    }
}

@Composable
private fun PageIndicator(pagerState: PagerState) {
    // Read here, not by the caller, so a page change only redraws the dots.
    val pageCount = pagerState.pageCount
    val current = pagerState.currentPage
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        if (pageCount > 1) {
            repeat(pageCount) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (i == current) 8.dp else 6.dp)
                        .background(
                            Color.White.copy(alpha = if (i == current) 0.95f else 0.45f),
                            CircleShape,
                        ),
                )
            }
        }
    }
}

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
            PageEffect.SLIDE -> Unit
        }
    }
