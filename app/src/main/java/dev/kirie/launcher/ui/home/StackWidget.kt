package dev.kirie.launcher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Widgets sharing one spot: swipe up or down to flip through them. Small dots at the side show
 * which one is up; they fade back once the stack is still. [widget] draws one of them.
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
                scope.launch { pager.animateScrollToPage((page + 1) % widgets.size) }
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
        val strength by animateFloatAsState(if (awake) 1f else 0.4f, tween(240), label = "stackDots")
        Canvas(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 1.dp)
                .width(6.dp)
                .height(10.dp * widgets.size)
                .graphicsLayer { alpha = strength },
        ) {
            val gap = 10.dp.toPx()
            val r = 2.dp.toPx()
            val halo = 0.75.dp.toPx()
            val cx = size.width / 2
            for (i in widgets.indices) {
                drawCircle(Color.Black.copy(alpha = 0.22f), r + halo, Offset(cx, gap * (i + 0.5f)))
                drawCircle(Color.White.copy(alpha = 0.55f), r, Offset(cx, gap * (i + 0.5f)))
            }
            // The current one is a short pill that slides with the finger.
            val at = gap * (pager.currentPage + pager.currentPageOffsetFraction + 0.5f)
            val h = 4.dp.toPx()
            drawRoundRect(Color.White, Offset(cx - r, at - h), Size(r * 2, h * 2), CornerRadius(r))
        }
    }
}

/** How long a stack that turns by itself shows each widget. */
private const val ROTATE_MILLIS = 15_000L
