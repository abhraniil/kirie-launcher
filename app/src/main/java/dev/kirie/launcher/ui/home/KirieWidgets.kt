package dev.kirie.launcher.ui.home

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
            AnalogClockFace(Modifier.fillMaxSize().padding(6.dp))
        }
        KirieWidget.CALENDAR -> WidgetFrame(item, drag, draggable, "Calendar", menuActions, onLongPress, { SystemActions.openCalendar(context) }) {
            CalendarPage(Modifier.fillMaxSize().padding(6.dp))
        }
        KirieWidget.BATTERY -> WidgetFrame(item, drag, draggable, "Battery", menuActions, onLongPress, { SystemActions.openBatterySettings(context) }) {
            BatteryCard(Modifier.fillMaxSize().padding(6.dp))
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
                        if (draggable) DragPayload(DragSource.Placed(item.id), spanX = item.spanX, spanY = item.spanY, grab = grab) else null
                    },
                    onLongPress = { menuOpen = true; onLongPress() },
                    onDragStarted = { menuOpen = false },
                )
                .alpha(if (beingDragged) 0.3f else 1f),
            contentAlignment = Alignment.Center,
            content = content,
        )
        ItemMenu(title, menuOpen, menuActions) { menuOpen = false }
    }
}

/** A sheet of washi with the hard, offset shadow of a paper cut-out. */
@Composable
private fun PaperCard(modifier: Modifier, radius: Int = 18, content: @Composable BoxScope.() -> Unit) {
    val colors = KirieTheme.colors
    val shape = RoundedCornerShape(radius.dp)
    Box(modifier) {
        Box(Modifier.matchParentSize().offset(2.dp, 3.dp).background(colors.back.copy(alpha = 0.9f), shape))
        Box(Modifier.matchParentSize().background(colors.sheet.copy(alpha = 0.94f), shape), content = content)
    }
}

/**
 * Ticks every minute, on the minute, but only while Kirie is on screen: in the background
 * nothing draws these widgets, so waking up each minute just to recompose them wastes
 * battery. Coming back reads the time at once, and so does a change of time, time zone or
 * date (travel, daylight saving, setting the clock by hand), instead of up to a minute late.
 */
@Composable
private fun rememberMinute(): Long {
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

/** A paper dial with twelve ink ticks, ink hands and an accent pin. */
@Composable
private fun AnalogClockFace(modifier: Modifier) {
    val colors = KirieTheme.colors
    val now = rememberMinute()
    val cal = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val minutes = cal.get(Calendar.MINUTE)
    val hours = cal.get(Calendar.HOUR) + minutes / 60f
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = min(maxWidth.value, maxHeight.value).dp
        Box(Modifier.size(d)) {
            Box(Modifier.matchParentSize().offset(2.dp, 3.dp).background(colors.back.copy(alpha = 0.9f), androidx.compose.foundation.shape.CircleShape))
            Canvas(Modifier.matchParentSize()) {
                val r = size.minDimension / 2
                val c = center
                drawCircle(colors.sheet.copy(alpha = 0.95f), r, c)
                drawCircle(colors.line, r - 1.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0)
                    val outer = r * 0.86f
                    val inner = if (i % 3 == 0) r * 0.70f else r * 0.78f
                    drawLine(
                        if (i % 3 == 0) colors.ink else colors.muted,
                        Offset(c.x + (sin(a) * inner).toFloat(), c.y - (cos(a) * inner).toFloat()),
                        Offset(c.x + (sin(a) * outer).toFloat(), c.y - (cos(a) * outer).toFloat()),
                        strokeWidth = (if (i % 3 == 0) 2.2f else 1.2f).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                rotate(hours * 30f, c) {
                    drawLine(colors.ink, c, Offset(c.x, c.y - r * 0.45f), 4.dp.toPx(), StrokeCap.Round)
                }
                rotate(minutes * 6f, c) {
                    drawLine(colors.ink, Offset(c.x, c.y + r * 0.1f), Offset(c.x, c.y - r * 0.66f), 2.6.dp.toPx(), StrokeCap.Round)
                }
                drawCircle(colors.accent, 4.dp.toPx(), c)
            }
        }
    }
}

/** A tear-off calendar page: the month on an accent band, the day big in Mincho, the weekday under it. */
@Composable
private fun CalendarPage(modifier: Modifier) {
    val colors = KirieTheme.colors
    val now = rememberMinute()
    val month = DateFormat.format("MMMM", now).toString().uppercase()
    val day = DateFormat.format("d", now).toString()
    val weekday = DateFormat.format("EEEE", now).toString()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value).dp
        PaperCard(Modifier.size(side * 0.92f, side)) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(side * 0.2f)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(month, maxLines = 1, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 2.sp, color = colors.onAccent))
                }
                val daySize = with(LocalDensity.current) { (side * 0.44f).toSp() }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(day, maxLines = 1, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = daySize, lineHeight = daySize, color = colors.ink))
                }
                Text(
                    weekday, maxLines = 1,
                    style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.muted),
                    modifier = Modifier.padding(bottom = side * 0.07f),
                )
            }
        }
    }
}

/** Battery level as a Mincho number with a thin ink bar; vermilion when low, a mark while charging. */
@Composable
private fun BatteryCard(modifier: Modifier) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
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
    PaperCard(modifier) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (level < 0) "–" else "$level",
                maxLines = 1,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, color = if (low) colors.accent else colors.ink),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        charging && level >= 100 -> "Full"
                        charging -> "% · Charging"
                        low -> "% · Low"
                        else -> "% battery"
                    },
                    maxLines = 1,
                    style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.muted),
                )
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.well),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(level.coerceIn(0, 100) / 100f)
                            .background(if (low) colors.accent else if (charging) colors.accent.copy(alpha = 0.8f) else colors.ink),
                    )
                }
            }
        }
    }
}
