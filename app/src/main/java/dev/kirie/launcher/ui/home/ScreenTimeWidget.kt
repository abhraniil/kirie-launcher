package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.MostUsedApps
import dev.kirie.launcher.data.ScreenTime
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Today's time in apps: the total, and the apps that took most of it. Tap for the whole list.
 * Read on the phone from Android's usage events; needs Usage access, and says so until it has it.
 */
@Composable
internal fun ScreenTimeWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    val apps = LocalAppsByPackage.current
    var allowed by remember { mutableStateOf(true) }
    var today by remember { mutableStateOf<Map<String, Long>?>(null) }
    var listOpen by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                allowed = MostUsedApps.hasAccess(context)
                today = if (allowed) withContext(Dispatchers.IO) { ScreenTime.today(context) } else null
                delay(REFRESH_MILLIS)
            }
        }
    }
    // Only apps that can be opened: home screens and system panels aren't "screen time".
    val rows = remember(today, apps) {
        today.orEmpty().mapNotNull { (pkg, time) -> apps[pkg]?.takeIf { pkg != context.packageName }?.let { it to time } }
            .sortedByDescending { it.second }
    }
    val total = rows.sumOf { it.second }

    WidgetFrame(item, drag, draggable, "Screen time", menuActions, onLongPress, onClick = {
        if (!allowed) MostUsedApps.openAccessSettings(context) else listOpen = true
    }) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (allowed) ScreenTimeFace(total, rows) else AskForAccess()
        }
    }
    if (listOpen) ScreenTimeDialog(total, rows) { listOpen = false }
}

@Composable
private fun AskForAccess() {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        // On a fine grid the card is too narrow for the usual words, beside the icon or under it.
        if (maxWidth < 130.dp) {
            val roomForIcon = maxHeight >= 80.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (roomForIcon) {
                    Box(Modifier.padding(bottom = 6.dp).size(36.dp).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(18.dp))
                    }
                }
                Text("Allow access", maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = widgetText(13.dp.caption(), look.bright, FontWeight.SemiBold))
            }
            return@BoxWithConstraints
        }
        val icon = minOf(maxHeight * 0.7f, 52.dp)
        val glass = @Composable {
            Box(Modifier.size(icon).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(icon * 0.5f))
            }
        }
        val words = @Composable {
            Text("Screen time", maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold))
            Text("Tap to allow usage access", maxLines = 2, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
        }
        if (maxHeight < 100.dp) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            glass()
            Column(Modifier.padding(start = 12.dp)) { words() }
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            glass()
            Column { words() }
        }
    }
}

/** The day's total as big as the card allows, and what it went on: a split bar when small, a bar for each app when large. */
@Composable
internal fun ScreenTimeFace(total: Long, rows: List<Pair<AppInfo, Long>>) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
        val w = maxWidth
        val h = maxHeight
        when {
            h < 100.dp -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label()
                    Total(total, minOf(h * 0.5f, totalFit(total, if (w > 220.dp) w * 0.5f else w)))
                    if (w <= 220.dp) SplitBar(total, rows.take(3).map { it.second }, 8.dp, Modifier.padding(top = 4.dp))
                }
                if (w > 220.dp) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { AppBars(rows.take(2), 24.dp) }
            }
            w < 240.dp -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Label()
                    Total(total, minOf(h * 0.36f, totalFit(total, w)))
                }
                if (rows.isEmpty()) Text("No apps used yet", maxLines = 2, style = widgetText(13.dp.caption(), look.dim))
                else if (h > 190.dp) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { AppBars(rows.take(((h - 90.dp) / 38.dp).toInt().coerceIn(2, 6)), 28.dp) }
                else Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.take(3).forEach { (app, _) -> Image(app.icon, contentDescription = app.label, modifier = Modifier.size((w * 0.23f).coerceAtMost(36.dp))) }
                    }
                    SplitBar(total, rows.take(3).map { it.second }, 14.dp, Modifier.padding(top = 10.dp))
                }
            }
            else -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                val left = w * 0.36f
                Column(Modifier.width(left)) {
                    Label()
                    // Hours over minutes, so both can be huge.
                    val hours = total / 3_600_000
                    val number = minOf(h * 0.36f, left / 1.8f)
                    if (hours > 0) TimePart(hours, "h", number)
                    if (hours == 0L || total / 60_000 % 60 > 0) TimePart(total / 60_000 % 60, "m", number)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (rows.isEmpty()) Text("No apps used yet", style = widgetText(14.dp.caption(), look.dim))
                    AppBars(rows.take(((h + 12.dp) / 44.dp).toInt().coerceIn(1, 7)), 32.dp)
                }
            }
        }
    }
}

@Composable
private fun Label() = Text("Today", maxLines = 1, style = widgetText(14.dp.caption(), widgetLook().strong, FontWeight.SemiBold))

/** "2h 5m" on one line, the units half as big as the digits. */
@Composable
private fun Total(total: Long, size: Dp) {
    val big = size.numeral()
    Text(
        buildAnnotatedString {
            (if (total <= 0) "0m" else ScreenTime.label(total)).forEach { c ->
                if (c.isDigit()) append(c) else withStyle(SpanStyle(fontSize = big * 0.55f)) { append(c) }
            }
        },
        maxLines = 1,
        softWrap = false,
        style = widgetText(big, widgetLook().bright, FontWeight.Bold, line = 1.1f),
    )
}

/** The size at which [Total] fills [width]: digits are 0.64 of their size wide, units and gaps about 0.35. */
private fun totalFit(total: Long, width: Dp): Dp {
    val label = ScreenTime.label(total)
    val digits = label.count { it.isDigit() }
    return width / (digits * 0.64f + (label.length - digits) * 0.35f)
}

@Composable
private fun TimePart(value: Long, unit: String, size: Dp) {
    val big = size.numeral()
    Text(
        buildAnnotatedString {
            append("$value")
            withStyle(SpanStyle(fontSize = big * 0.5f)) { append(unit) }
        },
        maxLines = 1,
        softWrap = false,
        style = widgetText(big, widgetLook().bright, FontWeight.Bold, line = 1f),
    )
}

/** One bar for the day: a piece per top app in ever softer tones, the rest left faint. */
@Composable
private fun SplitBar(total: Long, parts: List<Long>, height: Dp, modifier: Modifier) {
    val look = widgetLook()
    Row(modifier.fillMaxWidth().height(height).clip(CircleShape).background(look.faint), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val tones = listOf(1f, 0.62f, 0.36f)
        val rest = (total - parts.sum()).coerceAtLeast(0)
        parts.forEachIndexed { i, part ->
            Box(Modifier.weight(part.coerceAtLeast(1).toFloat()).fillMaxHeight().background(look.strong.copy(alpha = tones[i])))
        }
        if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
    }
}

/** For each app its icon, a thick bar against the most used one, and its time. */
@Composable
private fun AppBars(rows: List<Pair<AppInfo, Long>>, icon: Dp) {
    val look = widgetLook()
    val most = rows.firstOrNull()?.second ?: 1L
    rows.forEach { (app, time) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(app.icon, contentDescription = app.label, modifier = Modifier.size(icon))
            Box(Modifier.padding(start = 10.dp, end = 8.dp).weight(1f)) {
                Box(Modifier.fillMaxWidth((time.toFloat() / most).coerceIn(0.12f, 1f)).height(icon * 0.42f).clip(CircleShape).background(look.strong))
            }
            Text(ScreenTime.label(time), maxLines = 1, softWrap = false, style = widgetText(13.dp.numeral(), look.bright, FontWeight.SemiBold))
        }
    }
}

/** Every app opened today, longest first. */
@Composable
private fun ScreenTimeDialog(total: Long, rows: List<Pair<AppInfo, Long>>, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        DismissOnHome(onDismiss)
        KirieSheet {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
                Text("Screen time", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink))
                Text(
                    if (rows.isEmpty()) "No apps used yet today" else "${ScreenTime.label(total)} today in ${if (rows.size == 1) "1 app" else "${rows.size} apps"}",
                    style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 2.dp),
                )
                Column(
                    Modifier.padding(top = 16.dp).heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val most = rows.firstOrNull()?.second ?: 1L
                    rows.forEach { (app, time) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Row {
                                    Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink), modifier = Modifier.weight(1f).padding(end = 10.dp))
                                    Text(ScreenTime.label(time), style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted))
                                }
                                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.well)) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth((time.toFloat() / most).coerceIn(0.02f, 1f)).clip(CircleShape).background(colors.accent))
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

private const val REFRESH_MILLIS = 5 * 60_000L
