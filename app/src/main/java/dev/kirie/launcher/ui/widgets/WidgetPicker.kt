package dev.kirie.launcher.ui.widgets

import dev.kirie.launcher.data.isUltimate
import dev.kirie.launcher.billing.ultimateOwned
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Process
import android.os.UserManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.ui.common.KirieIconButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.drawer.EmptyState
import dev.kirie.launcher.ui.drawer.Entry
import dev.kirie.launcher.ui.home.MAX_CONTENT
import dev.kirie.launcher.ui.home.WidgetPreview
import dev.kirie.launcher.ui.home.previewSize
import dev.kirie.launcher.ui.home.windowSize
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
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
    /** From the work profile, where the same app can offer the same widgets again. */
    val isWork: Boolean,
    val userSerial: Long,
    val widgets: List<AppWidgetProviderInfo>,
    /** The widgets' names, in the same order, for search. */
    val labels: List<String>,
) {
    val key: String get() = "$packageName/$userSerial"
}

/** What's left of [groups] for a search: a matching app keeps all its widgets, otherwise matching widgets only. */
private fun filterGroups(groups: List<WidgetGroup>, query: String): List<WidgetGroup> {
    val q = query.trim()
    if (q.isEmpty()) return groups
    return groups.mapNotNull { g ->
        if (g.appLabel.contains(q, ignoreCase = true)) return@mapNotNull g
        val keep = g.widgets.indices.filter { g.labels[it].contains(q, ignoreCase = true) }
        if (keep.isEmpty()) null else WidgetGroup(g.appLabel, g.packageName, g.isWork, g.userSerial, keep.map { g.widgets[it] }, keep.map { g.labels[it] })
    }
}

/**
 * The widget gallery: Kirie's own widgets first, live and in their real proportions on a backdrop
 * in the wallpaper's colour, then every other app's widgets, folded up by app. Tapping one adds
 * it to the current home page.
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
    /** Choosing an icon's pop-up widget: only other apps' widgets will do. */
    forPopup: Boolean = false,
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
    // Wide screens show two of a phone's rows beside each other.
    val beside = (minOf(windowSize().width, MAX_CONTENT) / 320.dp).toInt().coerceIn(1, 2)
    val ultimate = ultimateOwned()
    val builtins = remember(query, beside, ultimate, forPopup) {
        galleryRows(Gallery.filter { !forPopup && (ultimate || !it.isUltimate) && matches(it, query) }).chunked(beside)
    }
    var open by rememberSaveable { mutableStateOf(emptySet<String>()) }
    // Pictures already loaded, so scrolling back doesn't blink. Only touched on the main thread.
    val pictures = remember { HashMap<String, ImageBitmap>() }

    KirieSheet(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
            // Or a touch beside its controls lands on the home screen.
            .pointerInput(Unit) {},
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = MAX_CONTENT).fillMaxWidth().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (forPopup) "Pop-up widget" else if (forStack) "Add to stack" else "Widgets",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.5).sp, color = colors.ink),
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                KirieIconButton(Icons.Rounded.Close, "Close", onClose)
            }
            WidgetSearch(query, { query = it }, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp))
            if (!forStack && !forPopup) {
                PageChoice(toNewPage, onToNewPage, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
            }
            LazyColumn(
                // The cards run on under the navigation bar.
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(builtins, key = { rows -> rows.flatten().joinToString { it.name } }, contentType = { rows -> rows.map { it.size } }) { rows ->
                    val height = rows.flatten().maxOf { previewSize(it).height } * PREVIEW_SCALE
                    Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { row ->
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { kind -> BuiltinCard(kind, height, Modifier.weight(1f)) { onPickBuiltin(kind) } }
                                // A small widget without a partner keeps its half.
                                if (row.size == 1 && !row.single().isWide) Spacer(Modifier.weight(1f))
                            }
                        }
                        repeat(beside - rows.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                val loaded = shownGroups
                if (loaded == null) {
                    item(key = "loading") { Note("Loading the widgets of your apps…") }
                } else {
                    if (loaded.isEmpty() && builtins.isEmpty()) item(key = "none") { EmptyState(Entry.Message("No widgets match “${query.trim()}”", "Try another word."), searching = true) }
                    if (loaded.isNotEmpty()) item(key = "apps") {
                        Text(
                            "From your apps",
                            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.accent),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 10.dp).semantics { heading() },
                        )
                    }
                    itemsIndexed(loaded, key = { _, g -> g.key }, contentType = { _, _ -> "app" }) { i, group ->
                        // A search is for finding something, so its results are unfolded.
                        val unfolded = group.key in open || query.isNotBlank()
                        AppGroup(
                            group, unfolded,
                            onToggle = { open = if (group.key in open) open - group.key else open + group.key },
                            shape = groupShape(first = i == 0, last = i == loaded.lastIndex),
                            pictures = pictures,
                            spanFor = spanFor,
                            onPick = onPick,
                        )
                    }
                }
            }
        }
    }
}

/** Tiles 2dp apart that read as one group: big corners only at its ends. */
private fun groupShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val top = if (first) 24.dp else 6.dp
    val bottom = if (last) 24.dp else 6.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** The gallery's order: the newest first, then what people look for most. */
internal val Gallery = listOf(
    KirieWidget.NOTIFICATIONS, KirieWidget.NEWS,
    KirieWidget.CARD_CLOCK, KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
    KirieWidget.WEEK, KirieWidget.BATTERY_BAR, KirieWidget.TILES, KirieWidget.PHONE_STATUS, KirieWidget.AGE,
    KirieWidget.STICKER_CLOCK, KirieWidget.FLIP_CLOCK, KirieWidget.DOT_CLOCK, KirieWidget.TAPE_CLOCK, KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK,
    KirieWidget.SUGGESTED,
    KirieWidget.AGENDA,
    KirieWidget.TODO, KirieWidget.HABIT,
    KirieWidget.YEAR,
    KirieWidget.COUNTDOWN, KirieWidget.PHOTO,
    KirieWidget.WORD_CLOCK,
    KirieWidget.STACKED_CLOCK, KirieWidget.SUN,
    KirieWidget.PEOPLE,
    KirieWidget.CONTROLS,
    KirieWidget.COUNTER, KirieWidget.NOTE,
    KirieWidget.TIMER,
    KirieWidget.WORLD_CLOCK,
    KirieWidget.WEATHER, KirieWidget.CALENDAR,
    KirieWidget.NOW_PLAYING,
    KirieWidget.FORECAST,
    KirieWidget.SCREEN_TIME, KirieWidget.BATTERY_RING,
    KirieWidget.MONTH,
    KirieWidget.ANALOG_CLOCK, KirieWidget.SWEEP_CLOCK,
    KirieWidget.SECONDS_CLOCK,
    KirieWidget.BATTERY, KirieWidget.NEXT_ALARM,
    KirieWidget.PROGRESS,
    KirieWidget.TORCH,
    KirieWidget.GLANCE,
    KirieWidget.CLOCK,
)

/** Marked "New" in the gallery. */
private val Fresh = setOf(
    KirieWidget.NOTIFICATIONS, KirieWidget.NEWS,
    KirieWidget.CARD_CLOCK, KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
    KirieWidget.WEEK, KirieWidget.BATTERY_BAR, KirieWidget.TILES, KirieWidget.PHONE_STATUS, KirieWidget.AGE,
    KirieWidget.TODO, KirieWidget.HABIT, KirieWidget.YEAR, KirieWidget.COUNTDOWN, KirieWidget.PHOTO,
    KirieWidget.WORD_CLOCK, KirieWidget.STACKED_CLOCK, KirieWidget.SUN, KirieWidget.PEOPLE, KirieWidget.TIMER,
    KirieWidget.SUGGESTED, KirieWidget.AGENDA, KirieWidget.CONTROLS, KirieWidget.COUNTER,
    KirieWidget.STICKER_CLOCK, KirieWidget.FLIP_CLOCK, KirieWidget.DOT_CLOCK, KirieWidget.TAPE_CLOCK, KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK,
)

/** Widgets without a card: text straight on the wallpaper. */
private val OnWallpaper = setOf(
    KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
    KirieWidget.CLOCK, KirieWidget.GLANCE, KirieWidget.STACKED_CLOCK, KirieWidget.WORD_CLOCK,
    KirieWidget.STICKER_CLOCK, KirieWidget.FLIP_CLOCK, KirieWidget.DOT_CLOCK, KirieWidget.TAPE_CLOCK, KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK,
)

private val KirieWidget.isWide: Boolean get() = spanX == 0 || spanX > 2

/** Wide widgets get a row of their own, small ones share one in twos. Order is kept as far as that allows. */
internal fun galleryRows(kinds: List<KirieWidget>): List<List<KirieWidget>> {
    val rows = mutableListOf<List<KirieWidget>>()
    var waiting: KirieWidget? = null
    for (kind in kinds) {
        val partner = waiting
        when {
            kind.isWide -> rows += listOf(kind)
            partner == null -> waiting = kind
            else -> {
                rows += listOf(partner, kind)
                waiting = null
            }
        }
    }
    waiting?.let { rows += listOf(it) }
    return rows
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
    KirieWidget.WORLD_CLOCK -> "World clock"
    KirieWidget.TODO -> "To-do"
    KirieWidget.HABIT -> "Habit"
    KirieWidget.COUNTDOWN -> "Countdown"
    KirieWidget.PEOPLE -> "People"
    KirieWidget.PHOTO -> "Photo"
    KirieWidget.YEAR -> "Year in dots"
    KirieWidget.SUN -> "Sunrise, sunset"
    KirieWidget.TIMER -> "Timers"
    KirieWidget.STACKED_CLOCK -> "Stacked clock"
    KirieWidget.WORD_CLOCK -> "Word clock"
    KirieWidget.SUGGESTED -> "Suggested apps"
    KirieWidget.AGENDA -> "Coming up"
    KirieWidget.CONTROLS -> "Quick controls"
    KirieWidget.COUNTER -> "Counter"
    KirieWidget.STICKER_CLOCK -> "Sticker clock"
    KirieWidget.FLIP_CLOCK -> "Flip board"
    KirieWidget.DOT_CLOCK -> "Dot clock"
    KirieWidget.TAPE_CLOCK -> "Tape words"
    KirieWidget.ORBIT_CLOCK -> "Orbit clock"
    KirieWidget.POSTER_CLOCK -> "Poster clock"
    KirieWidget.NOTIFICATIONS -> "Notifications"
    KirieWidget.NEWS -> "News"
    KirieWidget.APP_PANEL -> "App card"
    KirieWidget.CARD_CLOCK -> "Card clock"
    KirieWidget.TILE_CLOCK -> "Tile clock"
    KirieWidget.PIXEL_CLOCK -> "Block clock"
    KirieWidget.DATE_LINE -> "Date line"
    KirieWidget.MONTH_WORD -> "Big month"
    KirieWidget.WEEK -> "Week"
    KirieWidget.AGE -> "Age"
    KirieWidget.BATTERY_BAR -> "Battery bar"
    KirieWidget.TILES -> "Wi-Fi and Bluetooth"
    KirieWidget.PHONE_STATUS -> "Phone status"
}

/** Other words people may search a widget by. */
private fun keywords(kind: KirieWidget) = when (kind) {
    KirieWidget.CALENDAR, KirieWidget.MONTH, KirieWidget.GLANCE, KirieWidget.AGENDA -> "calendar events agenda"
    KirieWidget.SUGGESTED -> "predicted most used"
    KirieWidget.CONTROLS -> "wifi bluetooth volume torch flashlight toggles settings"
    KirieWidget.COUNTER -> "tally count water"
    KirieWidget.TORCH -> "flashlight"
    KirieWidget.FORECAST -> "weather"
    KirieWidget.NOW_PLAYING -> "music media player"
    KirieWidget.SCREEN_TIME -> "usage wellbeing"
    KirieWidget.WORLD_CLOCK -> "time zone cities"
    KirieWidget.PROGRESS -> "year week"
    KirieWidget.TODO -> "list tasks checklist shopping"
    KirieWidget.HABIT -> "tracker streak daily"
    KirieWidget.COUNTDOWN -> "days until since birthday event"
    KirieWidget.PEOPLE -> "contacts favourites call"
    KirieWidget.PHOTO -> "picture image gallery"
    KirieWidget.YEAR -> "days progress"
    KirieWidget.SUN -> "daylight weather"
    KirieWidget.TIMER -> "countdown minutes"
    KirieWidget.STACKED_CLOCK, KirieWidget.WORD_CLOCK -> "time text"
    KirieWidget.STICKER_CLOCK, KirieWidget.FLIP_CLOCK, KirieWidget.DOT_CLOCK, KirieWidget.TAPE_CLOCK, KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK -> "time date funky"
    KirieWidget.NOTIFICATIONS -> "messages reply inbox"
    KirieWidget.NEWS -> "headlines rss feed"
    KirieWidget.CARD_CLOCK, KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE -> "time date"
    KirieWidget.MONTH_WORD, KirieWidget.WEEK -> "calendar date"
    KirieWidget.AGE -> "birthday years"
    KirieWidget.BATTERY_BAR -> "power"
    KirieWidget.TILES -> "wifi bluetooth network"
    KirieWidget.PHONE_STATUS -> "storage memory ram music"
    else -> ""
}

private fun matches(kind: KirieWidget, query: String): Boolean =
    query.isBlank() || "kirie ${builtinLabel(kind)} ${keywords(kind)}".contains(query.trim(), ignoreCase = true)

/** One of Kirie's widgets, live on its backdrop, with its name and size under it. */
@Composable
internal fun BuiltinCard(kind: KirieWidget, height: Dp, modifier: Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    // Bare text needs a deeper backdrop to be read on, as it would a wallpaper.
    val deep = colors.dark || kind in OnWallpaper
    val backdrop = remember(colors, deep) {
        Brush.linearGradient(
            listOf(
                // Pale in light mode, so a page of these stays light; still a step darker than the cards on it.
                if (deep) lerp(colors.accent, Color.Black, if (colors.dark) 0.6f else 0.3f) else lerp(colors.accentSoft, colors.accent, 0.12f),
                if (deep) lerp(colors.accent, Color.Black, if (colors.dark) 0.76f else 0.5f) else lerp(colors.accentSoft, colors.accent, 0.34f),
            ),
        )
    }
    Column(modifier.clip(KirieShapes.Card).clickable(role = Role.Button, onClickLabel = "Add widget", onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().clip(KirieShapes.Card).background(backdrop).height(height + 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            WidgetPreview(kind, scale = PREVIEW_SCALE)
            // Over the preview, whose own buttons would otherwise swallow the tap meant for the card.
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
        Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 4.dp)) {
            Text(
                builtinLabel(kind),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.ink),
            )
            // Under the name, which on a small phone needs the whole width.
            Text(
                buildAnnotatedString {
                    append(if (kind.spanX == 0) "Full width" else "${kind.spanX} × ${kind.spanY}")
                    if (kind in Fresh) withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.SemiBold)) { append("  New") }
                },
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.muted),
            )
        }
    }
}

/** Small enough that a four-cell widget fits a narrow phone, and two small ones fit beside each other. */
private const val PREVIEW_SCALE = 0.74f

/** "Add to: This page | New page". */
@Composable
private fun PageChoice(toNewPage: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Add to", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.muted), modifier = Modifier.weight(1f).padding(start = 4.dp))
        Row(Modifier.clip(KirieShapes.Pill).background(colors.well).padding(horizontal = 4.dp).selectableGroup()) {
            listOf(false to "This page", true to "New page").forEach { (value, label) ->
                val selected = value == toNewPage
                Box(
                    Modifier
                        .heightIn(min = 48.dp)
                        .selectable(selected, role = Role.RadioButton) { onChange(value) }
                        .padding(vertical = 4.dp)
                        .background(if (selected) colors.accentSoft else Color.Transparent, KirieShapes.Pill)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (selected) colors.onAccentSoft else colors.muted))
                }
            }
        }
    }
}

/** An app with its icon and how many widgets it offers; unfolds to show them. */
@Composable
private fun AppGroup(
    group: WidgetGroup,
    unfolded: Boolean,
    onToggle: () -> Unit,
    shape: RoundedCornerShape,
    pictures: MutableMap<String, ImageBitmap>,
    spanFor: (AppWidgetProviderInfo) -> Pair<Int, Int>,
    onPick: (AppWidgetProviderInfo) -> Unit,
) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val icon = rememberPicture(pictures, group.packageName) {
        context.packageManager.getApplicationIcon(group.packageName).toBitmap(120, 120).asImageBitmap()
    }
    val turn = animateFloatAsState(if (unfolded) 180f else 0f, KirieMotion.spatial(), label = "widgetGroup")
    Column(Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(shape).background(colors.card)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (unfolded) "Expanded" else "Collapsed" }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(40.dp))
            else Box(Modifier.size(40.dp).background(colors.well, CircleShape))
            Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    group.appLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink),
                )
                Text(
                    (if (group.widgets.size == 1) "1 widget" else "${group.widgets.size} widgets") + if (group.isWork) " · Work" else "",
                    maxLines = 1,
                    style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted),
                )
            }
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = colors.muted, modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = turn.value })
        }
        AnimatedVisibility(
            visible = unfolded,
            enter = expandVertically(KirieMotion.spatial()) + fadeIn(KirieMotion.effects()),
            exit = shrinkVertically(KirieMotion.effects()) + fadeOut(KirieMotion.effects()),
        ) {
            // All of them at once, wrapped onto new lines, rather than a row to swipe through.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            ) {
                group.widgets.forEachIndexed { i, info ->
                    val preview = rememberPicture(pictures, "${group.key}/${info.provider.flattenToString()}") { loadPreview(context, info) }
                    WidgetCard(group.labels[i], spanFor(info), preview) { onPick(info) }
                }
            }
        }
    }
}

/** The picture kept under [key], loaded off the main thread the first time; null until then or if it can't be. */
@Composable
private fun rememberPicture(pictures: MutableMap<String, ImageBitmap>, key: String, load: () -> ImageBitmap?): ImageBitmap? {
    val picture by produceState(pictures[key], key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                try {
                    load()
                } catch (e: Exception) {
                    null
                }
            }?.also { pictures[key] = it }
        }
    }
    return picture
}

/** Another app's widget: its preview in the shape it will have, its name and its size. */
@Composable
private fun WidgetCard(label: String, span: Pair<Int, Int>, preview: ImageBitmap?, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    val (columns, rows) = span
    // A cell is about four fifths as wide as it is tall.
    val width = (132.dp * (columns * 0.8f / rows)).coerceIn(104.dp, 264.dp)
    Column(Modifier.width(width).clip(KirieShapes.Inner).clickable(role = Role.Button, onClickLabel = "Add widget", onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(132.dp).clip(KirieShapes.Inner).background(colors.well), contentAlignment = Alignment.Center) {
            if (preview != null) Image(preview, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(10.dp))
        }
        Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
            Text(
                label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.ink),
            )
            Text("$columns × $rows", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.muted))
        }
    }
}

@Composable
private fun Note(text: String) =
    Text(text, style = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = KirieTheme.colors.muted), modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp))

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = KirieTheme.colors.ink, modifier = Modifier.size(24.dp))
    }
}

/** A search pill for the whole gallery. */
@Composable
private fun WidgetSearch(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
    val text = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = colors.ink)
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        cursorBrush = SolidColor(colors.accent),
        textStyle = text,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // The results are already there, so Search only puts the keyboard away.
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(52.dp).clip(KirieShapes.Pill).background(colors.well).padding(start = 16.dp, end = 2.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search widgets", maxLines = 1, style = text.copy(color = colors.muted))
                    inner()
                }
                if (query.isNotEmpty()) RoundIcon(Icons.Rounded.Close, "Clear search") { onQuery("") }
            }
        },
    )
}

private fun loadGroups(context: Context): List<WidgetGroup> {
    val host = KirieWidgetHost.get(context)
    val users = context.getSystemService(UserManager::class.java)
    val profiles = users.userProfiles
    val pm = context.packageManager
    val collator = java.text.Collator.getInstance()
    return host.providers(profiles)
        .groupBy { it.provider.packageName to it.profile }
        .map { (key, widgets) ->
            val (packageName, profile) = key
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
            } catch (e: Exception) {
                packageName
            }
            val sorted = widgets.distinctBy { it.provider }.map { it to (it.loadLabel(pm) ?: "") }.sortedBy { it.second }
            WidgetGroup(label, packageName, profile != Process.myUserHandle(), users.getSerialNumberForUser(profile), sorted.map { it.first }, sorted.map { it.second })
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
