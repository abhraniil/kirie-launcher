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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.MostUsedApps
import dev.kirie.launcher.data.ScreenTime
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Sans = FontFamily.SansSerif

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
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 240.dp
            // One row of cells: everything side by side, there is no height to stack it.
            val short = maxHeight < 140.dp
            Glass(square = !wide && !short) {
                when {
                    !allowed -> AskForAccess(short)
                    short && !wide -> ShortCard(total, rows)
                    wide -> WideCard(total, rows)
                    else -> SquareCard(total, rows)
                }
            }
        }
    }
    if (listOpen) ScreenTimeDialog(total, rows) { listOpen = false }
}

@Composable
private fun AskForAccess(short: Boolean) {
    val look = widgetLook()
    if (short) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(look.soft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = look.strong, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text("Screen time", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = look.bright))
                Text("Tap to allow usage access", maxLines = 3, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontSize = 11.sp, lineHeight = 14.sp, color = look.dim))
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).background(look.soft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = look.strong, modifier = Modifier.size(20.dp))
        }
        Text("Screen time", maxLines = 1, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = look.bright), modifier = Modifier.padding(top = 8.dp))
        Text("Tap to allow usage access", maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = TextStyle(fontFamily = Sans, fontSize = 11.sp, lineHeight = 14.sp, color = look.dim))
    }
}

@Composable
private fun Total(total: Long, size: Float) {
    val look = widgetLook()
    Text("Today", maxLines = 1, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = look.strong))
    Text(
        if (total <= 0) "0m" else ScreenTime.label(total),
        maxLines = 1,
        softWrap = false,
        style = TextStyle(fontFamily = Sans, fontSize = size.sp, lineHeight = (size * 1.15f).sp, letterSpacing = (-0.5).sp, color = look.bright, fontFeatureSettings = "tnum"),
    )
}

/** Two cells wide, one tall: the total, and the two apps used most. */
@Composable
private fun ShortCard(total: Long, rows: List<Pair<AppInfo, Long>>) {
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Total(total, 20f) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.take(2).forEach { (app, _) -> Image(app.icon, contentDescription = app.label, modifier = Modifier.size(26.dp)) }
        }
    }
}

@Composable
private fun SquareCard(total: Long, rows: List<Pair<AppInfo, Long>>) {
    val look = widgetLook()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
        Total(total, 26f)
        Spacer(Modifier.weight(1f))
        val top = rows.take(3)
        if (top.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                top.forEach { (app, _) -> Image(app.icon, contentDescription = app.label, modifier = Modifier.size(28.dp)) }
            }
            SplitBar(total, top.map { it.second }, Modifier.padding(top = 10.dp))
        } else {
            Text("No apps used yet", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontSize = 12.sp, color = look.dim))
        }
    }
}

/** One bar for the day: a segment per top app in ever softer tones, the rest left faint. */
@Composable
private fun SplitBar(total: Long, parts: List<Long>, modifier: Modifier) {
    val look = widgetLook()
    Row(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(look.faint), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val tones = listOf(1f, 0.62f, 0.36f)
        val rest = (total - parts.sum()).coerceAtLeast(0)
        parts.forEachIndexed { i, part ->
            Box(Modifier.weight(part.coerceAtLeast(1).toFloat()).fillMaxHeight().background(look.strong.copy(alpha = tones[i])))
        }
        if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
    }
}

@Composable
private fun WideCard(total: Long, rows: List<Pair<AppInfo, Long>>) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp)) {
        val lines = ((maxHeight.value + 6f) / 34f).toInt().coerceIn(1, 5)
        val left = maxWidth * 0.34f
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(left)) { Total(total, 26f) }
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val top = rows.take(lines)
                val most = top.firstOrNull()?.second ?: 1L
                top.forEach { (app, time) -> AppRow(app, time, most, 24.dp, look.bright, look.strong, look.faint) }
                if (top.isEmpty()) Text("No apps used yet", style = TextStyle(fontFamily = Sans, fontSize = 13.sp, color = look.dim))
            }
        }
    }
}

/** An app's icon, a bar against the most used app, and its time. */
@Composable
private fun AppRow(app: AppInfo, time: Long, most: Long, icon: Dp, text: Color, bar: Color, track: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(app.icon, contentDescription = app.label, modifier = Modifier.size(icon))
        Box(Modifier.padding(horizontal = 10.dp).weight(1f).height(8.dp).clip(CircleShape).background(track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((time.toFloat() / most).coerceIn(0.04f, 1f)).clip(CircleShape).background(bar))
        }
        Text(ScreenTime.label(time), maxLines = 1, style = TextStyle(fontFamily = Sans, fontSize = 12.sp, color = text, fontFeatureSettings = "tnum"))
    }
}

/** Every app opened today, longest first. */
@Composable
private fun ScreenTimeDialog(total: Long, rows: List<Pair<AppInfo, Long>>, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp)) {
                Text("Screen time", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                Text(
                    if (rows.isEmpty()) "No apps used yet today" else "${ScreenTime.label(total)} today in ${if (rows.size == 1) "1 app" else "${rows.size} apps"}",
                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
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
                                    Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.ink), modifier = Modifier.weight(1f).padding(end = 10.dp))
                                    Text(ScreenTime.label(time), style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted))
                                }
                                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.well)) {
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
