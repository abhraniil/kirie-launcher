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
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.absoluteValue
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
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
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction

/**
 * The home screen: pages of icons on the wallpaper, a page indicator and the dock.
 * Swiping up or down anywhere runs the gesture actions from settings.
 */
@Composable
fun HomeScreen(
    itemsBySlot: Map<Slot, Pair<HomeItem, AppInfo>>,
    settings: LauncherSettings,
    pagerState: PagerState,
    drag: DragController,
    showEmptyHint: Boolean,
    onOpenApp: (AppInfo, Rect) -> Unit,
    itemMenu: (HomeItem, AppInfo) -> List<IconMenuAction>,
    homeMenu: List<IconMenuAction>,
    onGridBounds: (Rect) -> Unit,
    onDockBounds: (Rect) -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
    onDoubleTap: () -> Unit,
    onSearch: () -> Unit,
) {
    val swipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    val currentSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentSwipeDown by rememberUpdatedState(onSwipeDown)
    val iconSize = settings.iconSizeDp.dp
    val labelSize = settings.labelSize.sp.sp
    val draggable = !settings.lockLayout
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

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        when {
                            total < -swipeThreshold -> currentSwipeUp()
                            total > swipeThreshold -> currentSwipeDown()
                        }
                    },
                    onVerticalDrag = { _, dy -> total += dy },
                )
            }
            .systemBarsPadding(),
    ) {
        HorizontalPager(
            state = pagerState,
            // Keep every page composed so an icon dragged across pages keeps its gesture alive.
            beyondViewportPageCount = pagerState.pageCount,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = settings.edgePadding.dp.dp, vertical = 8.dp)
                .onGloballyPositioned { onGridBounds(it.boundsInRoot()) },
        ) { page ->
            Box(
                Modifier
                    .fillMaxSize()
                    .pageEffect(settings.pageEffect, pagerState, page),
            ) {
                if (page == 0 && showEmptyHint) {
                    Text(
                        text = "Swipe up for all apps\nLong-press an empty spot for settings",
                        textAlign = TextAlign.Center,
                        color = Color.White.copy(alpha = 0.85f),
                        style = TextStyle(
                            fontSize = 14.sp,
                            shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 4f),
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                Column(Modifier.fillMaxSize()) {
                    repeat(settings.gridRows) { y ->
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            repeat(settings.gridColumns) { x ->
                                val slot = Slot.Home(page, x, y)
                                val entry = itemsBySlot[slot]
                                Box(
                                    Modifier.weight(1f).fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (entry != null) {
                                        val (item, app) = entry
                                        AppIcon(
                                            app = app,
                                            iconSize = iconSize,
                                            showLabel = settings.showHomeLabels,
                                            onWallpaper = true,
                                            drag = drag,
                                            dragSource = slot,
                                            onOpen = { onOpenApp(app, it) },
                                            menuActions = itemMenu(item, app),
                                            labelSize = labelSize,
                                            draggable = draggable,
                                        )
                                    } else {
                                        EmptyCell(homeMenu, onEmptyTap)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        PageIndicator(pageCount = pagerState.pageCount, current = pagerState.currentPage)

        if (settings.homeSearchBar) {
            SearchPill(onSearch, Modifier.padding(horizontal = 12.dp + settings.edgePadding.dp.dp, vertical = 4.dp))
        }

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
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp + settings.edgePadding.dp.dp, vertical = 8.dp)
                    .background(dockColor, RoundedCornerShape(26.dp)),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .onGloballyPositioned { onDockBounds(it.boundsInRoot()) },
                ) {
                    repeat(settings.dockSlots) { index ->
                        val slot = Slot.Dock(index)
                        val entry = itemsBySlot[slot]
                        Box(
                            Modifier.weight(1f).height(iconSize + 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (entry != null) {
                                val (item, app) = entry
                                AppIcon(
                                    app = app,
                                    iconSize = iconSize,
                                    showLabel = false,
                                    onWallpaper = true,
                                    drag = drag,
                                    dragSource = slot,
                                    onOpen = { onOpenApp(app, it) },
                                    menuActions = itemMenu(item, app),
                                    draggable = draggable,
                                )
                            } else {
                                EmptyCell(homeMenu, onEmptyTap)
                            }
                        }
                    }
                }
            }
        } else {
            // Leave room below the indicator so the bottom row isn't flush with the nav bar.
            Box(Modifier.height(8.dp))
        }
    }
}

/**
 * An empty cell. Long-pressing it opens the home menu (wallpaper, settings);
 * a plain tap is reported to [onTap] so the home screen can spot a double tap.
 */
@Composable
private fun EmptyCell(menu: List<IconMenuAction>, onTap: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var open by remember { mutableStateOf(false) }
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
                    open = true
                    // Swallow the rest of this touch so it doesn't also swipe.
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    onClick = {
                        open = false
                        action.onClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun PageIndicator(pageCount: Int, current: Int) {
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

/** A pill above the dock that opens the drawer with the keyboard up. */
@Composable
private fun SearchPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .clickable(role = Role.Button, onClickLabel = "Search apps", onClick = onClick)
            .padding(horizontal = 18.dp),
    ) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 1.8.dp.toPx()
            val r = size.minDimension * 0.32f
            val c = Offset(size.width * 0.42f, size.height * 0.42f)
            drawCircle(Color.White, radius = r, center = c, style = Stroke(stroke))
            drawLine(Color.White, Offset(c.x + r * 0.75f, c.y + r * 0.75f), Offset(size.width * 0.9f, size.height * 0.9f), stroke, StrokeCap.Round)
        }
        Text(
            "Search",
            color = Color.White.copy(alpha = 0.9f),
            style = TextStyle(fontSize = 15.sp, shadow = Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 1f), 3f)),
            modifier = Modifier.padding(start = 10.dp),
        )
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
