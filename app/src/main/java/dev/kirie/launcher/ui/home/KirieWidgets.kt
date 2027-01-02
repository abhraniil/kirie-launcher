package dev.kirie.launcher.ui.home

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onLongClick
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.dragPreview
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.longPressDrag
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.theme.KirieMotion

/*
 * Kirie's own widgets. Each one is split in two: a widget that follows the phone (the time, the
 * battery, the weather) and a face that only draws what it is given, so the widget picker can
 * show the real thing with made-up data.
 */

/** Draws one of Kirie's own widgets other than the text clock (see [ClockWidget]). */
@Composable
internal fun BuiltinWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    CompositionLocalProvider(LocalWidgetLook provides toneLook(item.tone)) { AutoBuiltin(item, drag, draggable, menuActions, onLongPress) }
}

@Composable
private fun AutoBuiltin(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    when (item.kind) {
        KirieWidget.CALENDAR -> WidgetFrame(item, drag, draggable, "Calendar", menuActions, onLongPress, { SystemActions.openCalendar(context) }) {
            val now = rememberMinute()
            val events = rememberAgenda(item.spanX > 2 || item.spanY > 2, now)
            Glass(square = item.isSquare, look = LocalWidgetLook.current ?: widgetLook().onAccent()) { DateFace(now, events) }
        }
        KirieWidget.MONTH -> WidgetFrame(item, drag, draggable, "Calendar", menuActions, onLongPress, { SystemActions.openCalendar(context) }) {
            val now = rememberMinute()
            val events = rememberAgenda(true, now)
            Glass { MonthFace(now, events) }
        }
        KirieWidget.CLOCK -> Unit
        else -> GlassWidget(item, drag, draggable, menuActions, onLongPress)
    }
}

/**
 * Long-press for the menu, hold and move to drag, tap for [onClick]: shared by every Kirie
 * widget. The card gives a little under the finger instead of rippling, as the ripple would
 * fill the whole cell and not the card's own shape.
 */
@Composable
internal fun WidgetFrame(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    title: String,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
    /** What a tap does, for TalkBack. */
    clickLabel: String? = "Open ${title.lowercase()}",
    content: @Composable BoxScope.() -> Unit,
) {
    val held = remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val beingDragged = drag.isDragging(DragSource.Placed(item.id))
    val preview = rememberGraphicsLayer()
    val presses = remember { MutableInteractionSource() }
    val pressed by presses.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.965f else 1f, KirieMotion.quick(), label = "widgetPress")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); held.value = false } }
                .clickable(presses, indication = null, onClickLabel = clickLabel, onClick = onClick)
                .liveBounds(bounds)
                .longPressDrag(
                    drag = drag,
                    bounds = { bounds.current() },
                    payload = { grab ->
                        if (draggable) DragPayload(DragSource.Placed(item.id), spanX = item.spanX, spanY = item.spanY, grab = grab, preview = preview) else null
                    },
                    onLongPress = { held.value = true; menuOpen = true; onLongPress() },
                    onDragStarted = { menuOpen = false },
                )
                .semantics {
                    // The press itself is a raw gesture, which TalkBack can't see.
                    onLongClick("Show menu") { menuOpen = true; true }
                }
                .alpha(if (beingDragged) 0.3f else 1f)
                .dragPreview(preview, beingDragged)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
            contentAlignment = Alignment.Center,
        ) { CompositionLocalProvider(LocalHeld provides held) { content() } }
        WidgetMenu(title, menuOpen, menuActions) { menuOpen = false }
    }
}

/** Whether the finger on this widget has already opened its menu. */
private val LocalHeld = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/**
 * For buttons on a widget's card: runs the action, unless this touch was a long press. A button
 * would otherwise also count the finger leaving the long-press menu as a tap.
 */
@Composable
internal fun rememberTap(action: () -> Unit): () -> Unit {
    val held = LocalHeld.current
    val run by rememberUpdatedState(action)
    return remember(held) { { if (!held.value) run() } }
}

/** Today: the weekday, and the date as big as the card allows. Longer cards add what's coming up. */
@Composable
internal fun DateFace(now: Long, events: List<AgendaEvent>?) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val wide = w >= h * 1.35f
        val tall = h >= w * 1.35f
        val pad = minOf(w, h) * 0.11f
        when {
            // One row of cells: the number with the words beside it.
            h < 130.dp && w > h * 1.2f -> Row(Modifier.fillMaxSize().padding(horizontal = pad * 1.8f), verticalAlignment = Alignment.CenterVertically) {
                DayNumber(now, h * 0.6f)
                DayWords(now, Modifier.padding(start = 12.dp).weight(1f))
                if (events != null && w > 280.dp) AgendaList(events, now, 1, Modifier.weight(1.4f))
            }
            events != null && wide -> Row(Modifier.fillMaxSize().padding(pad), verticalAlignment = Alignment.CenterVertically) {
                DateBlock(now, minOf(h, w * 0.44f) - pad * 2, Modifier.weight(0.8f))
                AgendaList(events, now, ((h - pad * 2) / AgendaRow).toInt().coerceIn(1, 5), Modifier.padding(start = 16.dp).weight(1f))
            }
            events != null && tall -> Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.SpaceBetween) {
                val side = w - pad * 2
                DateBlock(now, side)
                AgendaList(events, now, ((h - pad * 3 - side) / AgendaRow).toInt().coerceIn(1, 6))
            }
            else -> Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.CenterStart) {
                DateBlock(now, minOf(w, h) - pad * 2, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The weekday over the date, filling about [side] each way. */
@Composable
internal fun DateBlock(now: Long, side: Dp, modifier: Modifier = Modifier) {
    val look = widgetLook()
    Column(modifier) {
        Row {
            Text(DateFormat.format("EEE", now).toString(), maxLines = 1, style = widgetText((side * 0.15f).numeral(), look.strong, FontWeight.Bold))
            Text(DateFormat.format(" MMM", now).toString(), maxLines = 1, softWrap = false, style = widgetText((side * 0.15f).numeral(), look.dim))
        }
        DayNumber(now, side * 0.74f)
    }
}

@Composable
private fun DayNumber(now: Long, size: Dp) {
    Text(DateFormat.format("d", now).toString(), maxLines = 1, softWrap = false, style = widgetText(size.numeral(), widgetLook().bright, FontWeight.Bold, line = 1f))
}

@Composable
private fun DayWords(now: Long, modifier: Modifier) {
    val look = widgetLook()
    Column(modifier) {
        Text(DateFormat.format("EEE", now).toString(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(18.dp.caption(), look.strong, FontWeight.Bold))
        Text(DateFormat.format("MMM", now).toString(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(15.dp.caption(), look.dim))
    }
}
