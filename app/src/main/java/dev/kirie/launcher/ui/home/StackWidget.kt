package dev.kirie.launcher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.theme.KirieMotion
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Widgets sharing one spot: swipe up or down to flip through them. Dots on a small dark strip at
 * the side show which one is up; they step back once the stack is still. [widget] draws one of them.
 */
@Composable
internal fun StackWidget(item: HomeItem.Stack, drag: DragController, widget: @Composable (HomeItem) -> Unit) {
    val widgets = item.widgets
    val pager = rememberPagerState { widgets.size }

    // A widget added to the stack goes on top: show it.
    var known by rememberSaveable(item.id) { mutableIntStateOf(widgets.size) }
    LaunchedEffect(widgets.size) {
        if (widgets.size > known) pager.scrollToPage(0)
        known = widgets.size
    }

    // Turning by itself: some time after the last flip, whoever made it, on to the next one.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(item.rotates, widgets.size, lifecycle) {
        if (!item.rotates) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val scope = this
            snapshotFlow { Triple(pager.settledPage, pager.isScrollInProgress, drag.isDragging) }.collectLatest { (page, scrolling, dragging) ->
                if (scrolling || dragging) return@collectLatest
                delay(ROTATE_MILLIS)
                // Outside this block, which is cancelled as soon as the pager starts to move.
                scope.launch { pager.animateScrollToPage((page + 1) % widgets.size, animationSpec = KirieMotion.spatial()) }
            }
        }
    }

    Box(Modifier.fillMaxSize().semantics { contentDescription = "Widget stack, ${widgets.size} widgets" }) {
        VerticalPager(
            state = pager,
            // All of them stay built, so flipping never waits for an app widget to load.
            beyondViewportPageCount = widgets.size,
            userScrollEnabled = !drag.isDragging,
            key = { widgets[it].id },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = true },
        ) { index -> widget(widgets[index]) }

        var awake by remember { mutableStateOf(true) }
        LaunchedEffect(pager) {
            snapshotFlow { pager.isScrollInProgress }.collectLatest { moving ->
                if (!moving) delay(1_200)
                awake = moving
            }
        }
        val strength = animateFloatAsState(if (awake) 1f else 0.6f, KirieMotion.effects(), label = "stackDots")
        Canvas(
            Modifier
                .align(Alignment.CenterEnd)
                // In the card's own margin, beside what is on it.
                .padding(end = 7.dp)
                .width(DOT + STRIP_PAD * 2)
                .height(DOT * widgets.size + DOT_GAP * (widgets.size - 1) + PILL_EXTRA + STRIP_PAD * 2)
                .graphicsLayer { alpha = strength.value },
        ) {
            // Its own backing, so the dots read on a white card as well as on the wallpaper.
            drawRoundRect(Color.Black.copy(alpha = 0.42f), cornerRadius = CornerRadius(size.width / 2))
            val dot = DOT.toPx()
            val pad = STRIP_PAD.toPx()
            val at = pager.currentPage + pager.currentPageOffsetFraction
            var y = pad
            for (i in widgets.indices) {
                // 1 for the widget that is up; its dot is longer, and hands that over while flipping.
                val here = (1f - abs(at - i)).coerceIn(0f, 1f)
                val length = dot + PILL_EXTRA.toPx() * here
                drawRoundRect(Color.White.copy(alpha = 0.5f + 0.5f * here), Offset(pad, y), Size(dot, length), CornerRadius(dot / 2))
                y += length + DOT_GAP.toPx()
            }
        }
    }
}

private val DOT = 5.dp
private val DOT_GAP = 5.dp
private val PILL_EXTRA = 8.dp
private val STRIP_PAD = 4.dp

/** How long a stack that turns by itself shows each widget. */
private const val ROTATE_MILLIS = 15_000L
