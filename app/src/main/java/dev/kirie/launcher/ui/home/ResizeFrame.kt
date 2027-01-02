package dev.kirie.launcher.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.widgets.KirieWidgetHost
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** How far a widget may shrink or grow, in cells, and in which directions. */
private data class SpanLimits(val minX: Int, val minY: Int, val maxX: Int, val maxY: Int, val horizontal: Boolean, val vertical: Boolean)

private enum class Edge {
    LEFT, TOP, RIGHT, BOTTOM;

    /** Which side of the screen it is on, for TalkBack. */
    fun side(rtl: Boolean): String = when {
        rtl && this == LEFT -> "right"
        rtl && this == RIGHT -> "left"
        else -> name.lowercase()
    }
}

/**
 * An edge dragged to [to], kept between [least] and [most]. For the smallest widget at the page's
 * end, float rounding can put [least] a hair past [most], which coerceIn alone throws on.
 */
internal fun stretched(to: Float, least: Float, most: Float): Float = to.coerceIn(minOf(least, most), most)

/**
 * The resize frame drawn over a widget after a long press: an outline with a handle on each
 * resizable side. Dragging a handle stretches the outline; on release it snaps to whole cells
 * and is saved straight away. Tapping anywhere else on the page closes the frame.
 *
 * Coordinates are relative to the page grid, whose cells are [cellW] × [cellH].
 */
@Composable
internal fun ResizeFrame(
    item: HomeItem,
    cellW: Dp,
    cellH: Dp,
    columns: Int,
    rows: Int,
    onResize: (x: Int, y: Int, spanX: Int, spanY: Int, result: (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val slot = item.slot as? Slot.Home ?: return
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    // Everything here counts from the first column, which is on the right in RTL: only the finger and the drawing are mirrored.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val cw = with(density) { cellW.toPx() }
    val ch = with(density) { cellH.toPx() }
    val limits = remember(item, cw, ch, columns, rows) { spanLimits(context, item, cw, ch, columns, rows) }

    // The live outline, in px. Reset whenever the saved size or place changes.
    val key = listOf(slot.x, slot.y, item.spanX, item.spanY, cw, ch)
    var left by remember(key) { mutableFloatStateOf(slot.x * cw) }
    var top by remember(key) { mutableFloatStateOf(slot.y * ch) }
    var right by remember(key) { mutableFloatStateOf((slot.x + item.spanX) * cw) }
    var bottom by remember(key) { mutableFloatStateOf((slot.y + item.spanY) * ch) }
    var dragging by remember { mutableStateOf(false) }
    val currentDismiss by rememberUpdatedState(onDismiss)

    fun reset() {
        left = slot.x * cw; top = slot.y * ch
        right = (slot.x + item.spanX) * cw; bottom = (slot.y + item.spanY) * ch
    }

    fun snapped(): IntArray {
        val x0 = (left / cw).roundToInt()
        val y0 = (top / ch).roundToInt()
        val x1 = (right / cw).roundToInt()
        val y1 = (bottom / ch).roundToInt()
        return intArrayOf(x0, y0, (x1 - x0).coerceIn(limits.minX, limits.maxX), (y1 - y0).coerceIn(limits.minY, limits.maxY))
    }

    fun commit() {
        dragging = false
        val (x, y, sx, sy) = snapped().toList()
        if (x == slot.x && y == slot.y && sx == item.spanX && sy == item.spanY) {
            reset()
            return
        }
        onResize(x, y, sx, sy) { ok ->
            if (ok) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                reset()
                Toast.makeText(context, "No room for that size on this page", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun drag(edge: Edge, d: Offset) {
        when (edge) {
            Edge.LEFT -> left = stretched(left + d.x, maxOf(0f, right - limits.maxX * cw), right - limits.minX * cw)
            Edge.RIGHT -> right = stretched(right + d.x, left + limits.minX * cw, minOf(columns * cw, left + limits.maxX * cw))
            Edge.TOP -> top = stretched(top + d.y, maxOf(0f, bottom - limits.maxY * ch), bottom - limits.minY * ch)
            Edge.BOTTOM -> bottom = stretched(bottom + d.y, top + limits.minY * ch, minOf(rows * ch, top + limits.maxY * ch))
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            // Swallows every touch on the page while the frame is up: a tap closes it, and
            // swipes don't flip pages underneath.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    currentDismiss()
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { scaleX = if (rtl) -1f else 1f }) {
            val inset = 3.dp.toPx()
            val corner = CornerRadius(26.dp.toPx())
            if (dragging) {
                // Where it will land once released.
                val (x, y, sx, sy) = snapped().toList()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(x * cw + inset, y * ch + inset),
                    size = Size(sx * cw - inset * 2, sy * ch - inset * 2),
                    cornerRadius = corner,
                )
            }
            // White with a soft dark edge: the accent comes from the wallpaper and can vanish on it.
            for ((color, width) in listOf(Color.Black.copy(alpha = 0.28f) to 5.dp, Color.White to 3.dp)) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left + inset, top + inset),
                    size = Size(right - left - inset * 2, bottom - top - inset * 2),
                    cornerRadius = corner,
                    style = Stroke(width = width.toPx()),
                )
            }
        }
        val edges = buildList {
            if (limits.horizontal) { add(Edge.LEFT); add(Edge.RIGHT) }
            if (limits.vertical) { add(Edge.TOP); add(Edge.BOTTOM) }
        }
        val touch = 48.dp
        val touchPx = with(density) { touch.toPx() }
        edges.forEach { edge ->
            // Read only while placing: the edges move with every step of the finger.
            fun center() = when (edge) {
                Edge.LEFT -> Offset(left, (top + bottom) / 2)
                Edge.RIGHT -> Offset(right, (top + bottom) / 2)
                Edge.TOP -> Offset((left + right) / 2, top)
                Edge.BOTTOM -> Offset((left + right) / 2, bottom)
            }
            // Keeps the touch area on the page at the grid's edges.
            fun pulledIn(c: Offset) = Offset(
                c.x.coerceIn(touchPx / 2, columns * cw - touchPx / 2),
                c.y.coerceIn(touchPx / 2, rows * ch - touchPx / 2),
            )
            val sideways = edge == Edge.LEFT || edge == Edge.RIGHT
            Box(
                Modifier
                    .offset { pulledIn(center()).let { IntOffset((it.x - touchPx / 2).roundToInt(), (it.y - touchPx / 2).roundToInt()) } }
                    .size(touch)
                    // At the screen's edge a drag is for the handle, not for going back.
                    .systemGestureExclusion { Rect(-touchPx, 0f, it.size.width + touchPx, it.size.height.toFloat()) }
                    .semantics { contentDescription = "Resize ${edge.side(rtl)} edge" }
                    .pointerInput(edge, limits, item, rtl) {
                        // Hand-rolled rather than detectDragGestures: the page-wide catcher
                        // above consumes moves, which made detectDragGestures give up before
                        // the touch slop. Consuming the down here keeps the catcher out of it.
                        awaitEachGesture {
                            awaitFirstDown().consume()
                            dragging = true
                            var finished = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    finished = true
                                    break
                                }
                                drag(edge, change.positionChange().let { if (rtl) Offset(-it.x, it.y) else it })
                                change.consume()
                            }
                            if (finished) commit() else { dragging = false; reset() }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        // The handle stays on the outline even where its touch area was pulled in.
                        .offset {
                            val c = center()
                            val p = pulledIn(c)
                            IntOffset((c.x - p.x).roundToInt(), (c.y - p.y).roundToInt())
                        }
                        .size(if (sideways) 8.dp else 32.dp, if (sideways) 32.dp else 8.dp)
                        .shadow(3.dp, KirieShapes.Pill)
                        .background(Color.White, KirieShapes.Pill),
                )
            }
        }
    }
}

/** Kirie's widgets that still read well in a single cell. */
private val FitsOneCell = setOf(
    KirieWidget.ANALOG_CLOCK, KirieWidget.SWEEP_CLOCK, KirieWidget.STACKED_CLOCK, KirieWidget.BATTERY_RING, KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK, KirieWidget.PHOTO,
    KirieWidget.YEAR, KirieWidget.TIMER, KirieWidget.TORCH, KirieWidget.COUNTER, KirieWidget.CONTROLS, KirieWidget.SUGGESTED,
    KirieWidget.AGE,
)

private fun spanLimits(context: android.content.Context, item: HomeItem, cw: Float, ch: Float, columns: Int, rows: Int): SpanLimits {
    val info: AppWidgetProviderInfo? = (item as? HomeItem.Widget)?.let { KirieWidgetHost.get(context).infoFor(it.appWidgetId) }
    if (info == null) {
        // Kirie's own (or a widget whose app is gone): any size from 2 × 1, or one cell where it still says something.
        val smallest = if ((item as? HomeItem.Builtin)?.kind in FitsOneCell) 1 else 2
        return SpanLimits(minOf(smallest, item.spanX), 1, columns, rows, horizontal = true, vertical = true)
    }
    // AppWidgetProviderInfo sizes are in pixels.
    val minW = if (info.minResizeWidth > 0) info.minResizeWidth else info.minWidth
    val minH = if (info.minResizeHeight > 0) info.minResizeHeight else info.minHeight
    var maxX = columns
    var maxY = rows
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (info.maxResizeWidth > 0) maxX = floor(info.maxResizeWidth / cw).toInt().coerceIn(1, columns)
        if (info.maxResizeHeight > 0) maxY = floor(info.maxResizeHeight / ch).toInt().coerceIn(1, rows)
    }
    // Never let the limits rule out the size the widget already has.
    val minX = ceil(minW / cw).toInt().coerceIn(1, item.spanX)
    val minY = ceil(minH / ch).toInt().coerceIn(1, item.spanY)
    return SpanLimits(
        minX = minX, minY = minY,
        maxX = maxOf(maxX, item.spanX), maxY = maxOf(maxY, item.spanY),
        horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
        vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
    )
}
