package dev.kirie.launcher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.rememberGlidingHighlight
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.MidGrey
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/*
 * The controls. A switch for on and off, a slider for sizes and opacity, a stepper for small
 * whole numbers, segments for a few short choices, and swatches for colours and shapes. Longer lists
 * are in SettingsChoices.kt. Each writes its change straight away.
 */

/** A row that toggles wherever it is tapped. */
@Composable
internal fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var shown by rememberAtOnce(checked)
    SettingRow(
        label,
        description,
        Modifier.toggleable(value = shown, enabled = enabled, role = Role.Switch) { on ->
            haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            shown = on
            onChange(on)
        },
        icon = icon,
        enabled = enabled,
    ) { KirieSwitch(shown) }
}

/**
 * What a control shows: [value], and from a tap on what was tapped, as a setting is only heard back
 * once it is saved. A choice that doesn't come through (it needed a permission first) goes back.
 */
@Composable
private fun <T> rememberAtOnce(value: T): MutableState<T> {
    val shown = remember(value) { mutableStateOf(value) }
    LaunchedEffect(shown, shown.value) {
        if (shown.value != value) {
            delay(1_500)
            shown.value = value
        }
    }
    return shown
}

/**
 * The switch itself, only drawn: the row (or whatever is round it) takes the tap. Its thumb springs
 * across, drawn out while it is fast and squashed for a moment against the end where it lands.
 */
@Composable
internal fun KirieSwitch(checked: Boolean) {
    val colors = KirieTheme.colors
    val at = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) { at.animateTo(if (checked) 1f else 0f, spring(dampingRatio = 0.58f, stiffness = 650f)) }
    val on = colors.accent
    val off = colors.muted.copy(alpha = if (colors.dark) 0.45f else 0.75f)
    val thumbOn = if (colors.dark) Color(0xFF0E2A1A) else Color.White
    val thumbOff = if (colors.dark) colors.ink else Color.White
    Canvas(Modifier.size(52.dp, 32.dp)) {
        val part = at.value.coerceIn(0f, 1f)
        drawRoundRect(lerp(off, on, part), cornerRadius = CornerRadius(size.height / 2))
        val thumb = switchThumb(at.value, at.velocity)
        val width = thumb.width.dp.toPx()
        val height = thumb.height.dp.toPx()
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - thumb.right.dp.toPx() else thumb.left.dp.toPx()
        drawRoundRect(lerp(thumbOff, thumbOn, part), Offset(left, center.y - height / 2), Size(width, height), CornerRadius(minOf(width, height) / 2))
    }
}

/**
 * The thumb of a switch [at] of the way (0 off, 1 on, and past either on a spring) at [speed] (ways a
 * second), in dp from the start of its 52dp track. It keeps its area, so what it loses in width it
 * gains in height.
 */
internal fun switchThumb(at: Float, speed: Float): Rect {
    val long = 24f + 9f * (abs(speed) / 11f).coerceAtMost(1f)
    val middle = 16f + 20f * at
    // The track's ends don't give: past them the thumb is pressed together.
    val left = (middle - long / 2).coerceIn(4f, 30f)
    val right = (middle + long / 2).coerceIn(22f, 48f)
    val high = (24f * 24f / (right - left)).coerceIn(18f, 27f)
    return Rect(left, 16f - high / 2, right, 16f + high / 2)
}

/** − value + for small whole numbers. Hold a button to keep stepping. */
@Composable
internal fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onValue: (Int) -> Unit,
    description: String = "",
) {
    SettingRow(label, description) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(label, -1, value, range, onValue)
            StepperNumber(value, Modifier.widthIn(min = 36.dp))
            StepButton(label, 1, value, range, onValue)
        }
    }
}

/** The number of a stepper: it rolls up when it grows and down when it shrinks. */
@Composable
internal fun StepperNumber(value: Int, modifier: Modifier = Modifier) {
    val style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, textAlign = TextAlign.Center, color = KirieTheme.colors.ink)
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInVertically(KirieMotion.quick()) { dir * it / 2 } + fadeIn(KirieMotion.effects())) togetherWith
                (slideOutVertically(KirieMotion.quick()) { -dir * it / 2 } + fadeOut(KirieMotion.effects()))
        },
        contentAlignment = Alignment.Center,
        label = "stepper",
        modifier = modifier,
    ) { v -> Text("$v", style = style, modifier = modifier) }
}

/** One round button of a stepper; [direction] is 1 for more and -1 for less. */
@Composable
internal fun StepButton(label: String, direction: Int, value: Int, range: IntRange, onValue: (Int) -> Unit) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    val enabled = value + direction in range
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val canStep by rememberUpdatedState(enabled)
    val stepNow: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onValue(value + direction)
    }
    val step by rememberUpdatedState(stepNow)
    // Set once holding has started repeating, so letting go doesn't add one more step.
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(400)
        repeated = true
        while (canStep) {
            step()
            delay(110)
        }
    }
    val scale = animateFloatAsState(if (pressed && enabled) 0.86f else 1f, KirieMotion.quick(), label = "step")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clickable(enabled = enabled, role = Role.Button, interactionSource = press, indication = null) {
                if (!repeated) step()
                repeated = false
            }
            .semantics {
                contentDescription = if (direction > 0) "More, $label" else "Less, $label"
                stateDescription = "$value"
            }
            .alpha(if (enabled) 1f else 0.4f),
    ) {
        Box(
            Modifier
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .size(36.dp)
                .background(colors.well, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (direction > 0) Icons.Outlined.Add else Icons.Outlined.Remove, contentDescription = null, tint = colors.ink, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * A size or a strength: the label with its value, and a slider under them. It snaps to [step] and
 * writes each step as it is passed, so the preview follows the finger.
 */
@Composable
internal fun SliderRow(
    label: String,
    value: Int,
    range: IntRange,
    step: Int,
    unit: String,
    onValue: (Int) -> Unit,
    valueText: (Int) -> String = { "$it$unit" },
) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    var shown by remember { mutableIntStateOf(value) }
    var sliding by remember { mutableStateOf(false) }
    val latestOnValue by rememberUpdatedState(onValue)
    // The stored value comes back a moment after it is written. Following it only once the finger
    // has been off the slider for a little keeps the thumb from jumping back.
    LaunchedEffect(value, sliding) {
        if (!sliding && shown != value) {
            delay(250)
            shown = value
        }
    }
    BlockRow(label) {
        Row(Modifier.padding(top = 2.dp)) {
            Text(label, style = titleStyle(), modifier = Modifier.weight(1f).alignByBaseline())
            Text(valueText(shown), maxLines = 1, style = supportingStyle(), modifier = Modifier.alignByBaseline())
        }
        SliderLine(
            part = (shown - range.first) / (range.last - range.first).toFloat(),
            onPart = { part ->
                val next = (range.first + (part * (range.last - range.first) / step).roundToInt() * step).coerceIn(range)
                if (next != shown) {
                    shown = next
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    latestOnValue(next)
                }
            },
            onSliding = { sliding = it },
            modifier = Modifier
                .onKeyEvent { event ->
                    val by = when (event.key) { Key.DirectionRight, Key.DirectionUp -> step; Key.DirectionLeft, Key.DirectionDown -> -step; else -> 0 }
                    val next = (shown + by).coerceIn(range)
                    // At either end the key moves on to the next control.
                    if (by == 0 || next == shown) return@onKeyEvent false
                    if (event.type == KeyEventType.KeyDown) { shown = next; latestOnValue(next) }
                    true
                }
                .focusable()
                .semantics {
                    contentDescription = label
                    stateDescription = valueText(shown)
                    progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), range.first.toFloat()..range.last.toFloat(), (range.last - range.first) / step - 1)
                    setProgress { to ->
                        val next = (range.first + ((to - range.first) / step).roundToInt() * step).coerceIn(range)
                        (next != shown).also { if (it) { shown = next; latestOnValue(next) } }
                    }
                },
        )
    }
}

/**
 * The line of a slider, as wide as the text over it, with its thumb at [part] of it. The whole strip
 * takes the finger, right up to its ends: a tap or a drag brings the thumb to it, and a thumb that is
 * grabbed off its middle stays under the finger as it was. (Material's slider ignores a finger on the
 * outer half of a thumb that stands at an end.)
 */
@Composable
private fun SliderLine(part: Float, onPart: (Float) -> Unit, onSliding: (Boolean) -> Unit, modifier: Modifier) {
    val colors = KirieTheme.colors
    // From the start of the line, which is the right in right-to-left languages.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val now by rememberUpdatedState(part)
    val move by rememberUpdatedState(onPart)
    val slide by rememberUpdatedState(onSliding)
    val margin = with(LocalDensity.current) { 32.dp.toPx() }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            // Near the screen's edge a drag is for the slider, not for going back.
            // The page's margin counts too: a finger that aims for the end of the line often lands there.
            .systemGestureExclusion { line ->
                Rect(-margin, 0f, line.size.width + margin, line.size.height.toFloat())
            }
            .pointerInput(rtl) {
                val radius = SLIDER_THUMB.toPx() / 2
                fun partAt(x: Float): Float {
                    val along = ((x - radius) / (size.width - radius * 2)).coerceIn(0f, 1f)
                    return if (rtl) 1f - along else along
                }
                fun thumbAt(part: Float): Float {
                    val along = if (rtl) 1f - part else part
                    return radius + along * (size.width - radius * 2)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val off = (down.position.x - thumbAt(now)).takeIf { abs(it) <= radius * 1.6f } ?: 0f
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (drag != null) {
                        slide(true)
                        try {
                            move(partAt(drag.position.x - off))
                            horizontalDrag(drag.id) {
                                move(partAt(it.position.x - off))
                                it.consume()
                            }
                            // A quick finger goes on between the last move and letting go.
                            currentEvent.changes.firstOrNull { it.id == drag.id && it.changedToUp() }?.let { move(partAt(it.position.x - off)) }
                        } finally {
                            slide(false)
                        }
                    } else {
                        // Not a drag: a tap, or a page that scrolls, which takes the finger for itself.
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && up.changedToUp()) {
                            up.consume()
                            move(partAt(down.position.x))
                        }
                    }
                }
            },
    ) {
        val radius = SLIDER_THUMB.toPx() / 2
        val line = Size(size.width, 4.dp.toPx())
        val top = center.y - line.height / 2
        val round = CornerRadius(line.height / 2)
        val x = radius + (if (rtl) 1f - part else part) * (size.width - radius * 2)
        drawRoundRect(colors.muted.copy(alpha = 0.28f), Offset(0f, top), line, round)
        drawRoundRect(colors.accent, Offset(if (rtl) x else 0f, top), Size(if (rtl) size.width - x else x, line.height), round)
        // A white thumb, lifted off the line by a soft shade.
        drawCircle(Color.Black.copy(alpha = 0.07f), radius + 3.dp.toPx(), Offset(x, center.y + 1.dp.toPx()))
        drawCircle(Color.Black.copy(alpha = 0.10f), radius + 1.5.dp.toPx(), Offset(x, center.y + 0.5.dp.toPx()))
        drawCircle(Color.White, radius + 1.dp.toPx(), Offset(x, center.y))
    }
}

private val SLIDER_THUMB = 22.dp

/** A few short choices side by side, beside the label when they fit there, else under it; one tap picks. */
@Composable
internal fun <T> SegmentedRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    description: String = "",
    /** False where the topic's own row already says what this sets. The search shows the label anyway. */
    labelled: Boolean = true,
    /** The typeface a choice is written in, when the choice is a typeface. */
    font: (T) -> FontFamily = { Brand },
) {
    BlockRow(label, description) {
        if (!labelled && !inSearch()) {
            Segments(options, selected, name, onSelect, font)
            return@BlockRow
        }
        Layout(
            content = {
                RowText(label, description)
                Segments(options, selected, name, onSelect, font)
            },
        ) { (text, segments), constraints ->
            val width = constraints.maxWidth
            val gap = 16.dp.roundToPx()
            val beside = segments.maxIntrinsicWidth(Constraints.Infinity)
            if (text.maxIntrinsicWidth(Constraints.Infinity) + gap + beside <= width) {
                val t = text.measure(Constraints(maxWidth = width - gap - beside))
                val s = segments.measure(Constraints.fixedWidth(beside))
                val height = maxOf(t.height, s.height)
                layout(width, height) {
                    t.placeRelative(0, (height - t.height) / 2)
                    s.placeRelative(width - s.width, (height - s.height) / 2)
                }
            } else {
                val edge = 3.dp.roundToPx()
                val between = 6.dp.roundToPx()
                val t = text.measure(Constraints(maxWidth = width))
                val s = segments.measure(Constraints.fixedWidth(width))
                layout(width, t.height + between + s.height + edge * 2) {
                    t.placeRelative(0, edge)
                    s.placeRelative(0, edge + t.height + between)
                }
            }
        }
    }
}

/** Segments over every value of an enum. */
@Composable
internal inline fun <reified T : Enum<T>> EnumSegments(
    label: String,
    value: T,
    noinline name: (T) -> String,
    description: String = "",
    labelled: Boolean = true,
    noinline onValue: (T) -> Unit,
) {
    val options = remember { enumValues<T>().toList() }
    SegmentedRow(label, options, value, name, onValue, description, labelled)
}

/**
 * The segments on their well. Equal widths when every name fits, widths by name when only that
 * fits, and two rows when neither does (large text), so a name is never cut or wrapped. The
 * chosen one is marked by a pill that glides over from the last.
 */
@Composable
private fun <T> Segments(
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    font: (T) -> FontFamily,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    var shown by rememberAtOnce(selected)
    val index = options.indexOf(shown)
    // Written by the layout below, read by the pill.
    var cells by remember(options) { mutableStateOf(emptyList<Rect>()) }
    val pill = rememberGlidingHighlight(cells.getOrNull(index), options)
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(colors.well, cornerRadius = CornerRadius(22.dp.toPx()))
                val r = pill.now() ?: cells.getOrNull(index)
                if (r != null && index >= 0) {
                    val round = CornerRadius(19.dp.toPx())
                    drawRoundRect(Color.Black.copy(alpha = 0.10f), r.topLeft + Offset(0f, 1.5.dp.toPx()), r.size, round)
                    drawRoundRect(colors.card, r.topLeft, r.size, round)
                }
            }
            .padding(3.dp)
            .selectableGroup(),
        content = {
            options.forEach { option ->
                val isSelected = option == shown
                val textColor by animateColorAsState(if (isSelected) colors.ink else colors.muted, KirieMotion.effects(), label = "segment")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .widthIn(min = 44.dp)
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.RadioButton) {
                            if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            shown = option
                            onSelect(option)
                        }
                        .padding(horizontal = 6.dp),
                ) {
                    Text(
                        name(option),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = font(option), fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 14.sp, color = textColor),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        // Asked how wide it would like to be: even segments, each as wide as the longest name.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else (natural.maxOrNull() ?: 0) * natural.size
        val total = natural.sum()
        val count = measurables.size
        val rows = when {
            count == 0 -> emptyList<List<Int>>()
            total <= width -> listOf(natural)
            else -> natural.chunked((count + 1) / 2)
        }
        val widths = rows.flatMap { row ->
            val even = width / row.size
            // By name: the space left over is shared out equally.
            if (row.all { it <= even } || row.sum() > width) row.map { even } else row.map { it + (width - row.sum()) / row.size }
        }
        val height = measurables.maxOfOrNull { it.minIntrinsicHeight(Constraints.Infinity) } ?: 0
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(widths[i], height)) }
        layout(width, height * rows.size) {
            val inset = 3.dp.toPx()
            val placed = mutableListOf<Rect>()
            var i = 0
            rows.forEachIndexed { r, row ->
                var x = 0
                repeat(row.size) {
                    placeables[i].place(x, r * height)
                    placed += Rect(inset + x, inset + r * height, inset + x + widths[i], inset + (r + 1) * height)
                    x += widths[i]
                    i++
                }
            }
            if (cells != placed) cells = placed
        }
    }
}

/**
 * Picks by sight: drawn swatches (colours, shapes) with their names. The chosen one gets a check
 * mark in [checkColor].
 */
@Composable
internal fun <T> SwatchRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    checkColor: (T) -> Color,
    /** False where the topic's own row already says what this sets. The search shows the label anyway. */
    labelled: Boolean = true,
    /** Off for shapes, which show that they are chosen in their own fill. */
    ring: Boolean = true,
    mark: DrawScope.(option: T, isSelected: Boolean) -> Unit,
) {
    val colors = KirieTheme.colors
    // One row when they fit (seven do, unless the text is large), otherwise two even ones.
    val inOneRow = if (largeText()) 5 else 7
    val perRow = if (options.size <= inOneRow) options.size else (options.size + 1) / 2
    BlockRow(label) {
        val named = labelled || inSearch()
        if (named) RowText(label, "", Modifier.padding(top = 6.dp))
        // Without a name over them they need air to what comes before.
        Column(Modifier.padding(top = if (named) 2.dp else 10.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            options.chunked(perRow).forEach { row ->
                Row {
                    row.forEach { option ->
                        val isSelected = option == selected
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(KirieShapes.Inner)
                                .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                                .padding(vertical = 4.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Canvas(Modifier.size(34.dp)) {
                                    mark(option, isSelected)
                                    if (isSelected && ring) drawCircle(colors.accent, size.minDimension / 2 + 3.dp.toPx(), style = Stroke(2.dp.toPx()))
                                }
                                if (isSelected) Icon(Icons.Outlined.Check, contentDescription = null, tint = checkColor(option), modifier = Modifier.size(20.dp))
                            }
                            Text(
                                name(option),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = Brand,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = if (isSelected) colors.ink else colors.muted,
                                ),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A swatch filled with [fill]; a [rim] keeps one in the page's own colour apart from it. */
internal fun DrawScope.disc(fill: Brush, rim: Boolean = false) {
    drawCircle(fill)
    if (rim) drawCircle(MidGrey.copy(alpha = 0.4f), size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
}

/** The swatch of nothing at all: a dashed circle. */
internal fun DrawScope.emptyDisc() {
    val dash = size.minDimension * Math.PI.toFloat() / 24
    drawCircle(Color.Transparent)
    drawCircle(MidGrey, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))))
}

/** The swatch of frosted glass. */
internal val GlassDisc: Brush = Brush.linearGradient(listOf(Color(0xFFCFDCFA), Color(0xFF8EA9E6)))
