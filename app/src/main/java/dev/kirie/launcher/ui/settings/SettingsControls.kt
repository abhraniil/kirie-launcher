package dev.kirie.launcher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieColors
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/*
 * The controls. A switch for on and off, a slider for sizes and opacity, a stepper for small
 * whole numbers, segments for a few short choices, a picker for longer lists, and swatches for
 * colours and shapes. Each writes its change straight away.
 */

/** What marks the chosen segment: the soft accent with a little more colour, so it shows on a well. */
internal val KirieColors.chosen: Color get() = lerp(accentSoft, accent, 0.2f)

/** A row whose whole tile toggles. */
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
    SettingRow(
        label,
        description,
        Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch) { on ->
            haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChange(on)
        },
        icon = icon,
        enabled = enabled,
    ) { KirieSwitch(checked) }
}

/** The switch itself, only drawn: the row (or whatever is round it) takes the tap. */
@Composable
internal fun KirieSwitch(checked: Boolean) {
    val colors = KirieTheme.colors
    Switch(
        checked = checked,
        onCheckedChange = null,
        thumbContent = if (checked) {
            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onAccent,
            checkedTrackColor = colors.accent,
            checkedIconColor = colors.accent,
            uncheckedThumbColor = colors.muted,
            uncheckedTrackColor = colors.well,
            uncheckedBorderColor = colors.muted,
        ),
    )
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

/** Two steppers that belong together, side by side on one tile. */
@Composable
internal fun StepperPairRow(
    first: String, firstValue: Int, firstRange: IntRange, onFirst: (Int) -> Unit,
    second: String, secondValue: Int, secondRange: IntRange, onSecond: (Int) -> Unit,
) {
    Row(
        Modifier.background(KirieTheme.colors.card).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        HalfStepper(first, firstValue, firstRange, onFirst, Modifier.weight(1f))
        HalfStepper(second, secondValue, secondRange, onSecond, Modifier.weight(1f))
    }
}

/** The name over its − value + buttons. */
@Composable
private fun HalfStepper(label: String, value: Int, range: IntRange, onValue: (Int) -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = titleStyle())
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(label, -1, value, range, onValue)
            StepperNumber(value, Modifier.weight(1f))
            StepButton(label, 1, value, range, onValue)
        }
    }
}

/** The number of a stepper: it rolls up when it grows and down when it shrinks. */
@Composable
internal fun StepperNumber(value: Int, modifier: Modifier = Modifier) {
    val style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, textAlign = TextAlign.Center, color = KirieTheme.colors.ink)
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
            .size(48.dp)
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
                .size(40.dp)
                .background(colors.accentSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (direction > 0) Icons.Rounded.Add else Icons.Rounded.Remove, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * A size or a strength on one line: the label, a slider and its value. It snaps to [step] and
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
    // The stored value comes back a moment after it is written. Following it only once the finger
    // has been off the slider for a little keeps the thumb from jumping back.
    LaunchedEffect(value, sliding) {
        if (!sliding && shown != value) {
            delay(250)
            shown = value
        }
    }
    BlockRow(label) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = titleStyle(), modifier = Modifier.widthIn(min = 76.dp).padding(end = 12.dp))
            Slider(
                value = shown.toFloat(),
                onValueChange = { raw ->
                    sliding = true
                    val next = (range.first + ((raw - range.first) / step).roundToInt() * step).coerceIn(range)
                    if (next != shown) {
                        shown = next
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        onValue(next)
                    }
                },
                onValueChangeFinished = { sliding = false },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = (range.last - range.first) / step - 1,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.well,
                    // The value is written out, so the track stays clean.
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = label
                        stateDescription = valueText(shown)
                    },
            )
            Text(
                valueText(shown),
                textAlign = TextAlign.End,
                maxLines = 1,
                style = titleStyle().copy(color = colors.accent, fontWeight = FontWeight.SemiBold),
                // Wide enough for the longest value, so the slider keeps its length.
                modifier = Modifier.widthIn(min = 60.dp).padding(start = 8.dp),
            )
        }
    }
}

/** A few short choices side by side, beside the label when they fit there, else under it; one tap picks. */
@Composable
internal fun <T> SegmentedRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    description: String = "",
    /** The typeface a choice is written in, when the choice is a typeface. */
    font: (T) -> FontFamily = { Brand },
) {
    BlockRow(label, description) {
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
                val edge = 6.dp.roundToPx()
                val between = 8.dp.roundToPx()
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
    noinline onValue: (T) -> Unit,
) {
    val options = remember { enumValues<T>().toList() }
    SegmentedRow(label, options, value, name, onValue, description)
}

/**
 * The segments on their well. Equal widths when every name fits, widths by name when only that
 * fits, and two rows when neither does (large text), so a name is never cut or wrapped. The
 * chosen one is marked by a pill that springs over from the last.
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
    val index = options.indexOf(selected)
    // Written by the layout below, read by the pill.
    var cells by remember(options) { mutableStateOf(emptyList<Rect>()) }
    val pill = remember(options) { Animatable(Rect.Zero, Rect.VectorConverter) }
    val target = cells.getOrNull(index)
    LaunchedEffect(pill, target) {
        if (target == null) return@LaunchedEffect
        if (pill.value == Rect.Zero) pill.snapTo(target) else pill.animateTo(target, KirieMotion.quick())
    }
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRoundRect(colors.well, cornerRadius = CornerRadius(24.dp.toPx()))
                val r = if (pill.value == Rect.Zero) cells.getOrNull(index) else pill.value
                if (r != null && index >= 0) drawRoundRect(colors.chosen, r.topLeft, r.size, CornerRadius(20.dp.toPx()))
            }
            .padding(4.dp)
            .selectableGroup(),
        content = {
            options.forEach { option ->
                val isSelected = option == selected
                val textColor by animateColorAsState(if (isSelected) colors.onAccentSoft else colors.muted, KirieMotion.effects(), label = "segment")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .widthIn(min = 44.dp)
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.RadioButton) {
                            if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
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
            val inset = 4.dp.toPx()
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

/** For longer lists: the current value beside the label; tapping opens the choices. */
@Composable
internal fun <T> PickerRow(
    label: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    description: String = "",
    enabled: Boolean = true,
    icon: ImageVector? = null,
    /** An icon for each choice in the list. */
    optionIcon: ((T) -> ImageVector)? = null,
    /** A supporting line for each choice in the list. */
    optionNote: (T) -> String = { "" },
) {
    var choosing by rememberSaveable(label) { mutableStateOf(false) }
    SettingRow(
        label,
        description,
        Modifier.clickable(enabled = enabled, role = Role.DropdownList, onClickLabel = "Change") { choosing = true },
        icon = icon,
        enabled = enabled,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name(selected),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                style = supportingStyle().copy(color = KirieTheme.colors.accent, fontWeight = FontWeight.Medium),
                modifier = Modifier.widthIn(max = 150.dp),
            )
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = KirieTheme.colors.muted, modifier = Modifier.padding(start = 4.dp).size(22.dp))
        }
    }
    if (choosing) {
        ChoiceDialog(label, options, selected, name, optionIcon, optionNote, onSelect = { onSelect(it); choosing = false }, onDismiss = { choosing = false })
    }
}

/** One choice from a list, as large rows; the current one is tonal with a check mark. */
@Composable
internal fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    name: (T) -> String,
    icon: ((T) -> ImageVector)?,
    note: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    SheetDialog(title, onDismiss = onDismiss) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .selectableGroup(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) colors.accentSoft else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    val tint = if (isSelected) colors.onAccentSoft else colors.ink
                    if (icon != null) {
                        Icon(icon(option), contentDescription = null, tint = if (isSelected) tint else colors.muted, modifier = Modifier.padding(end = 16.dp).size(24.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name(option), style = titleStyle().copy(color = tint))
                        val line = note(option)
                        if (line.isNotEmpty()) Text(line, style = supportingStyle())
                    }
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = tint, modifier = Modifier.padding(start = 12.dp).size(22.dp))
                }
            }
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
    mark: DrawScope.(option: T, isSelected: Boolean) -> Unit,
) {
    val colors = KirieTheme.colors
    // One row when they fit (six do, unless the text is large), otherwise two even ones.
    val inOneRow = if (LocalDensity.current.fontScale <= 1.15f) 6 else 5
    val perRow = if (options.size <= inOneRow) options.size else (options.size + 1) / 2
    BlockRow(label) {
        RowText(label, "", Modifier.padding(top = 6.dp))
        Column(Modifier.padding(top = 4.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                                .padding(vertical = 6.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Canvas(Modifier.size(38.dp)) { mark(option, isSelected) }
                                if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = checkColor(option), modifier = Modifier.size(22.dp))
                            }
                            Text(
                                name(option),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = Brand,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = if (isSelected) colors.ink else colors.muted,
                                ),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
