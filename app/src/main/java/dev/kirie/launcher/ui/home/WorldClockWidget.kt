package dev.kirie.launcher.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.WorldCity
import dev.kirie.launcher.data.WorldClock
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.settings.ActionRow
import dev.kirie.launcher.ui.settings.Hue
import dev.kirie.launcher.ui.settings.NoteText

/** The time in up to four other cities. Tap to choose them. */
@Composable
internal fun WorldClockWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    var cities by remember(item.id) { mutableStateOf(WorldClock.load(context, item.id)) }
    var choosing by remember { mutableStateOf(false) }
    WidgetFrame(item, drag, draggable, "World clock", menuActions, onLongPress, { choosing = true }) {
        Glass(square = item.isSquare, corners = CardCorners) { WorldClockFace(cities, rememberMinute()) }
    }
    if (choosing) {
        WorldClockDialog(cities, onChange = { cities = it; WorldClock.save(context, item.id, it) }) { choosing = false }
    }
}

/** Cities beside each other on a low card, under each other on one with the height for it. */
@Composable
internal fun WorldClockFace(cities: List<WorldCity>, now: Long, showDay: Boolean = true) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // One low row of a dense grid needs all of its height.
        val pad = if (maxHeight < 70.dp) 3.dp else 12.dp
        val w = maxWidth - 32.dp
        val h = maxHeight - pad * 2
        Box(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = pad)) {
            when {
                cities.isEmpty() -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = look.strong, modifier = Modifier.size(28.dp))
                    Text("Choose cities", maxLines = 2, overflow = TextOverflow.Ellipsis, style = widgetText(16.dp.caption(), look.bright, FontWeight.SemiBold), modifier = Modifier.padding(start = 12.dp))
                }
                h < 130.dp -> {
                    val shown = cities.take((w / 88.dp).toInt().coerceIn(1, WorldClock.MAX))
                    val each = (w - 12.dp * (shown.size - 1)) / shown.size
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        shown.forEach { city ->
                            Column(Modifier.weight(1f)) {
                                CityName(city, now)
                                // Five digits' width and "pm" have to fit the column.
                                CityTime(city, now, minOf(h * 0.42f, each * 0.25f))
                                // On the lowest cards the name and the time are what fits.
                                if (h >= 58.dp) Text(WorldClock.difference(city, now).let { if (showDay) it else it.substringBefore(',') }, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim))
                            }
                        }
                    }
                }
                // Too narrow for the name and the time beside each other: the time goes under the name.
                w < 200.dp -> {
                    val shown = cities.take((h / 42.dp).toInt().coerceIn(1, WorldClock.MAX))
                    val time = minOf(h / shown.size * 0.5f, w * 0.2f, 40.dp)
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                        shown.forEach { city ->
                            Column {
                                // The difference sits by the name: beside the time there is no room for "−10h 30m".
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) { CityName(city, now) }
                                    // Only the hours: the sun or moon already tells the time of day.
                                    Text(
                                        WorldClock.difference(city, now).substringBefore(','),
                                        maxLines = 1, softWrap = false,
                                        style = widgetText(12.dp.caption(), look.dim),
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                                CityTime(city, now, time)
                            }
                        }
                    }
                }
                else -> {
                    val shown = cities.take((h / 44.dp).toInt().coerceIn(1, WorldClock.MAX))
                    val time = minOf(h / shown.size * 0.5f, w * 0.19f, 44.dp)
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                        shown.forEach { city ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 6.dp)) {
                                    CityName(city, now)
                                    Text(WorldClock.difference(city, now), maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim))
                                }
                                CityTime(city, now, time)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The city, with a sun or a moon for whether it is a good time to call. */
@Composable
private fun CityName(city: WorldCity, now: Long) {
    val look = widgetLook()
    val day = WorldClock.timeIn(city, now).first in 7..18
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (day) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = if (day) "Day" else "Night",
            tint = look.strong,
            modifier = Modifier.padding(end = 4.dp).size(14.dp),
        )
        Text(city.name, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.strong, FontWeight.SemiBold))
    }
}

@Composable
private fun CityTime(city: WorldCity, now: Long, size: Dp) {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val (hour, minute) = WorldClock.timeIn(city, now)
    val shown = if (is24) "%02d".format(hour) else "${(hour + 11) % 12 + 1}"
    val big = size.numeral()
    Text(
        buildAnnotatedString {
            append("$shown:${"%02d".format(minute)}")
            if (!is24) withStyle(SpanStyle(fontSize = big * 0.5f, fontWeight = FontWeight.SemiBold)) { append(if (hour < 12) " am" else " pm") }
        },
        maxLines = 1,
        softWrap = false,
        style = widgetText(big, widgetLook().bright, FontWeight.Bold, line = 1.15f),
    )
}

@Composable
internal fun WorldClockDialog(cities: List<WorldCity>, onChange: (List<WorldCity>) -> Unit, onDismiss: () -> Unit) =
    WidgetDialog("World clock", onDismiss) { WorldClockEditor(cities, onChange) }

/** A field to find a city, what it finds right under it, and otherwise the cities on the widget. */
@Composable
internal fun WorldClockEditor(cities: List<WorldCity>, onChange: (List<WorldCity>) -> Unit) {
    val all = remember { WorldClock.cities() }
    var query by remember { mutableStateOf("") }
    val found = remember(query, cities) { WorldClock.search(all, query).filter { it !in cities } }
    val full = cities.size >= WorldClock.MAX
    if (!full) PaperField(query, { query = it }, "Add a city", Modifier.padding(bottom = 8.dp))
    if (query.isBlank() || full) {
        cities.forEach { city -> KeptRow(city.name, icon = Icons.Outlined.Public, hue = Hue.BLUE) { onChange(cities - city) } }
        if (full) NoteText("Remove a city to add another.")
        return
    }
    found.take(6).forEach { city ->
        ActionRow(city.name, onClick = { onChange(cities + city); query = "" }, value = city.zone.substringBefore('/'))
    }
    if (found.isEmpty()) NoteText("No other city called “${query.trim()}”. Try a bigger one nearby.")
}
