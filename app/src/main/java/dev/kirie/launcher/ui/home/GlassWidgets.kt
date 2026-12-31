package dev.kirie.launcher.ui.home

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.NoteStore
import dev.kirie.launcher.data.WidgetTone
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.settings.titleStyle
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/*
 * Kirie's clocks, torch, note and alarm, and the switchboard for the bigger widgets, which have
 * files of their own. They share one look (see WidgetLook.kt) and tick only while they can be
 * seen (see WidgetTime.kt).
 */

/** Draws one of the widgets below, or nothing if [item] isn't one. */
@Composable
internal fun GlassWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    when (item.kind) {
        KirieWidget.NOTIFICATIONS -> NotificationsWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.NEWS -> NewsWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.ANALOG_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            ShapeClockFace(rememberMinute())
        }
        KirieWidget.SECONDS_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            Glass { SecondsClockFace(rememberTime(1_000)) }
        }
        KirieWidget.SWEEP_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            DialClockFace(rememberTime(1_000))
        }
        KirieWidget.BATTERY -> WidgetFrame(item, drag, draggable, "Battery", menuActions, onLongPress, { SystemActions.openBatterySettings(context) }) {
            Glass(pill = true) { BatteryPill(rememberBattery()) }
        }
        KirieWidget.BATTERY_RING -> WidgetFrame(item, drag, draggable, "Battery", menuActions, onLongPress, { SystemActions.openBatterySettings(context) }) {
            Glass(round = item.isSquare) { BatteryRing(rememberBattery()) }
        }
        KirieWidget.PROGRESS -> {
            // Tap flips between "how far through" and "how long is left", like Pixel's Clock widget.
            var showLeft by rememberSaveable(item.id) { mutableStateOf(false) }
            WidgetFrame(item, drag, draggable, "Progress", menuActions, onLongPress, { showLeft = !showLeft }) {
                Glass(square = item.isSquare) { ProgressFace(rememberMinute(), showLeft) }
            }
        }
        KirieWidget.NEXT_ALARM -> WidgetFrame(item, drag, draggable, "Alarm", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            Glass(pill = true) { NextAlarm() }
        }
        KirieWidget.TORCH -> TorchWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.NOTE -> NoteWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.GLANCE -> GlanceWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.NOW_PLAYING -> NowPlayingWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.SCREEN_TIME -> ScreenTimeWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.WEATHER, KirieWidget.FORECAST -> WeatherWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.TODO -> TodoWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.HABIT -> HabitWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.COUNTDOWN -> CountdownWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.PEOPLE -> PeopleWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.PHOTO -> PhotoWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.SUN -> SunWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.SUGGESTED -> SuggestedWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.AGENDA -> AgendaWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.CONTROLS -> ControlsWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.COUNTER -> CounterWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.TIMER -> TimerWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.YEAR -> WidgetFrame(item, drag, draggable, "Year in dots", menuActions, onLongPress, { SystemActions.openCalendar(context) }) {
            Glass(square = item.isSquare, corners = CardCorners) { YearFace(rememberMinute()) }
        }
        KirieWidget.STACKED_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            StackedClockFace(rememberMinute())
        }
        KirieWidget.WORD_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            WordClockFace(rememberMinute())
        }
        KirieWidget.STICKER_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            StickerClockFace(rememberMinute())
        }
        KirieWidget.FLIP_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            FlipClockFace(rememberMinute())
        }
        KirieWidget.DOT_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            DotClockFace(rememberMinute())
        }
        KirieWidget.TAPE_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            TapeClockFace(rememberMinute())
        }
        KirieWidget.ORBIT_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            OrbitClockFace(rememberMinute())
        }
        KirieWidget.POSTER_CLOCK -> WidgetFrame(item, drag, draggable, "Clock", menuActions, onLongPress, { SystemActions.openClock(context) }) {
            PosterClockFace(rememberMinute())
        }
        KirieWidget.WORLD_CLOCK -> WorldClockWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.APP_PANEL, KirieWidget.CARD_CLOCK, KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
        KirieWidget.WEEK, KirieWidget.AGE, KirieWidget.BATTERY_BAR, KirieWidget.TILES, KirieWidget.PHONE_STATUS,
        -> LookWidget(item, drag, draggable, menuActions, onLongPress)
        else -> Unit
    }
}

/** "14:05" or "2:05", without am or pm. */
private fun clockText(time: Long, is24: Boolean) = DateFormat.format(if (is24) "HH:mm" else "h:mm", time).toString()

/**
 * The time as wide as the card, and under it a ruler of the minute: 60 marks that fill as the
 * seconds go by. Only the ruler and the seconds beside it change each second.
 */
@Composable
internal fun SecondsClockFace(time: LongState) {
    val look = widgetLook()
    val minute by remember(time) { derivedStateOf { time.longValue / 60_000 } }
    val now = minute * 60_000
    // Read each time: the 12/24-hour setting can change while Kirie keeps running for weeks.
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hm = clockText(now, is24)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 130.dp
        val sides = if (low) maxHeight * 0.32f else 22.dp
        val ends = if (low) 10.dp else 18.dp
        // The date over the time and the seconds under it come first, or the seconds are cut off.
        val line = with(LocalDensity.current) { 16.dp.caption().toDp() } * 1.35f
        val room = maxHeight - ends * 2 - line * (if (low) 1 else 2)
        // As big as fits: digits are about 0.64 of their height wide, the colon 0.27.
        val big = minOf(maxHeight * (if (low) 0.6f else 0.54f), room * 0.92f, (maxWidth - sides * 2) / ((hm.length - 1) * 0.64f + 0.27f))
        Column(Modifier.fillMaxSize().padding(horizontal = sides, vertical = ends), verticalArrangement = Arrangement.SpaceBetween) {
            if (!low) {
                Row {
                    Text(
                        DateFormat.format("EEEE, d MMMM", now).toString(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = widgetText(16.dp.caption(), look.strong, FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    if (!is24) Text(DateFormat.format("a", now).toString().lowercase(), maxLines = 1, style = widgetText(16.dp.caption(), look.dim))
                }
            }
            Text(
                hm, maxLines = 1, softWrap = false, style = widgetText(big.numeral(), look.bright, FontWeight.Bold, line = 1f),
                // Gets what the lines over and under it leave, so that those are always whole.
                modifier = Modifier.weight(1f).wrapContentHeight(unbounded = true).align(Alignment.CenterHorizontally),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.weight(1f).height(if (low) 8.dp else 14.dp)) {
                    val seconds = (time.longValue / 1000 % 60).toInt()
                    val gap = size.width / 60
                    for (i in 0 until 60) {
                        val x = gap * (i + 0.5f)
                        val inset = if (i % 15 == 0) 0f else size.height * 0.2f
                        drawLine(if (i <= seconds) look.strong else look.faint, Offset(x, inset), Offset(x, size.height - inset), gap * 0.5f, StrokeCap.Round)
                    }
                }
                Seconds(time)
            }
        }
    }
}

/** On its own, so that a new second recomposes this text and nothing else. */
@Composable
private fun Seconds(time: LongState) {
    Text(
        DateFormat.format("ss", time.longValue).toString(),
        maxLines = 1,
        style = widgetText(16.dp.caption(), widgetLook().strong, FontWeight.Bold),
        modifier = Modifier.padding(start = 10.dp),
    )
}

/** Where the hands stand: hours 0 to 12 and minutes 0 to 60. */
private fun hands(time: Long): Pair<Float, Float> {
    val c = Calendar.getInstance().apply { timeInMillis = time }
    val minutes = c.get(Calendar.MINUTE).toFloat()
    return (c.get(Calendar.HOUR) + minutes / 60f) to minutes
}

/** The time in words, for a clock that TalkBack can't read off its hands. */
@Composable
private fun Modifier.saysTime(time: Long): Modifier {
    val words = clockText(time, DateFormat.is24HourFormat(LocalContext.current))
    return semantics { contentDescription = words }
}

/** A round dial: a stout mark for every hour, thick round hands, and the second as a dot going round the edge. */
@Composable
internal fun DialClockFace(time: LongState) {
    val look = widgetLook()
    val minute by remember(time) { derivedStateOf { time.longValue / 60_000 } }
    val (hours, minutes) = remember(minute) { hands(minute * 60_000) }
    Canvas(Modifier.fillMaxSize().padding(6.dp).saysTime(minute * 60_000)) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(look.fill, r, c)
        for (i in 0 until 12) {
            val quarter = i % 3 == 0
            rotate(i * 30f, c) {
                drawLine(if (quarter) look.bright else look.container, Offset(c.x, c.y - r * 0.88f), Offset(c.x, c.y - r * (if (quarter) 0.74f else 0.82f)), r * 0.055f, StrokeCap.Round)
            }
        }
        rotate(hours * 30f, c) { drawLine(look.bright, c, Offset(c.x, c.y - r * 0.4f), r * 0.13f, StrokeCap.Round) }
        rotate(minutes * 6f, c) { drawLine(look.bright, c, Offset(c.x, c.y - r * 0.64f), r * 0.075f, StrokeCap.Round) }
        drawCircle(look.fill, r * 0.03f, c)
        rotate((time.longValue / 1000 % 60) * 6f, c) { drawCircle(look.strong, r * 0.075f, Offset(c.x, c.y - r * 0.85f)) }
    }
}

/**
 * A Material "cookie": a circle with [lobes] soft scallops round its edge, like the shaped
 * clock faces on Android 16. [depth] is how deep each scallop dips, as a share of the radius.
 */
internal fun cookiePath(c: Offset, r: Float, lobes: Int = 12, depth: Float = 0.05f): Path {
    val path = Path()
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

/** A scalloped clock straight on the wallpaper, in a full accent tone: no marks, just two very thick hands. */
@Composable
internal fun ShapeClockFace(now: Long) {
    val look = widgetLook()
    val (hours, minutes) = remember(now) { hands(now) }
    // A colour of its own fills the whole face.
    val face = LocalWidgetLook.current?.fill ?: SolidColor(look.container)
    Canvas(Modifier.fillMaxSize().padding(6.dp).saysTime(now)) {
        val r = size.minDimension / 2
        val c = center
        drawPath(cookiePath(c, r, depth = 0.09f), face)
        rotate(hours * 30f, c) { drawLine(look.bright, c, Offset(c.x, c.y - r * 0.36f), r * 0.2f, StrokeCap.Round) }
        rotate(minutes * 6f, c) { drawLine(look.strong, c, Offset(c.x, c.y - r * 0.62f), r * 0.13f, StrokeCap.Round) }
        drawCircle(face, r * 0.04f, c)
    }
}

/** Follows the next alarm set on the phone. */
@Composable
private fun NextAlarm() {
    val context = LocalContext.current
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
    val now = rememberMinute()
    LaunchedEffect(now) { if (next in 1..now) next = nextAlarm(context) }
    NextAlarmFace(next, now)
}

/**
 * The alarm in a pill: a clock in a solid circle that sits in the pill's round end, and the time
 * beside it. Everything scales with the pill's height. [next] is 0 without an alarm.
 */
@Composable
internal fun NextAlarmFace(next: Long, now: Long) {
    val look = widgetLook()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val icon = h * 0.68f
        // Words may reach a little further into the round end than the big digits.
        Row(Modifier.fillMaxSize().padding(start = (h - icon) / 2, end = h * if (next > 0L) 0.24f else 0.12f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(icon).background(if (next > 0L) look.strong else look.soft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = if (next > 0L) look.onStrong else look.strong, modifier = Modifier.size(icon * 0.52f))
            }
            Spacer(Modifier.width(h * 0.14f))
            Column {
                val small = widgetText((h * 0.17f).coerceIn(12.dp, 14.dp).numeral(), look.dim)
                if (next > 0L) {
                    val shown = clockText(next, is24)
                    // "11:15 am" is a lot for a narrow pill: smaller digits rather than a cut-off time.
                    val room = this@BoxWithConstraints.maxWidth - (h + icon) / 2 - h * 0.38f
                    val big = minOf(h * 0.34f, 26.dp, room / (shown.length * 0.6f + if (is24) 0f else 1.1f)).numeral()
                    Text(
                        buildAnnotatedString {
                            append(shown)
                            if (!is24) withStyle(SpanStyle(fontSize = big * 0.55f)) { append(DateFormat.format(" a", next).toString().lowercase()) }
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = widgetText(big, look.bright, FontWeight.Bold, line = 1.1f),
                    )
                    val day = when (daysBetween(now, next)) {
                        0 -> "Today"
                        1 -> "Tomorrow"
                        else -> DateFormat.format("EEE", next).toString()
                    }
                    Text(alarmSubtitle(day, next - now, compact = true), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = small)
                } else {
                    val full = (h * 0.24f).coerceAtMost(18.dp).numeral()
                    Text(
                        "No alarm",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        // Smaller words on a narrow pill rather than cut-off ones, like the time.
                        autoSize = TextAutoSize.StepBased(minFontSize = full * 0.6f, maxFontSize = full, stepSize = 0.5.sp),
                        style = widgetText(full, look.bright, FontWeight.SemiBold),
                    )
                    Text("Tap to set", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = small)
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

/** The phone's torch: whether it is on, whoever turned it on, and a switch for it. */
internal class Torch(val on: Boolean, val toggle: () -> Unit)

@Composable
internal fun rememberTorch(): Torch {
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
    return Torch(on) {
        if (torchId == null) android.widget.Toast.makeText(context, "This phone has no torch", android.widget.Toast.LENGTH_SHORT).show()
        else runCatching { camera?.setTorchMode(torchId, !on) }.onFailure {
            android.widget.Toast.makeText(context, "The torch can't be used while the camera is busy", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

/** Turns the phone's torch on and off. */
@Composable
private fun TorchWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val torch = rememberTorch()
    WidgetFrame(item, drag, draggable, "Torch", menuActions, onLongPress, onClick = torch.toggle) { TorchFace(torch.on) }
}

/** A calm round button while it is off; a solid accent cookie, turning a little as it grows its edge, while it is on. */
@Composable
internal fun TorchFace(on: Boolean) {
    val look = widgetLook()
    val lit = animateFloatAsState(if (on) 1f else 0f, KirieMotion.spatial(), label = "torch")
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val d = minOf(maxWidth, maxHeight) * 0.84f
        Canvas(Modifier.size(d)) {
            val shape = cookiePath(center, size.minDimension / 2, lobes = 8, depth = 0.16f * lit.value.coerceAtLeast(0f))
            rotate(lit.value * 22.5f) {
                if (on) drawPath(shape, look.strong) else drawPath(shape, look.fill)
            }
        }
        Icon(
            if (on) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
            contentDescription = if (on) "Torch on" else "Torch off",
            tint = if (on) look.onStrong else look.bright,
            modifier = Modifier.size(d * 0.42f),
        )
    }
}

/** A few words of your own, kept per widget. */
@Composable
private fun NoteWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    var text by remember(item.id) { mutableStateOf(NoteStore.get(context, item.id)) }
    DisposableEffect(item.id) {
        val prefs = NoteStore.prefs(context)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == item.id) text = p.getString(item.id, "").orEmpty()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    WidgetFrame(item, drag, draggable, "Note", menuActions, onLongPress, { editing = true }) {
        Glass(square = item.isSquare) { NoteFace(text, plain = item.tone != WidgetTone.AUTO) }
    }
    if (editing) NoteDialog(item.id) { editing = false }
}

/** The first line as a heading, the rest under it. */
@Composable
internal fun NoteFace(text: String, plain: Boolean = false) {
    val look = widgetLook()
    val title = text.trim().substringBefore('\n')
    val rest = text.trim().substringAfter('\n', "").trim()
    val paper = if (plain) Modifier else Modifier.background(look.soft)
    if (title.isEmpty()) {
        BoxWithConstraints(Modifier.fillMaxSize().then(paper)) {
            // On a low card both are smaller, so the words stay whole.
            val low = maxHeight < 130.dp
            Column(Modifier.fillMaxSize().padding(if (low) 12.dp else 16.dp)) {
                Box(Modifier.size(if (low) 32.dp else 48.dp).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(if (low) 20.dp else 28.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "Write a note",
                    maxLines = if (low) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = widgetText((if (low) 14.dp else 18.dp).caption(), look.bright, FontWeight.Bold),
                )
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().then(paper).padding(16.dp)) {
        // A heading that is really a paragraph is set as one.
        val heading = title.length <= 40
        Text(
            title,
            maxLines = if (heading && rest.isNotEmpty()) 2 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
            style = if (heading) widgetText(19.dp.caption(), look.bright, FontWeight.Bold) else widgetText(15.dp.caption(), look.bright, line = 1.35f),
        )
        if (rest.isNotEmpty()) {
            Text(rest, overflow = TextOverflow.Ellipsis, style = widgetText(15.dp.caption(), look.bright, line = 1.35f), modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun NoteDialog(id: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember(id) { mutableStateOf(NoteStore.get(context, id)) }
    val save = {
        NoteStore.set(context, id, text.trim())
        onDismiss()
    }
    WidgetDialog("Note", save) {
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(400) },
            minLines = 5,
            maxLines = 10,
            textStyle = titleStyle().copy(lineHeight = 23.sp),
            cursorBrush = SolidColor(KirieTheme.colors.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Note" },
            decorationBox = { inner ->
                Box(Modifier.background(KirieTheme.colors.well, KirieShapes.Card).padding(horizontal = 20.dp, vertical = 16.dp)) {
                    if (text.isEmpty()) Text("The first line is the heading", style = titleStyle().copy(color = KirieTheme.colors.muted))
                    inner()
                }
            },
        )
    }
}
