package dev.kirie.launcher.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.WorldCity
import dev.kirie.launcher.data.WorldClock
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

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
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val w = maxWidth
        val h = maxHeight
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
private fun WorldClockDialog(cities: List<WorldCity>, onChange: (List<WorldCity>) -> Unit, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    val all = remember { WorldClock.cities() }
    var query by remember { mutableStateOf("") }
    val found = remember(query) { WorldClock.search(all, query) }
    val full = cities.size >= WorldClock.MAX
    Dialog(onDismissRequest = onDismiss) {
        DismissOnHome(onDismiss)
        KirieSheet {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
                Text("World clock", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink))
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    cities.forEach { city ->
                        Row(
                            Modifier.fillMaxWidth().clip(KirieShapes.Inner).background(colors.card).padding(start = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(city.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink), modifier = Modifier.weight(1f))
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onChange(cities - city) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove ${city.name}", tint = colors.muted, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                if (full) {
                    Text("Remove a city to add another.", style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted), modifier = Modifier.padding(top = 12.dp))
                } else {
                    PaperField(query, { query = it }, "Add a city", Modifier.padding(top = 12.dp))
                    if (query.isNotBlank() && found.isEmpty()) {
                        Text("No city called “${query.trim()}”. Try a bigger one nearby.", style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted), modifier = Modifier.padding(top = 12.dp))
                    }
                    LazyColumn(Modifier.heightIn(max = 220.dp).padding(top = 4.dp)) {
                        items(found, key = { it.name }) { city ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(KirieShapes.Inner)
                                    .clickable(role = Role.Button) {
                                        if (city !in cities) onChange(cities + city)
                                        query = ""
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(city.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink), modifier = Modifier.weight(1f))
                                Text(city.zone.substringBefore('/'), style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}
