package dev.kirie.launcher.ui.settings

import androidx.compose.ui.layout.layoutId
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieColors
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/*
 * Kirie's settings parts. Each section is one paper card of compact rows split by hairlines.
 * Five controls cover every setting: a stepper for numbers, segments for 2–4 short choices,
 * a square paper switch, a picker that opens its choices under the row for long lists, and
 * dots for colours and shapes. Rows are at least 52dp tall; small controls keep a 44dp touch
 * area by drawing their pill smaller than the box that takes the tap.
 */

private val CardRadius = 12.dp
private val RowMinHeight = 52.dp

/** A paper tile: a lighter card with a hairline edge and a hard offset "cut-out" shadow. */
private fun Modifier.paperTile(colors: KirieColors, shadow: Dp = 3.dp, radius: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return drawBehind {
        val s = shadow.toPx()
        translate(s, s) {
            drawRoundRect(colors.back, cornerRadius = CornerRadius(radius.toPx()))
        }
    }
        .clip(shape)
        .background(colors.card)
        .border(1.dp, colors.line, shape)
}

/** The vermilion 切 seal. */
@Composable
internal fun Seal(size: Dp = 34.dp) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.19f))
            .background(colors.accent),
        contentAlignment = Alignment.Center,
    ) {
        Text("切", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.58f).sp, color = colors.onAccent))
    }
}

@Composable
internal fun TextAction(label: String, onClick: () -> Unit) = TextAction(label, color = null, onClick = onClick)

/** A text button in [color] (ink when null). */
@Composable
internal fun TextAction(label: String, color: Color?, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.6.sp, color = color ?: colors.ink))
    }
}

/** One row of small tabs in a recessed well: a line icon over a short name. The chosen one is lifted out. */
@Composable
internal fun TabBar(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    icons: List<DrawScope.(Color) -> Unit>,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CardRadius))
            .background(colors.well)
            .padding(3.dp),
    ) {
        tabs.forEachIndexed { i, name ->
            val isSelected = i == selected
            val shape = RoundedCornerShape(9.dp)
            val tint = if (isSelected) colors.ink else colors.muted
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .then(
                        if (isSelected) {
                            Modifier
                                .drawBehind {
                                    val s = 1.5.dp.toPx()
                                    translate(s, s) { drawRoundRect(colors.back, cornerRadius = CornerRadius(9.dp.toPx())) }
                                }
                                .clip(shape)
                                .background(colors.sheet)
                                .border(1.dp, colors.line, shape)
                        } else {
                            Modifier.clip(shape)
                        },
                    )
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(i) }),
            ) {
                icons.getOrNull(i)?.let { glyph -> Canvas(Modifier.size(16.dp)) { glyph(if (isSelected) colors.accent else tint) } }
                Text(
                    name,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.1.sp, color = tint),
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

/**
 * A numbered section (一, 二, …): a small Mincho heading, then its rows on one paper card,
 * then an optional muted [note] under the card. With no [rows], only the heading and note show.
 */
@Composable
internal fun Section(numeral: String, title: String, note: String? = null, icon: Glyph? = null, rows: (@Composable () -> Unit)?) {
    val colors = KirieTheme.colors
    val query = LocalSettingsQuery.current.trim()
    if (query.isNotEmpty()) {
        // Searching: a section whose title matches shows whole; otherwise only its matching
        // rows show, and the section disappears when none do.
        if (title.contains(query, ignoreCase = true)) {
            CompositionLocalProvider(LocalSettingsQuery provides "") { Section(numeral, title, note, icon, rows) }
            return
        }
        if (rows == null) return
        var visibleRows by remember { mutableIntStateOf(0) }
        if (visibleRows > 0) SectionTitle(numeral, title, icon, colors)
        SettingsCard(rows, filtering = true, visible = visibleRows > 0, onVisibleRows = { visibleRows = it })
        return
    }
    // On a page whose only section has the page's own name, the header already says it.
    if (title != LocalPageTitle.current) SectionTitle(numeral, title, icon, colors) else Spacer(Modifier.height(10.dp))
    if (rows != null) SettingsCard(rows)
    if (!note.isNullOrEmpty()) NoteText(note)
}

/** The title of the settings page being shown, or null on a tab or in the search results. */
internal val LocalPageTitle = compositionLocalOf<String?> { null }

/** A small spaced-out capital heading over a tab's cards ("ESSENTIALS", "MORE"). */
@Composable
internal fun GroupLabel(text: String) {
    Text(
        text.uppercase(),
        style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.2.sp, color = KirieTheme.colors.muted),
        modifier = Modifier.padding(start = 4.dp, top = 22.dp),
    )
}

/** Rows on a paper card with no section title; [tiles] (if any) sit above the rows. */
@Composable
internal fun PlainCard(tiles: (@Composable () -> Unit)? = null, rows: @Composable () -> Unit) {
    SettingsCard({
        tiles?.invoke()
        rows()
    })
}

/**
 * A tab's few most-changed settings. On the tab they sit on a card under "Essentials"; in the
 * search results they become a normal section called [searchTitle], so its rows filter.
 */
@Composable
internal fun Essentials(searchTitle: String, rows: @Composable () -> Unit) {
    if (LocalSettingsQuery.current.isNotBlank()) {
        Section("", searchTitle, rows = rows)
        return
    }
    GroupLabel("Essentials")
    PlainCard(rows = rows)
}

/** A small recessed tile: a label over "− value +". Three fit side by side. */
@Composable
internal fun MiniStepperTile(label: String, value: Int, range: IntRange, modifier: Modifier = Modifier, onValue: (Int) -> Unit) {
    val colors = KirieTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(colors.well)
            .padding(top = 9.dp, bottom = 2.dp)
            .semantics(mergeDescendants = false) { stateDescription = "$label $value" },
    ) {
        Text(label, maxLines = 1, style = TextStyle(fontFamily = Gothic, fontSize = 11.sp, color = colors.muted))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniTileButton("Decrease $label", value - 1 >= range.first, { onValue((value - 1).coerceIn(range)) }) { drawMinus(it) }
            Text(
                "$value",
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink),
                modifier = Modifier.widthIn(min = 18.dp),
            )
            MiniTileButton("Increase $label", value + 1 <= range.last, { onValue((value + 1).coerceIn(range)) }) { drawPlus(it) }
        }
    }
}

@Composable
private fun MiniTileButton(description: String, enabled: Boolean, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val colors = KirieTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 36.dp, height = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.3f),
    ) {
        Canvas(Modifier.size(11.dp)) { glyph(colors.muted) }
    }
}

/**
 * What's typed in the settings search; empty when not searching. Rows whose label and
 * description don't contain it draw nothing.
 */
internal val LocalSettingsQuery = compositionLocalOf { "" }

/**
 * A dialog opened from a settings row. Dialogs inherit the settings search, so without this one
 * opened from a search result would hide each of its own rows that doesn't match.
 */
@Composable
internal fun SettingsDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest) {
        CompositionLocalProvider(LocalSettingsQuery provides "", content = content)
    }
}

/** Marks a card's direct child as a setting row, so a search counts and shows only real rows. */
private const val ROW_TAG = "setting-row"

/** True when the row should show for the current search. */
@Composable
private fun rowMatches(label: String, description: String): Boolean {
    val q = LocalSettingsQuery.current.trim()
    return q.isEmpty() || label.contains(q, ignoreCase = true) || description.contains(q, ignoreCase = true)
}

@Composable
private fun SectionTitle(numeral: String, title: String, icon: Glyph?, colors: KirieColors) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.padding(start = 4.dp, top = 24.dp),
    ) {
        if (icon != null) Canvas(Modifier.size(14.dp)) { icon(colors.muted) }
        Text(title, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.ink))
    }
}

/** Stacks rows on a paper card and draws a hairline between each pair. Rows that draw nothing take no space. */
@Composable
private fun SettingsCard(
    rows: @Composable () -> Unit,
    /** Searching: only setting rows count, and anything else on the card (previews) is left out. */
    filtering: Boolean = false,
    /** Searching: whether any row matched (known from the previous layout). */
    visible: Boolean = true,
    onVisibleRows: (Int) -> Unit = {},
) {
    val colors = KirieTheme.colors
    // Where each hairline goes, written during layout and read when the card is drawn.
    val lines = remember { mutableListOf<Int>() }
    val reportRows by rememberUpdatedState(onVisibleRows)
    Layout(
        content = rows,
        modifier = if (!visible) {
            // Nothing matched: the card takes no space, but its rows stay composed so a
            // change in the search can bring them back.
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .padding(top = 10.dp, end = 2.dp, bottom = 2.dp)
                .fillMaxWidth()
                .paperTile(colors, shadow = 2.dp, radius = CardRadius)
                .drawBehind {
                    val pad = 14.dp.toPx()
                    lines.forEach { y ->
                        drawLine(colors.lineSoft, Offset(pad, y.toFloat()), Offset(size.width - pad, y.toFloat()), strokeWidth = 1.dp.toPx())
                    }
                }
                .padding(horizontal = 14.dp)
        },
    ) { measurables, constraints ->
        // Hidden rows are measured as wide as they would be on the padded card. The card fills the
        // width, so its minimum is its maximum: both have to shrink, or the constraints are invalid.
        val rowWidth = if (visible) constraints.maxWidth else (constraints.maxWidth - 28.dp.roundToPx()).coerceAtLeast(0)
        val inner = constraints.copy(minWidth = constraints.minWidth.coerceAtMost(rowWidth), maxWidth = rowWidth, minHeight = 0)
        val all = measurables.map { it to it.measure(inner) }
        val shown = all.filter { (m, p) -> p.height > 0 && (!filtering || m.layoutId == ROW_TAG) }.map { it.second }
        if (filtering) reportRows(shown.size)
        val height = if (visible) shown.sumOf { it.height } else 0
        layout(constraints.maxWidth, height) {
            lines.clear()
            if (!visible) return@layout
            var y = 0
            shown.forEach { p ->
                if (y > 0) lines += y
                p.place(0, y)
                y += p.height
            }
        }
    }
}

/** A short muted note under a card. */
@Composable
internal fun NoteText(text: String) {
    Text(
        text,
        style = TextStyle(fontFamily = Gothic, fontSize = 11.5.sp, lineHeight = 16.5.sp, color = KirieTheme.colors.muted),
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 9.dp),
    )
}

/** The label (and optional one-line description) on the left of every row. */
@Composable
private fun RowText(label: String, description: String, modifier: Modifier, labelColor: Color? = null) {
    val colors = KirieTheme.colors
    Column(modifier) {
        Text(label, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp, color = labelColor ?: colors.ink))
        if (description.isNotEmpty()) {
            Text(
                description,
                style = TextStyle(fontFamily = Gothic, fontSize = 11.5.sp, lineHeight = 15.5.sp, color = colors.muted),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** The shared row frame: label on the left, a control on the right. */
@Composable
private fun SettingRow(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    labelColor: Color? = null,
    icon: Glyph? = null,
    trailing: @Composable () -> Unit,
) {
    val colors = KirieTheme.colors
    if (!rowMatches(label, description)) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .layoutId(ROW_TAG)
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .padding(vertical = 8.dp),
    ) {
        if (icon != null) {
            Canvas(Modifier.size(17.dp)) { icon(labelColor ?: colors.muted) }
            Spacer(Modifier.width(13.dp))
        }
        RowText(label, description, Modifier.weight(1f), labelColor)
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}


/** − value + for numbers. The pill is drawn 30dp tall; each button takes taps across 36 × 44dp. */
@Composable
internal fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onValue: (Int) -> Unit,
    step: Int = 1,
    unit: String = "",
    description: String = "",
) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    val step1: (Int) -> Unit = { dir ->
        val next = (value + dir * step).coerceIn(range)
        if (next != value) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onValue(next)
        }
    }
    SettingRow(label, description) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(44.dp)
                .drawBehind {
                    val h = 30.dp.toPx()
                    val top = (size.height - h) / 2
                    val r = CornerRadius(9.dp.toPx())
                    drawRoundRect(colors.sheet, Offset(0f, top), Size(size.width, h), r)
                    drawRoundRect(colors.line, Offset(0f, top), Size(size.width, h), r, style = Stroke(1.dp.toPx()))
                }
                .semantics(mergeDescendants = false) { stateDescription = "$label $value$unit" },
        ) {
            MiniStepButton("Decrease $label", value - step >= range.first, { step1(-1) }) { drawMinus(it) }
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.widthIn(min = 30.dp), horizontalArrangement = Arrangement.Center) {
                // The number rolls up when it grows and down when it shrinks, like a counter.
                AnimatedContent(
                    targetState = value,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInVertically(tween(160)) { h -> dir * h / 2 } + fadeIn(tween(160))) togetherWith
                            (slideOutVertically(tween(120)) { h -> -dir * h / 2 } + fadeOut(tween(120)))
                    },
                    label = "stepper",
                ) { v ->
                    Text("$v", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, color = colors.ink))
                }
                if (unit.isNotEmpty()) {
                    Text(unit, style = TextStyle(fontFamily = Gothic, fontSize = 10.sp, lineHeight = 14.sp, color = colors.muted), modifier = Modifier.padding(start = 1.dp, bottom = 1.dp))
                }
            }
            MiniStepButton("Increase $label", value + step <= range.last, { step1(1) }) { drawPlus(it) }
        }
    }
}

@Composable
private fun MiniStepButton(description: String, enabled: Boolean, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val colors = KirieTheme.colors
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val click by rememberUpdatedState(onClick)
    val canRepeat by rememberUpdatedState(enabled)
    // Set once holding has started repeating, so letting go doesn't add one more step.
    var repeated by remember { mutableStateOf(false) }
    // Hold to keep stepping: after 400 ms, one step every 90 ms, as on a number picker.
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(400)
        repeated = true
        while (canRepeat) {
            click()
            delay(90)
        }
    }
    val scale by animateFloatAsState(if (pressed && enabled) 0.82f else 1f, tween(90), label = "step")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(34.dp)
            .fillMaxHeight()
            .clickable(enabled = enabled, role = Role.Button, interactionSource = press, indication = null) {
                if (!repeated) onClick()
                repeated = false
            }
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.3f),
    ) {
        Canvas(
            Modifier
                .size(12.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        ) { glyph(colors.ink) }
    }
}

/** 2–4 short choices side by side in a recessed well; one tap picks. */
@Composable
internal fun <T> SegmentedRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    description: String = "",
    enabled: Boolean = true,
) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    // Where each segment sits, so the selected "paper" can slide from one to the next.
    val spots = remember(options) { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val index = options.indexOf(selected)
    val spot = spots[index]
    val pillX = remember { Animatable(Float.NaN) }
    val pillW = remember { Animatable(Float.NaN) }
    LaunchedEffect(spot) {
        val (x, w) = spot ?: return@LaunchedEffect
        if (pillX.value.isNaN()) {
            pillX.snapTo(x); pillW.snapTo(w)
        } else {
            launch { pillX.animateTo(x, spring(dampingRatio = 0.8f, stiffness = 600f)) }
            pillW.animateTo(w, spring(dampingRatio = 0.8f, stiffness = 600f))
        }
    }
    SettingRow(label, description, Modifier.alpha(if (enabled) 1f else 0.45f)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .height(44.dp)
                .drawBehind {
                    val h = 30.dp.toPx()
                    drawRoundRect(colors.well, Offset(0f, (size.height - h) / 2), Size(size.width, h), CornerRadius(9.dp.toPx()))
                    val x = pillX.value
                    val w = pillW.value
                    if (!x.isNaN() && !w.isNaN() && index >= 0) {
                        val ph = 26.dp.toPx()
                        val top = (size.height - ph) / 2
                        val r = CornerRadius(7.dp.toPx())
                        val sh = 1.5.dp.toPx()
                        drawRoundRect(colors.back, Offset(x + sh, top + sh), Size(w, ph), r)
                        drawRoundRect(colors.card, Offset(x, top), Size(w, ph), r)
                        drawRoundRect(colors.line, Offset(x, top), Size(w, ph), r, style = Stroke(1.dp.toPx()))
                    }
                }
                .padding(horizontal = 2.dp),
        ) {
            options.forEachIndexed { i, option ->
                val isSelected = option == selected
                val textColor by animateColorAsState(if (isSelected) colors.ink else colors.muted, tween(180), label = "segment")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxHeight()
                        .onPlaced { c ->
                            // Position inside the row (the row's own 2 dp padding included).
                            val x = c.positionInParent().x
                            spots[i] = x to c.size.width.toFloat()
                        }
                        .selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(option)
                            },
                        )
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        name(option),
                        maxLines = 1,
                        style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = textColor),
                    )
                }
            }
        }
    }
}

/** Segments over every value of an enum. */
@Composable
internal fun <T : Enum<T>> EnumSegments(
    label: String,
    value: T,
    name: (T) -> String,
    description: String = "",
    onValue: (T) -> Unit,
) {
    val options: List<T> = remember(value.declaringJavaClass) { value.declaringJavaClass.enumConstants.toList() }
    SegmentedRow(label, options, value, name, onValue, description)
}

/**
 * For long lists: the current value in the accent colour with a small chevron. Tapping opens
 * the choices as paper chips right under the row; picking one closes them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> PickerRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    description: String = "",
    enabled: Boolean = true,
    icon: Glyph? = null,
) {
    val colors = KirieTheme.colors
    var open by rememberSaveable(label) { mutableStateOf(false) }
    val expanded = open && enabled
    if (!rowMatches(label, description)) return
    Column(Modifier.layoutId(ROW_TAG).animateContentSize()) {
        SettingRow(
            label,
            description,
            Modifier
                .alpha(if (enabled) 1f else 0.45f)
                .clickable(enabled = enabled, role = Role.DropdownList, interactionSource = null, indication = null, onClickLabel = "Change $label") { open = !open },
            icon = icon,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name(selected), maxLines = 1, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.accent))
                Spacer(Modifier.width(5.dp))
                Canvas(Modifier.size(12.dp).rotate(if (expanded) 180f else 0f)) { drawChevronDown(colors.accent) }
            }
        }
        if (expanded) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
            ) {
                options.forEach { option ->
                    val isSelected = option == selected
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(32.dp)
                            .clip(shape)
                            .background(if (isSelected) colors.ink else colors.card)
                            .border(1.dp, if (isSelected) colors.ink else colors.line, shape)
                            .selectable(selected = isSelected, role = Role.RadioButton) {
                                onSelect(option)
                                open = false
                            }
                            .padding(horizontal = 10.dp),
                    ) {
                        Text(name(option), style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = if (isSelected) colors.sheet else colors.ink))
                    }
                }
            }
        }
    }
}

/** Picks by sight: a row of small drawn marks (colours, shapes); the chosen one gets an ink ring. */
@Composable
internal fun <T> DotsRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    description: String = name(selected),
    mark: DrawScope.(T, Boolean, KirieColors) -> Unit,
) {
    val colors = KirieTheme.colors
    SettingRow(label, description) {
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 28.dp, height = 40.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton, interactionSource = null, indication = null) { onSelect(option) }
                        .semantics { contentDescription = name(option) },
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .then(if (isSelected) Modifier.border(1.5.dp, colors.ink, RoundedCornerShape(8.dp)) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(18.dp)) { mark(option, isSelected, colors) }
                    }
                }
            }
        }
    }
}

/** The paper switch: a square-cornered 38 × 22 track with a seal-like thumb. The whole row toggles. */
@Composable
internal fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    icon: Glyph? = null,
    onChange: (Boolean) -> Unit,
) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    SettingRow(
        label,
        description,
        Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch) { v ->
                haptics.performHapticFeedback(if (v) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(v)
            },
        icon = icon,
    ) {
        val trackShape = RoundedCornerShape(7.dp)
        // The thumb slides across and the track fills with the accent, instead of jumping.
        val progress by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 700f), label = "switch")
        val fill = lerp(Color.Transparent, colors.accent, progress)
        val edge = lerp(colors.muted, colors.accent, progress)
        val thumb = lerp(colors.muted, colors.sheet, progress)
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .width(38.dp)
                .height(22.dp)
                .clip(trackShape)
                .background(fill)
                .border(1.5.dp, edge, trackShape)
                .padding(horizontal = 3.5.dp),
        ) {
            Box(
                Modifier
                    .graphicsLayer { translationX = (31.dp - 15.dp).toPx() * progress }
                    .size(15.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(thumb),
            )
        }
    }
}

/** A row that opens something outside Kirie (a system screen), marked with an out-arrow. */
@Composable
internal fun LinkRow(label: String, description: String = "", warn: Boolean = false, icon: Glyph? = null, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    GoRow(label, description, "", if (warn) colors.accent else null, icon, onClick) { drawExternal(it) }
}

/**
 * A row that opens something inside Kirie or runs an action, marked with a chevron; [value]
 * (such as "2 hidden") sits before it.
 */
@Composable
internal fun ActionRow(label: String, description: String = "", onClick: () -> Unit, value: String = "", danger: Boolean = false, icon: Glyph? = null) {
    val colors = KirieTheme.colors
    GoRow(label, description, value, if (danger) colors.accent else null, icon, onClick) { drawChevron(it) }
}

@Composable
private fun GoRow(label: String, description: String, value: String, labelColor: Color?, icon: Glyph?, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val colors = KirieTheme.colors
    SettingRow(
        label,
        description,
        Modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        labelColor,
        icon,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value.isNotEmpty()) {
                Text(value, maxLines = 1, style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted))
                Spacer(Modifier.width(5.dp))
            }
            Canvas(Modifier.size(12.dp)) { glyph(colors.muted) }
        }
    }
}

/** − value + in one tile, for dialogs (widget resize). Each tap saves straight away. */
@Composable
internal fun StepperTile(
    label: String,
    value: Int,
    range: IntRange,
    onValue: (Int) -> Unit,
    step: Int = 1,
    unit: String = "",
) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .paperTile(colors)
            .padding(4.dp)
            .semantics(mergeDescendants = false) { stateDescription = "$label $value$unit" },
    ) {
        StepButton(
            description = "Decrease $label",
            enabled = value - step >= range.first,
            onClick = { onValue((value - step).coerceIn(range)) },
        ) { color -> drawMinus(color) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$value", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 28.sp, color = colors.ink))
                if (unit.isNotEmpty()) {
                    Text(unit, style = TextStyle(fontFamily = Gothic, fontSize = 11.5.sp, color = colors.muted), modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Text(
                label,
                maxLines = 1,
                style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, letterSpacing = 0.4.sp, color = colors.muted),
            )
        }
        StepButton(
            description = "Increase $label",
            enabled = value + step <= range.last,
            onClick = { onValue((value + step).coerceIn(range)) },
        ) { color -> drawPlus(color) }
    }
}

@Composable
private fun StepButton(description: String, enabled: Boolean, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val colors = KirieTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(40.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.3f),
    ) {
        Canvas(Modifier.size(14.dp)) { glyph(colors.ink) }
    }
}

/** A small paper dialog that asks before something can't be undone. */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    SettingsDialog(onDismissRequest = onDismiss) {
        dev.kirie.launcher.ui.common.PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 22.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
                Text(title, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                Text(
                    message,
                    style = TextStyle(fontFamily = Gothic, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 8.dp, end = 10.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    TextAction("Cancel", onDismiss)
                    TextAction(confirm, color = colors.accent, onClick = onConfirm)
                }
            }
        }
    }
}

// Small stroke glyphs, drawn rather than pulled from an icon library.

private fun DrawScope.stroke(color: Color, from: Offset, to: Offset) =
    drawLine(color, from, to, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)

private fun DrawScope.drawMinus(color: Color) {
    val w = size.width; val h = size.height
    stroke(color, Offset(w * 0.2f, h / 2), Offset(w * 0.8f, h / 2))
}

private fun DrawScope.drawPlus(color: Color) {
    val w = size.width; val h = size.height
    drawMinus(color)
    stroke(color, Offset(w / 2, h * 0.2f), Offset(w / 2, h * 0.8f))
}

/** A single chevron pointing right: "opens inside Kirie". */
private fun DrawScope.drawChevron(color: Color) {
    val w = size.width; val h = size.height
    stroke(color, Offset(w * 0.38f, h * 0.22f), Offset(w * 0.66f, h * 0.5f))
    stroke(color, Offset(w * 0.66f, h * 0.5f), Offset(w * 0.38f, h * 0.78f))
}

/** An arrow pointing up and out: "opens elsewhere". */
private fun DrawScope.drawExternal(color: Color) {
    val w = size.width; val h = size.height
    stroke(color, Offset(w * 0.25f, h * 0.75f), Offset(w * 0.75f, h * 0.25f))
    stroke(color, Offset(w * 0.32f, h * 0.25f), Offset(w * 0.75f, h * 0.25f))
    stroke(color, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.75f, h * 0.68f))
}

/** A single chevron pointing down: "opens choices here". */
private fun DrawScope.drawChevronDown(color: Color) {
    val w = size.width; val h = size.height
    stroke(color, Offset(w * 0.22f, h * 0.38f), Offset(w * 0.5f, h * 0.66f))
    stroke(color, Offset(w * 0.5f, h * 0.66f), Offset(w * 0.78f, h * 0.38f))
}

// Tab glyphs: tiny line drawings, one per settings tab.

private fun DrawScope.thin(color: Color, from: Offset, to: Offset) =
    drawLine(color, from, to, strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)

private val thinStroke: DrawScope.() -> androidx.compose.ui.graphics.drawscope.Stroke = {
    androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
}

/** A small house: the home screen. */
internal val TabGlyphHome: DrawScope.(Color) -> Unit = { c ->
    val w = size.width; val h = size.height
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(w * 0.1f, h * 0.48f); lineTo(w * 0.5f, h * 0.1f); lineTo(w * 0.9f, h * 0.48f)
        moveTo(w * 0.22f, h * 0.38f); lineTo(w * 0.22f, h * 0.9f); lineTo(w * 0.78f, h * 0.9f); lineTo(w * 0.78f, h * 0.38f)
    }
    drawPath(p, c, style = thinStroke())
}

/** Four squares: the app drawer. */
internal val TabGlyphDrawer: DrawScope.(Color) -> Unit = { c ->
    val s = size.width * 0.36f
    val r = CornerRadius(s * 0.25f)
    for ((x, y) in listOf(0.08f to 0.08f, 0.56f to 0.08f, 0.08f to 0.56f, 0.56f to 0.56f)) {
        drawRoundRect(c, Offset(size.width * x, size.height * y), androidx.compose.ui.geometry.Size(s, s), r, style = thinStroke())
    }
}

/** A half-inked circle: look & feel. */
internal val TabGlyphLook: DrawScope.(Color) -> Unit = { c ->
    val r = size.minDimension * 0.42f
    drawCircle(c, r, style = thinStroke())
    drawArc(c, 90f, 180f, useCenter = true, topLeft = Offset(center.x - r, center.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2))
}

/** A rounded tile with a dot: icons. */
internal val TabGlyphIcons: DrawScope.(Color) -> Unit = { c ->
    val w = size.width
    drawRoundRect(c, Offset(w * 0.1f, w * 0.1f), androidx.compose.ui.geometry.Size(w * 0.8f, w * 0.8f), CornerRadius(w * 0.26f), style = thinStroke())
    drawCircle(c, w * 0.14f, center)
}

/** A magnifier: search. */
internal val TabGlyphSearch: DrawScope.(Color) -> Unit = { c ->
    val w = size.width
    drawCircle(c, w * 0.3f, Offset(w * 0.42f, w * 0.42f), style = thinStroke())
    thin(c, Offset(w * 0.64f, w * 0.64f), Offset(w * 0.9f, w * 0.9f))
}

/** A fingertip with a swipe trail: gestures. */
internal val TabGlyphGestures: DrawScope.(Color) -> Unit = { c ->
    val w = size.width
    drawCircle(c, w * 0.14f, Offset(w * 0.5f, w * 0.78f))
    thin(c, Offset(w * 0.5f, w * 0.56f), Offset(w * 0.5f, w * 0.12f))
    thin(c, Offset(w * 0.3f, w * 0.3f), Offset(w * 0.5f, w * 0.1f))
    thin(c, Offset(w * 0.7f, w * 0.3f), Offset(w * 0.5f, w * 0.1f))
}

/** A small box with a lid: extras (backup and more). */
internal val TabGlyphExtras: DrawScope.(Color) -> Unit = { c ->
    val w = size.width
    drawRoundRect(c, Offset(w * 0.08f, w * 0.18f), androidx.compose.ui.geometry.Size(w * 0.84f, w * 0.22f), CornerRadius(w * 0.06f), style = thinStroke())
    drawRoundRect(c, Offset(w * 0.16f, w * 0.4f), androidx.compose.ui.geometry.Size(w * 0.68f, w * 0.5f), CornerRadius(w * 0.06f), style = thinStroke())
    thin(c, Offset(w * 0.38f, w * 0.58f), Offset(w * 0.62f, w * 0.58f))
}
