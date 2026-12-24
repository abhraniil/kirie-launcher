package dev.kirie.launcher.ui.widgets

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.UserManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.settings.Seal
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.widgets.KirieWidgetHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/** How many cells a widget wants by default, from its declared size and the home grid's cell size. */
fun defaultSpan(info: AppWidgetProviderInfo, cellWidthPx: Float, cellHeightPx: Float, columns: Int, rows: Int): Pair<Int, Int> {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
        return info.targetCellWidth.coerceIn(1, columns) to info.targetCellHeight.coerceIn(1, rows)
    }
    fun span(px: Int, cell: Float, max: Int) = if (cell <= 0f) 2 else ceil(px / cell).toInt().coerceIn(1, max)
    return span(info.minWidth, cellWidthPx, columns) to span(info.minHeight, cellHeightPx, rows)
}

private class WidgetGroup(
    val appLabel: String,
    val packageName: String,
    val widgets: List<AppWidgetProviderInfo>,
    /** The widgets' names, in the same order, for search. */
    val labels: List<String>,
)

/** What's left of [groups] for a search: a matching app keeps all its widgets, otherwise matching widgets only. */
private fun filterGroups(groups: List<WidgetGroup>, query: String): List<WidgetGroup> {
    val q = query.trim()
    if (q.isEmpty()) return groups
    return groups.mapNotNull { g ->
        if (g.appLabel.contains(q, ignoreCase = true)) return@mapNotNull g
        val keep = g.widgets.indices.filter { g.labels[it].contains(q, ignoreCase = true) }
        if (keep.isEmpty()) null else WidgetGroup(g.appLabel, g.packageName, keep.map { g.widgets[it] }, keep.map { g.labels[it] })
    }
}

/**
 * Every widget the installed apps offer, grouped by app, with Kirie's own widgets first.
 * Tapping one adds it to the current home page.
 */
@Composable
fun WidgetPicker(
    /** The size, in cells, a widget will get when added: shown on its card. */
    spanFor: (AppWidgetProviderInfo) -> Pair<Int, Int>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onPickBuiltin: (KirieWidget) -> Unit,
    /** Add to a new empty page after the last one, instead of the page being shown. */
    toNewPage: Boolean,
    onToNewPage: (Boolean) -> Unit,
    /** Choosing a widget for a stack: it takes the stack's place and size, so no page choice. */
    forStack: Boolean = false,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val groups by produceState<List<WidgetGroup>?>(null) {
        value = withContext(Dispatchers.Default) { loadGroups(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val shownGroups = remember(groups, query) { groups?.let { filterGroups(it, query) } }
    val builtins = remember(query) {
        KirieWidget.entries.filter { query.isBlank() || "kirie".contains(query.trim(), true) || builtinLabel(it).contains(query.trim(), ignoreCase = true) }
    }

    PaperSheet(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            item {
                Column(Modifier.padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Seal()
                    Spacer(Modifier.weight(1f))
                    TextAction("Close", onClose)
                }
                Text(
                    if (forStack) "Add to stack" else "Widgets",
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 44.sp, color = colors.ink),
                    modifier = Modifier.padding(top = 22.dp),
                )
                Text(
                    if (forStack) "Pick a widget to share this spot. Swipe up or down on the stack to flip through it."
                    else "Tap one to add it. Long-press it on the home screen to move, resize or remove it.",
                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (!forStack) PageChoice(toNewPage, onToNewPage, Modifier.padding(top = 14.dp))
                WidgetSearch(query, { query = it }, Modifier.padding(top = 16.dp))
                }
            }
            if (builtins.isNotEmpty()) item {
                GroupTitle("Kirie", count = builtins.size, icon = null, kirie = true)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 10.dp, start = 24.dp, end = 24.dp, bottom = 4.dp),
                ) {
                    items(builtins, key = { it.name }) { kind ->
                        WidgetCard(
                            label = builtinLabel(kind),
                            size = if (kind.spanX == 0) "Full width" else "${kind.spanX} × ${kind.spanY}",
                            preview = null,
                            builtin = kind,
                            onClick = { onPickBuiltin(kind) },
                        )
                    }
                }
            }
            val loaded = shownGroups
            if (loaded == null) {
                item { Text("Loading widgets…", style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted), modifier = Modifier.padding(top = 24.dp, start = 24.dp)) }
            } else {
                if (loaded.isEmpty() && builtins.isEmpty()) item {
                    Text(
                        "No widgets match “${query.trim()}”",
                        style = TextStyle(fontFamily = Gothic, fontSize = 14.sp, color = colors.muted),
                        modifier = Modifier.padding(top = 28.dp, start = 24.dp),
                    )
                }
                items(loaded, key = { it.appLabel + it.widgets.first().provider.flattenToString() }) { group ->
                    val icon by produceState<ImageBitmap?>(null, group.packageName) {
                        value = withContext(Dispatchers.IO) {
                            try {
                                context.packageManager.getApplicationIcon(group.packageName).toBitmap(96, 96).asImageBitmap()
                            } catch (e: Exception) {
                                null
                            }
                        }
                    }
                    GroupTitle(group.appLabel, count = group.widgets.size, icon = icon)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 10.dp, start = 24.dp, end = 24.dp, bottom = 4.dp),
                    ) {
                        items(group.widgets.size, key = { i -> group.widgets[i].let { it.provider.flattenToString() + it.profile.hashCode() } }) { i ->
                            val info = group.widgets[i]
                            val preview by produceState<ImageBitmap?>(null, info) {
                                value = withContext(Dispatchers.IO) { loadPreview(context, info) }
                            }
                            WidgetCard(
                                label = group.labels[i],
                                size = spanFor(info).let { (w, h) -> "$w × $h" },
                                preview = preview,
                                onClick = { onPick(info) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun builtinLabel(kind: KirieWidget) = when (kind) {
    KirieWidget.CLOCK -> "Clock & date"
    KirieWidget.ANALOG_CLOCK -> "Shape clock"
    KirieWidget.CALENDAR -> "Date"
    KirieWidget.BATTERY -> "Battery"
    KirieWidget.SECONDS_CLOCK -> "Live clock"
    KirieWidget.SWEEP_CLOCK -> "Dial clock"
    KirieWidget.MONTH -> "Month"
    KirieWidget.BATTERY_RING -> "Battery ring"
    KirieWidget.PROGRESS -> "Day progress"
    KirieWidget.NEXT_ALARM -> "Next alarm"
    KirieWidget.TORCH -> "Torch"
    KirieWidget.NOTE -> "Note"
    KirieWidget.GLANCE -> "At a glance"
    KirieWidget.WEATHER -> "Weather"
    KirieWidget.FORECAST -> "Forecast"
    KirieWidget.NOW_PLAYING -> "Now playing"
    KirieWidget.SCREEN_TIME -> "Screen time"
}

/** A small still of a Kirie widget for its card, in the same tonal look the widget uses. */
@Composable
private fun BuiltinPreview(kind: KirieWidget) {
    val round = kind == KirieWidget.SWEEP_CLOCK || kind == KirieWidget.TORCH || kind == KirieWidget.BATTERY_RING
    val pill = kind == KirieWidget.BATTERY || kind == KirieWidget.NEXT_ALARM
    val square = round || kind == KirieWidget.ANALOG_CLOCK || kind == KirieWidget.CALENDAR || kind == KirieWidget.WEATHER || kind == KirieWidget.NOTE || kind == KirieWidget.SCREEN_TIME
    val look = when (kind) {
        KirieWidget.WEATHER, KirieWidget.FORECAST -> dev.kirie.launcher.ui.home.skyLook(dev.kirie.launcher.weather.Sky.CLEAR, true)
        else -> dev.kirie.launcher.ui.home.widgetLook()
    }
    val shape = if (round || pill) androidx.compose.foundation.shape.CircleShape else dev.kirie.launcher.ui.home.WidgetShape(18.dp)
    val bright = look.bright
    val dim = look.dim
    val strong = look.strong
    val now = remember { System.currentTimeMillis() }
    if (kind == KirieWidget.ANALOG_CLOCK) {
        // The shape clock has no card: just its scalloped face.
        val cookie = remember { androidx.compose.foundation.shape.GenericShape { size, _ -> addPath(dev.kirie.launcher.ui.home.cookiePath(androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2), size.minDimension / 2)) } }
        androidx.compose.foundation.Canvas(Modifier.size(64.dp).shadow(3.dp, cookie)) {
            val c = center
            val r = size.minDimension / 2
            drawPath(dev.kirie.launcher.ui.home.cookiePath(c, r), look.fill)
            drawLine(bright, c, androidx.compose.ui.geometry.Offset(c.x + r * 0.3f, c.y - r * 0.2f), 5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(strong, c, androidx.compose.ui.geometry.Offset(c.x, c.y - r * 0.6f), 3.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        return
    }
    Box(
        Modifier
            .size(if (square) 64.dp else 104.dp, if (pill) 44.dp else 64.dp)
            // A soft lift, so pale tonal previews still stand off the picker's paper.
            .shadow(3.dp, shape)
            .clip(shape)
            .background(look.fill),
        contentAlignment = Alignment.Center,
    ) {
        when (kind) {
            KirieWidget.SECONDS_CLOCK -> Row(verticalAlignment = Alignment.CenterVertically) {
                val is24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
                Text(android.text.format.DateFormat.format(if (is24) "HH:mm" else "h:mm", now).toString(), style = TextStyle(fontSize = 24.sp, color = strong))
                Box(Modifier.padding(start = 3.dp).clip(androidx.compose.foundation.shape.CircleShape).background(look.soft).padding(horizontal = 4.dp)) {
                    Text(android.text.format.DateFormat.format("ss", now).toString(), style = TextStyle(fontSize = 9.sp, color = strong))
                }
            }
            KirieWidget.SWEEP_CLOCK -> androidx.compose.foundation.Canvas(Modifier.size(48.dp)) {
                val c = center
                val r = size.minDimension / 2
                drawLine(bright, c, androidx.compose.ui.geometry.Offset(c.x + r * 0.35f, c.y - r * 0.25f), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(bright, c, androidx.compose.ui.geometry.Offset(c.x, c.y - r * 0.7f), 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(strong, c, androidx.compose.ui.geometry.Offset(c.x - r * 0.6f, c.y + r * 0.4f), 1.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(strong, 2.5.dp.toPx(), c)
            }
            KirieWidget.CALENDAR -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(android.text.format.DateFormat.format("MMM", now).toString(), style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Medium, color = strong))
                Text(android.text.format.DateFormat.format("d", now).toString(), style = TextStyle(fontSize = 24.sp, lineHeight = 26.sp, color = bright))
            }
            KirieWidget.BATTERY -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("82%", style = TextStyle(fontSize = 14.sp, color = bright))
                Box(Modifier.padding(start = 6.dp).width(36.dp).height(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(look.faint)) {
                    Box(Modifier.fillMaxHeight().width(29.dp).clip(androidx.compose.foundation.shape.CircleShape).background(strong))
                }
            }
            KirieWidget.MONTH -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(android.text.format.DateFormat.format("MMMM", now).toString(), style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = strong))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                    repeat(7) { i -> Box(Modifier.size(7.dp).background(if (i == 3) strong else look.faint, androidx.compose.foundation.shape.CircleShape)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 3.dp)) {
                    repeat(7) { Box(Modifier.size(7.dp).background(look.faint, androidx.compose.foundation.shape.CircleShape)) }
                }
            }
            KirieWidget.BATTERY_RING -> androidx.compose.foundation.Canvas(Modifier.size(42.dp)) {
                val s = 5.dp.toPx()
                drawArc(look.faint, -90f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(s))
                drawArc(strong, -90f, 280f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(s, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            KirieWidget.PROGRESS -> Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(horizontal = 12.dp)) {
                listOf(0.6f, 0.3f, 0.5f, 0.9f).forEachIndexed { i, f ->
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(look.faint)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(androidx.compose.foundation.shape.CircleShape).background(strong))
                    }
                }
            }
            KirieWidget.NEXT_ALARM -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).background(strong, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Rounded.Alarm, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(13.dp))
                }
                Text("7:00", style = TextStyle(fontSize = 18.sp, color = bright), modifier = Modifier.padding(start = 6.dp))
            }
            KirieWidget.TORCH -> androidx.compose.material3.Icon(Icons.Rounded.FlashlightOff, contentDescription = null, tint = bright, modifier = Modifier.size(24.dp))
            KirieWidget.NOTE -> Text("Buy milk…", style = TextStyle(fontSize = 12.sp, color = bright))
            KirieWidget.GLANCE -> Column(Modifier.padding(horizontal = 10.dp)) {
                Text(android.text.format.DateFormat.format("EEE, d MMM", now).toString(), maxLines = 1, style = TextStyle(fontSize = 14.sp, color = bright))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    Box(Modifier.size(6.dp).background(strong, androidx.compose.foundation.shape.CircleShape))
                    Text("Lunch · 13:00", maxLines = 1, style = TextStyle(fontSize = 10.sp, color = dim), modifier = Modifier.padding(start = 4.dp))
                }
            }
            KirieWidget.WEATHER -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                dev.kirie.launcher.ui.home.WeatherIcon(dev.kirie.launcher.weather.Sky.PARTLY, isDay = true, modifier = Modifier.size(24.dp))
                Text("21°", style = TextStyle(fontSize = 17.sp, lineHeight = 19.sp, color = bright))
            }
            KirieWidget.FORECAST -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(dev.kirie.launcher.weather.Sky.CLEAR, dev.kirie.launcher.weather.Sky.PARTLY, dev.kirie.launcher.weather.Sky.RAIN, dev.kirie.launcher.weather.Sky.CLOUDY).forEach {
                    dev.kirie.launcher.ui.home.WeatherIcon(it, isDay = true, modifier = Modifier.size(19.dp))
                }
            }
            KirieWidget.NOW_PLAYING -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                Box(Modifier.size(38.dp).background(look.soft, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = strong, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(28.dp).background(strong, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(18.dp))
                }
            }
            KirieWidget.SCREEN_TIME -> Column(Modifier.padding(horizontal = 8.dp)) {
                Text("2h 5m", maxLines = 1, style = TextStyle(fontSize = 14.sp, color = bright))
                Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(look.faint)) {
                    Box(Modifier.weight(5f).fillMaxHeight().background(strong))
                    Box(Modifier.weight(3f).fillMaxHeight().background(strong.copy(alpha = 0.5f)))
                    Spacer(Modifier.weight(3f))
                }
            }
            else -> Unit
        }
    }
}

/** "Add to: This page | New page", as two paper chips. */
@Composable
private fun PageChoice(toNewPage: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Add to", style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted), modifier = Modifier.padding(end = 4.dp))
        listOf(false to "This page", true to "New page").forEach { (value, label) ->
            val selected = value == toNewPage
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier
                    .clip(shape)
                    .background(if (selected) colors.ink else colors.card)
                    .border(1.dp, if (selected) colors.ink else colors.line, shape)
                    .clickable(role = Role.RadioButton) { onChange(value) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(label, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = if (selected) colors.sheet else colors.ink))
            }
        }
    }
}

/** An app's name with its icon and how many widgets it offers (as in the Pixel widget list). */
@Composable
private fun GroupTitle(text: String, count: Int, icon: ImageBitmap?, kirie: Boolean = false) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 24.dp, start = 24.dp, end = 24.dp),
    ) {
        when {
            kirie -> Seal(28.dp)
            icon != null -> Image(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            else -> Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(colors.well))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp, color = colors.ink),
            )
            Text(
                if (count == 1) "1 widget" else "$count widgets",
                style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.muted),
            )
        }
    }
}

/** A soft search pill for the widget list. */
@Composable
private fun WidgetSearch(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val shape = RoundedCornerShape(24.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
        textStyle = TextStyle(fontFamily = Gothic, fontSize = 15.sp, color = colors.ink),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(shape)
                    .background(colors.well)
                    .padding(start = 16.dp, end = 6.dp),
            ) {
                androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
                    val w = size.width
                    val st = 1.6.dp.toPx()
                    drawCircle(colors.muted, w * 0.32f, androidx.compose.ui.geometry.Offset(w * 0.42f, w * 0.42f), style = androidx.compose.ui.graphics.drawscope.Stroke(st))
                    drawLine(colors.muted, androidx.compose.ui.geometry.Offset(w * 0.66f, w * 0.66f), androidx.compose.ui.geometry.Offset(w * 0.92f, w * 0.92f), st, androidx.compose.ui.graphics.StrokeCap.Round)
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search widgets", style = TextStyle(fontFamily = Gothic, fontSize = 15.sp, color = colors.muted))
                    inner()
                }
                if (query.isNotEmpty()) {
                    TextAction("Clear") { onQuery("") }
                }
            }
        },
    )
}

/** A paper card with the widget's preview, name and rough size. */
@Composable
private fun WidgetCard(label: String, size: String, preview: ImageBitmap?, onClick: () -> Unit, builtin: KirieWidget? = null) {
    val colors = KirieTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .width(148.dp)
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.line, shape)
            .clickable(role = Role.Button, onClickLabel = "Add widget", onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.well),
            contentAlignment = Alignment.Center,
        ) {
            when {
                builtin != null && builtin != KirieWidget.CLOCK -> BuiltinPreview(builtin)
                builtin == KirieWidget.CLOCK -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val now = remember { System.currentTimeMillis() }
                    val context = LocalContext.current
                    val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(now)).replace(Regex("\\s?[AaPp]\\.?[Mm]\\.?$"), "")
                    Text(time, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, color = colors.ink))
                    Text(android.text.format.DateFormat.format("EEEE, d MMMM", now).toString(), style = TextStyle(fontFamily = Gothic, fontSize = 9.sp, color = colors.muted))
                }
                preview != null -> Image(preview, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp))
            }
        }
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.ink),
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(size, style = TextStyle(fontFamily = Gothic, fontSize = 11.5.sp, color = colors.muted))
    }
}

private fun loadGroups(context: Context): List<WidgetGroup> {
    val host = KirieWidgetHost.get(context)
    val profiles = context.getSystemService(UserManager::class.java).userProfiles
    val pm = context.packageManager
    val collator = java.text.Collator.getInstance()
    return host.providers(profiles)
        .groupBy { it.provider.packageName to it.profile }
        .map { (key, widgets) ->
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(key.first, 0)).toString()
            } catch (e: Exception) {
                key.first
            }
            val sorted = widgets.map { it to (it.loadLabel(pm) ?: "") }.sortedBy { it.second }
            WidgetGroup(label, key.first, sorted.map { it.first }, sorted.map { it.second })
        }
        .sortedWith { a, b -> collator.compare(a.appLabel, b.appLabel) }
}

private fun loadPreview(context: Context, info: AppWidgetProviderInfo): ImageBitmap? = try {
    val dpi = context.resources.displayMetrics.densityDpi
    val drawable = info.loadPreviewImage(context, dpi) ?: info.loadIcon(context, dpi)
    drawable?.let {
        val w = it.intrinsicWidth.takeIf { v -> v > 0 } ?: 256
        val h = it.intrinsicHeight.takeIf { v -> v > 0 } ?: 256
        val scale = minOf(1f, 400f / maxOf(w, h))
        it.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
    }
} catch (e: Exception) {
    null
}
