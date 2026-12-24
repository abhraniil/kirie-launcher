package dev.kirie.launcher.ui.home

import dev.kirie.launcher.ui.common.dragPreview
import androidx.compose.ui.graphics.rememberGraphicsLayer
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.longPressDrag
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Draws one of Kirie's own widgets other than the text clock (see [ClockWidget]). */
@Composable
internal fun BuiltinWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    when (item.kind) {
        KirieWidget.ANALOG_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            ShapeClock(Modifier.fillMaxSize().padding(6.dp))
        }
        KirieWidget.CALENDAR -> WidgetFrame(item, drag, draggable, "Calendar", menuActions, onLongPress, { SystemActions.openCalendar(context) }) {
            Glass(square = true) { CalendarPage(Modifier.fillMaxSize()) }
        }
        KirieWidget.BATTERY -> WidgetFrame(item, drag, draggable, "Battery", menuActions, onLongPress, { SystemActions.openBatterySettings(context) }) {
            Glass(pill = true) { BatteryCard(Modifier.fillMaxSize()) }
        }
        KirieWidget.CLOCK -> Unit
        else -> GlassWidget(item, drag, draggable, menuActions, onLongPress)
    }
}

/** Long-press for the menu, hold and move to drag, tap for [onClick]: shared by every Kirie widget. */
@Composable
internal fun WidgetFrame(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    title: String,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val beingDragged = drag.isDragging(DragSource.Placed(item.id))
    val preview = rememberGraphicsLayer()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClickLabel = "Open ${title.lowercase()}", onClick = onClick)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .longPressDrag(
                    drag = drag,
                    bounds = { bounds },
                    payload = { grab ->
                        if (draggable) DragPayload(DragSource.Placed(item.id), spanX = item.spanX, spanY = item.spanY, grab = grab, preview = preview) else null
                    },
                    onLongPress = { menuOpen = true; onLongPress() },
                    onDragStarted = { menuOpen = false },
                )
                .alpha(if (beingDragged) 0.3f else 1f)
                .dragPreview(preview, beingDragged),
            contentAlignment = Alignment.Center,
            content = content,
        )
        WidgetMenu(title, menuOpen, menuActions) { menuOpen = false }
    }
}

/**
 * Ticks every minute, on the minute, but only while Kirie is on screen: in the background
 * nothing draws these widgets, so waking up each minute just to recompose them wastes
 * battery. Coming back reads the time at once, and so does a change of time, time zone or
 * date (travel, daylight saving, setting the clock by hand), instead of up to a minute late.
 */
@Composable
internal fun rememberMinute(): Long {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000 - now % 60_000 + 50)
            }
        }
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { now = System.currentTimeMillis() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now
}

/** Today's date as a tile: the month small in the accent tone, the day large, the weekday under it. */
@Composable
private fun CalendarPage(modifier: Modifier) {
    val look = widgetLook()
    val now = rememberMinute()
    val month = DateFormat.format("MMM", now).toString()
    val day = DateFormat.format("d", now).toString()
    val weekday = DateFormat.format("EEEE", now).toString()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value).dp
        val daySize = with(LocalDensity.current) { (side * 0.42f).toSp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(month, maxLines = 1, style = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.4.sp, color = look.strong))
            Text(day, maxLines = 1, style = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = daySize, lineHeight = daySize, color = look.bright, fontFeatureSettings = "tnum"))
            Text(weekday, maxLines = 1, style = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, color = look.dim))
        }
    }
}

/** Battery level as a number beside a soft rounded bar; red when low, green while charging. */
@Composable
private fun BatteryCard(modifier: Modifier) {
    val context = LocalContext.current
    val look = widgetLook()
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        fun read(intent: Intent?) {
            intent ?: return
            val l = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (l >= 0 && scale > 0) level = l * 100 / scale
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        // ACTION_BATTERY_CHANGED is sticky: registering returns the current state right away.
        read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { context.unregisterReceiver(receiver) }
    }
    val low = level in 0..15 && !charging
    val bar = when {
        low -> Color(0xFFE5484D)
        charging -> if (look.dark) Color(0xFF34D399) else Color(0xFF0E9F6E)
        else -> look.strong
    }
    // Sized from the pill's height, with the sides kept clear of its rounded ends.
    BoxWithConstraints(modifier) {
        val h = maxHeight
        val numSize = (h.value * 0.27f).coerceIn(18f, 22f).sp
        Row(
            Modifier.fillMaxSize().padding(start = h * 0.32f, end = h * 0.32f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (level < 0) "–" else "$level%",
                maxLines = 1,
                style = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = numSize, lineHeight = numSize, color = look.bright, fontFeatureSettings = "tnum"),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        charging && level >= 100 -> "Full"
                        charging -> "Charging"
                        low -> "Low battery"
                        else -> "Battery"
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = look.dim),
                )
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(look.faint),
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(level.coerceIn(0, 100) / 100f).clip(CircleShape).background(bar))
                }
            }
        }
    }
}
