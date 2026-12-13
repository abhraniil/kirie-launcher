package dev.kirie.launcher.ui.widgets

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

private class WidgetGroup(val appLabel: String, val widgets: List<AppWidgetProviderInfo>)

/**
 * Every widget the installed apps offer, grouped by app, with Kirie's own widgets first.
 * Tapping one adds it to the current home page.
 */
@Composable
fun WidgetPicker(
    /** The size, in cells, a widget will get when added: shown on its card. */
    spanFor: (AppWidgetProviderInfo) -> Pair<Int, Int>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onPickClock: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val groups by produceState<List<WidgetGroup>?>(null) {
        value = withContext(Dispatchers.Default) { loadGroups(context) }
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
                    "Widgets",
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 44.sp, color = colors.ink),
                    modifier = Modifier.padding(top = 22.dp),
                )
                Text(
                    "Tap one to add it to this page, or the next page with room. Long-press it on the home screen to move, resize or remove it.",
                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 6.dp),
                )
                }
            }
            item {
                GroupTitle("Kirie")
                Row(Modifier.padding(top = 10.dp, start = 24.dp)) {
                    WidgetCard(label = "Clock & date", size = "Full width", preview = null, kirieClock = true, onClick = onPickClock)
                }
            }
            val loaded = groups
            if (loaded == null) {
                item { Text("Loading widgets…", style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted), modifier = Modifier.padding(top = 24.dp, start = 24.dp)) }
            } else {
                items(loaded, key = { it.appLabel + it.widgets.first().provider.flattenToString() }) { group ->
                    GroupTitle(group.appLabel)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 10.dp, start = 24.dp, end = 24.dp, bottom = 4.dp),
                    ) {
                        items(group.widgets, key = { it.provider.flattenToString() + it.profile.hashCode() }) { info ->
                            val preview by produceState<ImageBitmap?>(null, info) {
                                value = withContext(Dispatchers.IO) { loadPreview(context, info) }
                            }
                            WidgetCard(
                                label = remember(info) { info.loadLabel(context.packageManager) ?: "" },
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

@Composable
private fun GroupTitle(text: String) {
    val colors = KirieTheme.colors
    Text(
        text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = colors.ink),
        modifier = Modifier.padding(top = 22.dp, start = 24.dp, end = 24.dp),
    )
}

/** A paper card with the widget's preview, name and rough size. */
@Composable
private fun WidgetCard(label: String, size: String, preview: ImageBitmap?, onClick: () -> Unit, kirieClock: Boolean = false) {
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
                kirieClock -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            WidgetGroup(label, widgets.sortedBy { it.loadLabel(pm) ?: "" })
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
