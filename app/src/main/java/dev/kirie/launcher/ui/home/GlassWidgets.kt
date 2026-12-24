package dev.kirie.launcher.ui.home

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.NoteStore
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Kirie's modern widgets: soft tonal cards (see WidgetLook.kt), clean sans-serif numbers, one accent.
 * Each widget ticks only while Kirie is in front, so nothing runs in the background.
 */

private val Sans = FontFamily.SansSerif

// Bright Material colours, one per meaning, so the glass widgets read at a glance.
private val Mint = Color(0xFF34D399)
private val Coral = Color(0xFFFF6B6B)
private val Amber = Color(0xFFFBBF24)

/** Draws one of the glass widgets, or returns false if [item] isn't one. */
@Composable
internal fun GlassWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
): Boolean {
    val context = LocalContext.current
    var editingNote by remember { mutableStateOf(false) }
    when (item.kind) {
        KirieWidget.SECONDS_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) { Glass { SecondsClock() } }
        KirieWidget.SWEEP_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) { SweepClock(Modifier.fillMaxSize().padding(6.dp)) }
        KirieWidget.MONTH -> WidgetFrame(item, drag, draggable, "Calendar", menuActions, onLongPress, { SystemActions.openCalendar(context) }) { Glass { MonthGrid() } }
        KirieWidget.BATTERY_RING -> WidgetFrame(item, drag, draggable, "Battery", menuActions, onLongPress, { SystemActions.openBatterySettings(context) }) { Glass(round = true) { BatteryRing() } }
        KirieWidget.PROGRESS -> {
            // Tap flips between "how far through" and "how long is left", like Pixel's Clock widget.
            var showLeft by rememberSaveable(item.id) { mutableStateOf(false) }
            WidgetFrame(item, drag, draggable, "Progress", menuActions, onLongPress, { showLeft = !showLeft }) { Glass { TimeProgress(showLeft) } }
        }
        KirieWidget.NEXT_ALARM -> WidgetFrame(item, drag, draggable, "Alarm", menuActions, onLongPress, { SystemActions.openClock(context) }) { Glass(pill = true) { NextAlarm() } }
        KirieWidget.TORCH -> TorchWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.NOTE -> WidgetFrame(item, drag, draggable, "Note", menuActions, onLongPress, { editingNote = true }) { Glass(square = true) { NoteText(item.id) } }
        KirieWidget.GLANCE -> GlanceWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.NOW_PLAYING -> NowPlayingWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.SCREEN_TIME -> ScreenTimeWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.WEATHER, KirieWidget.FORECAST -> WeatherWidget(item, drag, draggable, menuActions, onLongPress)
        else -> return false
    }
    if (editingNote) NoteDialog(item.id) { editingNote = false }
    return true
}

/** The time now, refreshed every [stepMs] while Kirie is resumed (aligned to the step). */
@Composable
private fun rememberNow(stepMs: Long): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, stepMs) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(stepMs - now % stepMs + 15)
            }
        }
    }
    return now
}

/** Hours and minutes large in the accent tone, the seconds ticking in a small chip beside them, the date underneath. */
@Composable
private fun SecondsClock() {
    val context = LocalContext.current
    val look = widgetLook()
    val now = rememberNow(1_000)
    // Read each time: the 12/24-hour setting can change while Kirie keeps running for weeks.
    val is24 = DateFormat.is24HourFormat(context)
    val hm = DateFormat.format(if (is24) "HH:mm" else "h:mm", now).toString()
    val sec = DateFormat.format("ss", now).toString()
    val date = DateFormat.format("EEEE, d MMMM", now).toString()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        // Fit the time to the card: well over half its height, and never wider than it with the chip beside it.
        val big = with(LocalDensity.current) { min(maxHeight.toPx() * 0.6f, maxWidth.toPx() / (hm.length * 0.52f + 1.1f)).toSp() }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hm,
                    maxLines = 1,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = big, lineHeight = big, color = look.strong, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
                )
                Column(Modifier.padding(start = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(CircleShape).background(look.soft).padding(horizontal = 9.dp, vertical = 3.dp)) {
                        Text(sec, maxLines = 1, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = big * 0.3f, color = look.strong, fontFeatureSettings = "tnum"))
                    }
                    if (!is24) {
                        Text(
                            DateFormat.format("a", now).toString().lowercase(),
                            maxLines = 1,
                            style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = big * 0.22f, color = look.dim),
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
            Text(date, maxLines = 1, style = TextStyle(fontFamily = Sans, fontSize = (big.value * 0.2f).coerceIn(13f, 18f).sp, letterSpacing = 0.2.sp, color = look.dim), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** A round dial on the widget card: fine minute ticks, rounded hands and a sweeping accent seconds hand. */
@Composable
private fun SweepClock(modifier: Modifier) {
    val look = widgetLook()
    val now = rememberNow(1_000)
    val cal = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val seconds = cal.get(Calendar.SECOND)
    val minutes = cal.get(Calendar.MINUTE) + seconds / 60f
    val hours = cal.get(Calendar.HOUR) + minutes / 60f
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = min(maxWidth.value, maxHeight.value).dp
        Canvas(Modifier.size(d)) {
            val r = size.minDimension / 2
            val c = center
            drawCircle(look.fill, r, c)
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0)
                val major = i % 5 == 0
                val outer = r * 0.88f
                val inner = if (major) r * 0.78f else r * 0.84f
                drawLine(
                    if (major) look.dim else look.faint,
                    Offset(c.x + (sin(a) * inner).toFloat(), c.y - (cos(a) * inner).toFloat()),
                    Offset(c.x + (sin(a) * outer).toFloat(), c.y - (cos(a) * outer).toFloat()),
                    strokeWidth = (if (major) 2.2f else 1.2f).dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            rotate(hours * 30f, c) { drawLine(look.bright, c, Offset(c.x, c.y - r * 0.44f), 6.dp.toPx(), StrokeCap.Round) }
            rotate(minutes * 6f, c) { drawLine(look.bright, c, Offset(c.x, c.y - r * 0.68f), 4.dp.toPx(), StrokeCap.Round) }
            rotate(seconds * 6f, c) { drawLine(look.strong, Offset(c.x, c.y + r * 0.14f), Offset(c.x, c.y - r * 0.78f), 1.6.dp.toPx(), StrokeCap.Round) }
            drawCircle(look.strong, 4.dp.toPx(), c)
        }
    }
}

/**
 * A Material "cookie": a circle with [lobes] soft scallops round its edge, like the shaped
 * clock faces on Android 16. [depth] is how deep each scallop dips, as a share of the radius.
 */
internal fun cookiePath(c: Offset, r: Float, lobes: Int = 12, depth: Float = 0.05f): androidx.compose.ui.graphics.Path {
    val path = androidx.compose.ui.graphics.Path()
    val steps = lobes * 24
    for (i in 0..steps) {
        val t = 2 * Math.PI * i / steps
        val rr = r * (1 - depth * (1 - cos(lobes * t)) / 2)
        val x = c.x + (rr * sin(t)).toFloat()
        val y = c.y - (rr * cos(t)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/**
 * A scalloped clock straight on the wallpaper: no ticks, four dots for the quarters, chunky
 * rounded hands, the minute hand in the accent tone. Updates each minute.
 */
@Composable
internal fun ShapeClock(modifier: Modifier) {
    val look = widgetLook()
    val now = rememberNow(60_000)
    val cal = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val minutes = cal.get(Calendar.MINUTE).toFloat()
    val hours = cal.get(Calendar.HOUR) + minutes / 60f
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = min(maxWidth.value, maxHeight.value).dp
        Canvas(Modifier.size(d)) {
            val r = size.minDimension / 2
            val c = center
            drawPath(cookiePath(c, r), look.fill)
            for (i in 0 until 4) {
                val a = Math.toRadians(i * 90.0)
                drawCircle(look.dim, 2.6.dp.toPx(), Offset(c.x + (sin(a) * r * 0.74f).toFloat(), c.y - (cos(a) * r * 0.74f).toFloat()))
            }
            rotate(hours * 30f, c) { drawLine(look.bright, c, Offset(c.x, c.y - r * 0.4f), 9.dp.toPx(), StrokeCap.Round) }
            rotate(minutes * 6f, c) { drawLine(look.strong, c, Offset(c.x, c.y - r * 0.62f), 6.dp.toPx(), StrokeCap.Round) }
            drawCircle(look.bright, 3.dp.toPx(), c)
        }
    }
}

/** This month as a small grid, today in an accent circle. */
@Composable
private fun MonthGrid() {
    val look = widgetLook()
    val now = rememberNow(60_000)
    val cal = remember(now / 3_600_000) { Calendar.getInstance().apply { timeInMillis = now } }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val firstDay = cal.firstDayOfWeek
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val start = remember(cal) {
        val c = cal.clone() as Calendar
        c.set(Calendar.DAY_OF_MONTH, 1)
        (c.get(Calendar.DAY_OF_WEEK) - firstDay + 7) % 7
    }
    val names = remember(firstDay) {
        val c = Calendar.getInstance()
        (0 until 7).map { i ->
            c.set(Calendar.DAY_OF_WEEK, (firstDay - 1 + i) % 7 + 1)
            DateFormat.format("EEEEE", c).toString()
        }
    }
    val rows = (start + days + 6) / 7
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp)) {
        // Size the dates to the card: one cell is a seventh of the width, or a share of the height.
        val cell = minOf(maxWidth / 7, maxHeight / (rows + 2.2f))
        val density = LocalDensity.current
        val dayFont = with(density) { (cell * 0.4f).toSp() }.value.coerceIn(11f, 17f).sp
        val dot = (cell * 0.86f).coerceAtMost(36.dp)
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(start = 6.dp)) {
                Text(DateFormat.format("MMMM", now).toString(), style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = dayFont * 1.25f, color = look.strong))
                Text(DateFormat.format(" yyyy", now).toString(), style = TextStyle(fontFamily = Sans, fontSize = dayFont * 1.25f, color = look.dim))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                names.forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = dayFont * 0.85f, color = look.dim)) }
            }
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) {
                for (row in 0 until rows) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        for (col in 0 until 7) {
                            val day = row * 7 + col - start + 1
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (day in 1..days) {
                                    val isToday = day == today
                                    Box(
                                        Modifier
                                            .size(dot)
                                            .then(if (isToday) Modifier.background(look.strong, CircleShape) else Modifier),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "$day",
                                            style = TextStyle(
                                                fontFamily = Sans, fontSize = dayFont, fontFeatureSettings = "tnum",
                                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isToday) look.onStrong else if (day < today) look.dim else look.bright,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The battery as a thick rounded ring with the percentage inside; green while charging, red when low. */
@Composable
private fun BatteryRing() {
    val look = widgetLook()
    val battery = rememberBattery()
    val level = battery.level
    val charging = battery.charging
    val low = level in 0..15 && !charging
    val ring = when {
        low -> Coral
        charging -> if (look.dark) Mint else Color(0xFF0E9F6E)
        else -> look.strong
    }
    // While charging, a soft glow breathes along the ring, like the system's charging animation.
    // The animated value is only read while drawing, so the widget never recomposes per frame.
    val breath = if (charging && !battery.full) {
        rememberInfiniteTransition(label = "charging").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "breath",
        )
    } else null
    BoxWithConstraints(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value).dp
        val pctSize = with(LocalDensity.current) { (side * 0.2f).toSp() }
        Canvas(Modifier.fillMaxSize()) {
            val stroke = (side * 0.075f).toPx()
            val d = size.minDimension - stroke * 1.6f
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val sweep = 360f * level.coerceIn(0, 100) / 100f
            drawArc(look.faint, -90f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
            breath?.let { glow ->
                drawArc(ring.copy(alpha = 0.12f + 0.22f * glow.value), -90f, sweep, false, topLeft, Size(d, d), style = Stroke(stroke * 1.6f, cap = StrokeCap.Round))
            }
            drawArc(ring, -90f, sweep, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (level < 0) "–" else "$level%", style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = pctSize, lineHeight = pctSize, color = look.bright, fontFeatureSettings = "tnum"))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (charging && !battery.full) Icon(Icons.Rounded.Bolt, contentDescription = null, tint = ring, modifier = Modifier.size(14.dp))
                Text(
                    batteryCaption(charging, battery.full, battery.chargeLeftMillis),
                    maxLines = 1,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = (pctSize.value * 0.42f).coerceIn(10f, 14f).sp, letterSpacing = 0.3.sp, color = look.dim),
                )
            }
        }
    }
}

/** What the battery ring says under the percentage. */
internal fun batteryCaption(charging: Boolean, full: Boolean, chargeLeftMillis: Long): String = when {
    full -> "Full"
    !charging -> "Battery"
    chargeLeftMillis <= 0 -> "Charging"
    else -> {
        val minutes = ((chargeLeftMillis + 59_999) / 60_000).toInt()
        if (minutes < 60) "Full in ${minutes}m" else "Full in ${minutes / 60}h ${minutes % 60}m"
    }
}

private data class BatteryState(val level: Int, val charging: Boolean, val full: Boolean, val chargeLeftMillis: Long)

/**
 * Level (0–100, or -1 before the first reading), charging state, and on Android 9+ the
 * system's estimate of how long until full (-1 when it has none).
 */
@Composable
private fun rememberBattery(): BatteryState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(BatteryState(-1, false, false, -1L)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(BatteryManager::class.java)
        fun read(intent: Intent?) {
            intent ?: return
            val l = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val full = status == BatteryManager.BATTERY_STATUS_FULL
            val left = if (charging && !full && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { manager?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
            } else -1L
            state = BatteryState(if (l >= 0 && scale > 0) l * 100 / scale else state.level, charging, full, left)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/** How far through the day, week, month and year we are, as soft rounded bars. */
@Composable
private fun TimeProgress(showLeft: Boolean) {
    val look = widgetLook()
    val now = rememberNow(60_000)
    val spans = remember(now) { progressSpans(now) }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        // One tone, so the bars sit in the card's colour family like the other widgets.
        val tones = List(4) { look.strong }
        spans.forEachIndexed { i, span ->
            val fraction = span.fraction(now)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(span.label, Modifier.width(50.dp), style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = look.dim))
                Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(look.faint)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(CircleShape).background(tones[i]))
                }
                AnimatedContent(
                    targetState = if (showLeft) timeLeftLabel(span.end - now) else "${(fraction * 100).toInt()}%",
                    modifier = Modifier.width(48.dp),
                    transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
                    contentAlignment = Alignment.CenterEnd,
                    label = "progressValue",
                ) { value ->
                    Text(
                        value,
                        Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                        style = TextStyle(fontFamily = Sans, fontSize = 12.sp, color = look.bright, fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

/** One bar of the Progress widget: a stretch of time from [start] to [end]. */
internal data class ProgressSpan(val label: String, val start: Long, val end: Long) {
    fun fraction(now: Long): Float = ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f)
}

/**
 * Today, this week, this month and this year. Ends are found with calendar arithmetic
 * rather than fixed 24-hour days, so days that change the clock are still right.
 */
internal fun progressSpans(now: Long): List<ProgressSpan> {
    val c = Calendar.getInstance().apply { timeInMillis = now }
    fun midnight(adjust: (Calendar) -> Unit): Calendar = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        adjust(this)
    }
    fun after(from: Calendar, field: Int, amount: Int): Long = (from.clone() as Calendar).apply { add(field, amount) }.timeInMillis
    val day = midnight {}
    val week = midnight {
        val back = (it.get(Calendar.DAY_OF_WEEK) - it.firstDayOfWeek + 7) % 7
        it.add(Calendar.DAY_OF_MONTH, -back)
    }
    val month = midnight { it.set(Calendar.DAY_OF_MONTH, 1) }
    val year = midnight { it.set(Calendar.DAY_OF_YEAR, 1) }
    return listOf(
        ProgressSpan("Day", day.timeInMillis, after(day, Calendar.DAY_OF_MONTH, 1)),
        ProgressSpan("Week", week.timeInMillis, after(week, Calendar.DAY_OF_MONTH, 7)),
        ProgressSpan("Month", month.timeInMillis, after(month, Calendar.MONTH, 1)),
        ProgressSpan("Year", year.timeInMillis, after(year, Calendar.YEAR, 1)),
    )
}

internal fun progressParts(now: Long): List<Pair<String, Float>> = progressSpans(now).map { it.label to it.fraction(now) }

/** "42m", "7h", "12d": short enough for the Progress widget's value column. */
internal fun timeLeftLabel(millis: Long): String {
    val minutes = (millis.coerceAtLeast(0) + 59_999) / 60_000
    return when {
        minutes < 60 -> "${minutes}m"
        minutes < 48 * 60 -> "${(minutes + 30) / 60}h"
        else -> "${(minutes + 12 * 60) / (24 * 60)}d"
    }
}

/** The next alarm set on the phone, or "No alarm". */
@Composable
private fun NextAlarm() {
    val context = LocalContext.current
    val look = widgetLook()
    var next by remember { mutableLongStateOf(nextAlarm(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { next = nextAlarm(c) }
        }
        context.registerReceiver(receiver, IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    // Ticks once a minute for the "in 7h 20m" countdown; also notices an alarm that has
    // just rung, since the clock app doesn't always broadcast before the next one is due.
    val now = rememberNow(60_000)
    LaunchedEffect(now) { if (next in 1..now) next = nextAlarm(context) }
    // A pill on a one-row widget: the icon in an accent circle at the rounded end, the time beside it.
    // Everything scales with the pill's height, and the circle sits concentric with its rounded end.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val icon = (h * 0.54f).coerceIn(32.dp, 44.dp)
        val timeSize = (h.value * 0.24f).coerceIn(16f, 20f).sp
        val subSize = (h.value * 0.15f).coerceIn(10f, 12f).sp
        Row(Modifier.fillMaxSize().padding(start = (h - icon) / 2, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(icon).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(icon * 0.5f))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                if (next > 0L) {
                    val is24 = DateFormat.is24HourFormat(context)
                    Text(DateFormat.format(if (is24) "HH:mm" else "h:mm a", next).toString(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = timeSize, lineHeight = timeSize * 1.1f, color = look.bright, fontFeatureSettings = "tnum"))
                    val day = when (daysBetween(now, next)) {
                        0 -> "Today"
                        1 -> "Tomorrow"
                        else -> DateFormat.format("EEE", next).toString()
                    }
                    Text(alarmSubtitle(day, next - now, compact = true), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontSize = subSize, color = look.dim))
                } else {
                    Text("No alarm", maxLines = 1, softWrap = false, style = TextStyle(fontFamily = Sans, fontSize = timeSize * 0.8f, color = look.dim))
                }
            }
        }
    }
}

/**
 * "Tomorrow · in 7h 20m", like the system's "Alarm set for…" toast; just the day once it's a day
 * or more away. [compact] leaves the day out while the countdown is shown ("in 7h 20m"), for the
 * narrow Next alarm pill.
 */
internal fun alarmSubtitle(day: String, millisAway: Long, compact: Boolean = false): String {
    val minutes = ((millisAway.coerceAtLeast(0) + 59_999) / 60_000).toInt()
    val prefix = if (compact) "" else "$day · "
    return when {
        minutes >= 24 * 60 -> day
        minutes < 60 -> "${prefix}in ${minutes}m"
        minutes % 60 == 0 -> "${prefix}in ${minutes / 60}h"
        else -> "${prefix}in ${minutes / 60}h ${minutes % 60}m"
    }
}

/** Calendar days from [from] to [to] in the phone's time zone: 0 = same day, 1 = tomorrow. */
internal fun daysBetween(from: Long, to: Long): Int {
    fun dayStart(t: Long) = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val a = dayStart(from)
    val b = dayStart(to)
    var days = 0
    while (a.before(b) && days < 8) { a.add(Calendar.DAY_OF_MONTH, 1); days++ }
    return days
}

private fun nextAlarm(context: Context): Long =
    context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime ?: 0L

/** A round glass button that turns the torch on and off; lit in the accent colour while on. */
@Composable
private fun TorchWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    val camera = remember { context.getSystemService(CameraManager::class.java) }
    val torchId = remember {
        val cm = camera
        if (cm == null) null
        else runCatching {
            cm.cameraIdList.firstOrNull { id -> cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(camera, torchId) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchId) on = enabled
            }
        }
        camera?.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { camera?.unregisterTorchCallback(callback) }
    }
    val look = widgetLook()
    WidgetFrame(item, drag, draggable, "Torch", menuActions, onLongPress, onClick = {
        if (torchId == null) {
            android.widget.Toast.makeText(context, "This phone has no torch", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            runCatching { camera?.setTorchMode(torchId, !on) }
        }
    }) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val d = min(maxWidth.value, maxHeight.value).dp * 0.84f
            Box(
                Modifier
                    .size(d)
                    .clip(CircleShape)
                    .background(if (on) Brush.linearGradient(listOf(Amber, Color(0xFFFF9F1C))) else look.fill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (on) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = if (on) "Torch on" else "Torch off",
                    tint = if (on) Color(0xFF3D2600) else look.bright,
                    modifier = Modifier.size(d * 0.4f),
                )
            }
        }
    }
}

/** The note's text, kept per widget. */
@Composable
private fun NoteText(id: String) {
    val context = LocalContext.current
    val look = widgetLook()
    var text by remember(id) { mutableStateOf(NoteStore.get(context, id)) }
    DisposableEffect(id) {
        val prefs = NoteStore.prefs(context)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == id) text = p.getString(id, "").orEmpty()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
        Box(Modifier.size(28.dp).background(look.soft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = look.strong, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text.ifBlank { "Tap to write a note" },
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 19.sp, color = if (text.isBlank()) look.dim else look.bright),
        )
    }
}

@Composable
private fun NoteDialog(id: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember(id) { mutableStateOf(NoteStore.get(context, id)) }
    val colors = KirieTheme.colors
    val save = {
        NoteStore.set(context, id, text.trim())
        onDismiss()
    }
    Dialog(onDismissRequest = save) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
                Text("Note", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(400) },
                    minLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 8.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = save) { Text("Save") }
                }
            }
        }
    }
}
