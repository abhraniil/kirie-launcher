package dev.kirie.launcher.ui.home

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
) {
    val swipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    val currentSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentSwipeDown by rememberUpdatedState(onSwipeDown)
    val iconSize = settings.iconSizeDp.dp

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
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .onGloballyPositioned { onGridBounds(it.boundsInRoot()) },
        ) { page ->
            Box(Modifier.fillMaxSize()) {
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
                                        )
                                    } else {
                                        EmptyCell(homeMenu)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        PageIndicator(pageCount = pagerState.pageCount, current = pagerState.currentPage)

        if (settings.dockSlots > 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp)),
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
                                )
                            } else {
                                EmptyCell(homeMenu)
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

/** An empty cell. Long-pressing it opens the home menu (wallpaper, settings). */
@Composable
private fun EmptyCell(menu: List<IconMenuAction>) {
    val haptics = LocalHapticFeedback.current
    var open by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Hand-rolled instead of detectTapGestures so the down event is not consumed
                // and page swipes that start on an empty cell still work.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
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
