package dev.kirie.launcher.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Countdown
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.SunDay
import dev.kirie.launcher.data.SunTimes
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.MonthGrid
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.settings.SwitchRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Days until a date, or since one. Tap to change it. */
@Composable
internal fun CountdownWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val countdown = remember(stored) { Countdown.decode(stored) }
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    WidgetFrame(item, drag, draggable, "Countdown", menuActions, onLongPress, { editing = true }) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (countdown.date == null) EmptyFace(Icons.Rounded.Event, "Countdown", "Tap to choose a day")
            else CountdownFace(countdown, dateOf(rememberMinute()))
        }
    }
    if (editing) CountdownDialog(countdown, { WidgetStore.set(context, item.id, it.encode()) }) { editing = false }
}

/** What it is, and how many days are left, as big as the card allows. */
@Composable
internal fun CountdownFace(countdown: Countdown, today: LocalDate) {
    val look = widgetLook()
    val target = countdown.target(today) ?: return
    val left = countdown.daysLeft(today) ?: return
    val number = if (left == 0L) "Today" else abs(left).toString()
    val unit = when {
        left == 0L -> ""
        left == 1L -> "day to go"
        left > 1 -> "days to go"
        left == -1L -> "day ago"
        else -> "days ago"
    }
    val title = countdown.title.ifBlank { "Countdown" }
    val day = remember(target) { target.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), if (target.year == today.year) "EEEdMMM" else "dMMMyyyy"))) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val roomForDate = h >= 160.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.2f)
        fun big(height: Dp, width: Dp) = minOf(height, width / (number.length * 0.64f))
        if (h < 140.dp && h >= 72.dp && w < 140.dp) Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.strong, FontWeight.Bold))
            Column {
                Text(number, maxLines = 1, softWrap = false, style = widgetText(big(h * 0.3f, w - 20.dp).numeral(), look.bright, FontWeight.Bold, line = 1f))
                Text(unit.ifEmpty { day }, maxLines = 1, softWrap = false, style = widgetText(12.dp.caption(), look.dim))
            }
        } else if (h < 120.dp) Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(number, maxLines = 1, softWrap = false, style = widgetText(big(h * 0.5f, w * 0.4f).numeral(), look.bright, FontWeight.Bold, line = 1f))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(16.dp.caption(), look.strong, FontWeight.Bold))
                Text(unit.ifEmpty { day }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
            }
        } else Column(Modifier.fillMaxSize().padding(if (roomForDate) 18.dp else 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.strong, FontWeight.Bold))
                // Without the room for all of it, the date goes: the number says the same.
                if (roomForDate || unit.isEmpty()) Text(day, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
            }
            Column {
                Text(number, maxLines = 1, softWrap = false, style = widgetText(big(h * 0.38f, w - 36.dp).numeral(), look.bright, FontWeight.Bold, line = 1f))
                if (unit.isNotEmpty()) Text(unit, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(15.dp.caption(), look.dim))
            }
        }
    }
}

@Composable
private fun CountdownDialog(countdown: Countdown, onChange: (Countdown) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(countdown.title) }
    val named = { countdown.copy(title = title.trim().take(40)) }
    val leave = {
        if (named() != countdown) onChange(named())
        onDismiss()
    }
    WidgetDialog("Countdown", leave) {
        PaperField(
            title, { title = it }, "Holiday, birthday, exam…",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        MonthGrid(countdown.date, LocalDate.now(), { onChange(named().copy(date = it)) }, Modifier.padding(top = 12.dp))
        SwitchRow("Every year", "", countdown.yearly) { onChange(named().copy(yearly = it)) }
    }
}

/** The year as a dot for every day: gone, today, and still to come. */
@Composable
internal fun YearFace(now: Long) {
    val look = widgetLook()
    val today = dateOf(now)
    val length = today.lengthOfYear()
    val left = length - today.dayOfYear
    val words = when (left) {
        0 -> "Last day"
        1 -> "1 day left"
        else -> "$left days left"
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 365 dots on one cell are only a grey patch: say the number instead.
        val number = (maxHeight * 0.36f).numeral()
        if (maxWidth < 120.dp && maxHeight < 120.dp) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$left", maxLines = 1, style = widgetText(number, look.bright, FontWeight.Bold, line = 1.05f))
                Text(if (left == 1) "day left" else "days left", maxLines = 1, softWrap = false, style = widgetText(12.dp.caption(), look.dim))
            }
            return@BoxWithConstraints
        }
        val low = maxHeight < 120.dp
        val pad = if (low) 12.dp else 18.dp
        // Next to the year there may be room for "5 left" only; one cell wide, that goes under it.
        val shortWords = if (left > 1 && maxWidth < 190.dp) "$left left" else words
        val slim = maxWidth < 130.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (slim) 10.dp else 18.dp, vertical = pad)) {
            if (!low && slim) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    Text("${today.year}", maxLines = 1, softWrap = false, style = widgetText(18.dp.caption(), look.bright, FontWeight.Bold))
                    Text(if (left == 0) words else "$left left", maxLines = 1, softWrap = false, style = widgetText(12.dp.caption(), look.dim))
                }
            } else if (!low) {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${today.year}", maxLines = 1, softWrap = false, style = widgetText(18.dp.caption(), look.bright, FontWeight.Bold), modifier = Modifier.weight(1f))
                    Text(shortWords, maxLines = 1, softWrap = false, style = widgetText(14.dp.caption(), look.dim))
                }
            }
            Canvas(Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = words }) {
                val columns = dotColumns(length, size.width, size.height)
                val rows = ceil(length / columns.toFloat()).toInt()
                val dot = minOf(size.width / columns, size.height / rows) * 0.34f
                // Spread over the whole card, so the last column and row meet its edges.
                val across = if (columns > 1) (size.width - dot * 2) / (columns - 1) else 0f
                val down = if (rows > 1) (size.height - dot * 2) / (rows - 1) else 0f
                for (i in 0 until length) {
                    val at = Offset(dot + i % columns * across, dot + i / columns * down)
                    when (i + 1) {
                        today.dayOfYear -> drawCircle(look.strong, dot * 1.45f, at)
                        in 1 until today.dayOfYear -> drawCircle(look.bright, dot, at)
                        else -> drawCircle(look.container, dot, at)
                    }
                }
            }
        }
    }
}

/** How many columns make [count] dots as big as they can be in [width] × [height]. */
internal fun dotColumns(count: Int, width: Float, height: Float): Int {
    if (width <= 0f || height <= 0f) return 1
    return (1..count).maxBy { columns -> minOf(width / columns, height / ceil(count / columns.toFloat())) }
}

/** Sunrise and sunset where the weather is for, worked out on the phone. */
@Composable
internal fun SunWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val weather = rememberWeather()
    var choosing by rememberSaveable(item.id) { mutableStateOf(false) }
    val place = weather.place
    WidgetFrame(
        item, drag, draggable, "Sunrise and sunset", menuActions, onLongPress,
        { if (weather.configured) openWeather(context, weather) else choosing = true },
        clickLabel = if (weather.configured) "Open weather" else "Choose a place",
    ) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (place == null) {
                EmptyFace(Icons.Rounded.WbTwilight, "Sunrise, sunset", if (weather.configured) "Finding where you are…" else "Choose a place")
            } else {
                val now = rememberMinute()
                // Sunrise in Paris is a time in Paris, wherever the phone is.
                val zone = weather.forecast?.zone ?: weather.forecast?.offset ?: ZoneId.systemDefault()
                val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                val days = remember(place, date) { listOf(date, date.plusDays(1)).map { SunTimes.on(it, place.latitude, place.longitude) } }
                SunFace(days[0], days[1], now, zone)
            }
        }
    }
    if (choosing) WeatherPlaceDialog { choosing = false }
}

/** The sun on its way over the horizon, and when it comes up and goes down. After sunset it is about [tomorrow]. */
@Composable
internal fun SunFace(today: SunDay, tomorrow: SunDay, now: Long, zone: ZoneId = ZoneId.systemDefault()) {
    val look = widgetLook()
    val context = LocalContext.current
    val day = if (today.set != null && now > today.set) tomorrow else today
    val clock = remember(zone, context) { DateFormat.getTimeFormat(context).apply { timeZone = TimeZone.getTimeZone(zone) } }
    val time = { at: Long -> clock.format(at) }
    val rise = day.rise
    val set = day.set
    val words = when {
        rise == null || set == null -> if (day.alwaysUp) "Up all day" else "Down all day"
        now < rise -> "Sunrise in ${timeLeft(rise - now)}"
        else -> "Sunset in ${timeLeft(set - now)}"
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 120.dp
        // Side by side under the path, both have to fit: a time such as "4:52 PM" is 3.8 times as wide as it is high.
        val most = with(LocalDensity.current) { (if (low) 15.dp * 2 else (maxWidth - 42.dp) / 2 / 3.8f).toSp() }
        val size = 15.dp.caption().let { if (it.value > most.value) most else it }
        val times = @Composable { align: Alignment.Horizontal, label: String, at: Long? ->
            Column(horizontalAlignment = align) {
                Text(label, maxLines = 1, softWrap = false, style = widgetText(12.dp.caption(), look.dim))
                Text(at?.let(time) ?: "–", maxLines = 1, softWrap = false, style = widgetText(size, look.bright, FontWeight.Bold))
            }
        }
        if (low && maxWidth < 200.dp) {
            // No room side by side: one over the other, both whole.
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                times(Alignment.Start, "Sunrise", rise)
                times(Alignment.Start, "Sunset", set)
            }
        } else if (low) Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            times(Alignment.Start, "Sunrise", rise)
            SunPath(day.progress(now), Modifier.weight(1f).fillMaxSize())
            times(Alignment.End, "Sunset", set)
        } else Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.strong, FontWeight.Bold))
            SunPath(day.progress(now), Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                times(Alignment.Start, "Sunrise", rise)
                times(Alignment.End, "Sunset", set)
            }
        }
    }
}

private fun timeLeft(millis: Long): String {
    val minutes = ((millis + 59_999) / 60_000).toInt()
    return when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

/** An arc over the horizon, drawn in as far as the sun has come. [progress] is null while it is down. */
@Composable
private fun SunPath(progress: Float?, modifier: Modifier) {
    val look = widgetLook()
    Canvas(modifier) {
        val line = 3.dp.toPx()
        val sun = 8.dp.toPx()
        val base = size.height - sun
        val rx = size.width / 2 - sun
        val ry = base - sun
        if (rx <= 0f || ry <= 0f) return@Canvas
        val box = Offset(sun, sun) to Size(rx * 2, ry * 2)
        drawArc(look.container, 180f, 180f, useCenter = false, topLeft = box.first, size = box.second, style = Stroke(line, cap = StrokeCap.Round))
        drawLine(look.faint, Offset(0f, base), Offset(size.width, base), line, StrokeCap.Round)
        if (progress != null) {
            drawArc(look.strong, 180f, 180f * progress, useCenter = false, topLeft = box.first, size = box.second, style = Stroke(line, cap = StrokeCap.Round))
            val angle = PI * (1 - progress)
            drawCircle(look.strong, sun, Offset(size.width / 2 + rx * cos(angle).toFloat(), base - ry * sin(angle).toFloat()))
        }
    }
}
