package dev.kirie.launcher.ui.settings

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.search.SearchRank
import dev.kirie.launcher.ui.home.windowSize
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/*
 * Controls for a longer list of choices. All of them show every choice on the page itself, so
 * nothing in settings has to be opened first to be chosen.
 */

/** Whether the text is so large, or the screen so narrow, that things side by side need more room. */
@Composable
internal fun largeText(): Boolean = LocalDensity.current.fontScale * (411.dp / minOf(windowSize().width, 411.dp)) > 1.15f

/** One choice from a list of short names, as pills in even columns. */
@Composable
internal fun <T> PillRow(
    label: String,
    options: List<T>,
    selected: T?,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    columns: Int = 3,
    /** False where the topic's own row already says what this sets. The search shows the label anyway. */
    labelled: Boolean = true,
) = Pills(label, options, { it == selected }, name, onSelect, columns, labelled, single = true)

/** Short names that are each on or off, as pills in even columns. */
@Composable
internal fun <T> PillsRow(
    label: String,
    options: List<T>,
    isOn: (T) -> Boolean,
    name: (T) -> String,
    onTap: (T) -> Unit,
    columns: Int = 3,
    labelled: Boolean = true,
) = Pills(label, options, isOn, name, onTap, columns, labelled, single = false)

@Composable
private fun <T> Pills(
    label: String,
    options: List<T>,
    isOn: (T) -> Boolean,
    name: (T) -> String,
    onTap: (T) -> Unit,
    columns: Int,
    labelled: Boolean,
    single: Boolean,
) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    val perRow = if (largeText()) (columns - 1).coerceAtLeast(2) else columns
    BlockRow(label, options.joinToString(" ", transform = name)) {
        if (labelled || inSearch()) RowText(label, "", Modifier.padding(top = 4.dp, bottom = 6.dp))
        val names = options.map(name)
        val measurer = rememberTextMeasurer()
        val style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        BoxWithConstraints {
        // Fewer in a row when a name wouldn't fit its pill (large text, a narrow screen).
        val widest = with(LocalDensity.current) { (names.maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0).toDp() } + 12.dp
        val fits = ((maxWidth + 6.dp) / (widest + 6.dp)).toInt().coerceIn(1, perRow)
        Column(Modifier.padding(vertical = 2.dp).then(if (single) Modifier.selectableGroup() else Modifier), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.chunked(fits).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { option ->
                        val on = isOn(option)
                        val fill by animateColorAsState(if (on) colors.accent else colors.well, KirieMotion.effects(), label = "pill")
                        val ink by animateColorAsState(if (on) colors.onAccent else colors.muted, KirieMotion.effects(), label = "pill-text")
                        val tap = {
                            if (!on || !single) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onTap(option)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 36.dp)
                                .clip(CircleShape)
                                .drawBehind { drawRect(fill) }
                                .then(
                                    if (single) Modifier.selectable(on, role = Role.RadioButton, onClick = tap)
                                    else Modifier.toggleable(on, role = Role.Switch) { tap() },
                                )
                                .padding(horizontal = 6.dp),
                        ) {
                            Text(
                                name(option),
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = Brand, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 14.sp, color = ink),
                            )
                        }
                    }
                    repeat(fits - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        }
    }
}

/** Two or three words that switch between ways to choose; the one in use is underlined. */
@Composable
internal fun WordTabs(words: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = KirieTheme.colors
    Row(Modifier.padding(horizontal = 4.dp, vertical = 2.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        words.forEachIndexed { i, word ->
            val on = i == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .selectable(on, role = Role.Tab) { onSelect(i) }
                    .drawBehind { if (on) drawRect(colors.accent, Offset(0f, size.height - 6.dp.toPx()), Size(size.width, 2.dp.toPx())) },
            ) {
                Text(word, maxLines = 1, style = titleStyle().copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) colors.ink else colors.muted))
            }
        }
    }
}

/** Two sliders side by side, or under each other in the search and with large text. */
@Composable
internal fun SliderPair(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    if (inSearch() || largeText()) {
        first()
        second()
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(Modifier.weight(1f)) { first() }
            Box(Modifier.weight(1f)) { second() }
        }
    }
}

/** From this many apps on there is a field to search them. */
private const val SEARCH_FROM = 12

/** What a chosen app looks like in an [AppGrid]. */
internal enum class AppMark { TICK, HIDDEN }

/**
 * The person's apps with the [chosen] ones marked, to tap on the page itself. The chosen ones come
 * first; the order stays as it was when the page opened, so nothing jumps under the finger.
 */
@Composable
internal fun AppGrid(
    apps: List<AppInfo>,
    chosen: Set<String>,
    onTap: (AppInfo) -> Unit,
    /** What TalkBack says for a chosen app, and for any other. */
    onText: String,
    offText: String,
    mark: AppMark = AppMark.TICK,
    columns: Int = 4,
    /** Shows this many rows until the rest is asked for. */
    firstRows: Int = Int.MAX_VALUE,
) {
    if (inSearch()) return
    var query by rememberSaveable { mutableStateOf("") }
    var all by remember { mutableStateOf(false) }
    val sorted = remember(apps) { apps.sortedBy { it.key !in chosen } }
    val found = remember(sorted, query) {
        val q = SearchRank.normalize(query.trim())
        if (q.isEmpty()) sorted else sorted.filter { q in SearchRank.normalize(it.label) }
    }
    val rows = remember(found, columns) { found.chunked(columns) }
    val wanted = if (all) rows.size else minOf(rows.size, firstRows)
    // A few rows at once and the rest in the next frames, so a page with every app opens smoothly.
    var ready by remember { mutableIntStateOf(6) }
    LaunchedEffect(wanted) { while (ready < wanted) { withFrameNanos { }; ready += 2 } }
    val rowHeight = 88.dp

    Column(Modifier.padding(top = 6.dp)) {
        if (apps.size >= SEARCH_FROM) SearchField(query, "Search apps", { query = it }, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp))
        rows.take(minOf(wanted, ready)).forEach { row ->
            Row(Modifier.heightIn(min = rowHeight)) {
                row.forEach { app -> AppCell(app, app.key in chosen, mark, onText, offText, Modifier.weight(1f)) { onTap(app) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (wanted > ready) Spacer(Modifier.height(rowHeight * (wanted - ready)))
        if (wanted < rows.size) TextAction("Show all ${found.size} apps") { all = true }
        if (found.isEmpty()) {
            Text(if (apps.isEmpty()) "No apps" else "No app called “${query.trim()}”", style = supportingStyle(), modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp))
        }
    }
}

@Composable
private fun AppCell(app: AppInfo, on: Boolean, mark: AppMark, onText: String, offText: String, modifier: Modifier, onTap: () -> Unit) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(KirieShapes.Inner)
            .toggleable(on, role = Role.Checkbox) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onTap()
            }
            .semantics { stateDescription = if (on) onText else offText }
            .padding(vertical = 6.dp),
    ) {
        Box {
            Image(app.icon, contentDescription = null, modifier = Modifier.size(48.dp).alpha(if (on && mark == AppMark.HIDDEN) 0.38f else 1f))
            if (on) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp).size(22.dp).background(colors.ground, CircleShape).padding(2.dp).background(colors.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (mark == AppMark.HIDDEN) Icons.Outlined.VisibilityOff else Icons.Outlined.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(13.dp))
                }
            }
        }
        Text(
            app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Brand, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, color = if (on && mark == AppMark.HIDDEN) colors.muted else colors.ink),
            modifier = Modifier.padding(start = 3.dp, end = 3.dp, top = 6.dp),
        )
    }
}
