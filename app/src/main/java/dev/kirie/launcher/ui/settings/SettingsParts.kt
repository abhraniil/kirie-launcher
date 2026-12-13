package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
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

private val TileShape = RoundedCornerShape(14.dp)

/** A paper tile: a lighter card with a hairline edge and a hard offset "cut-out" shadow. */
private fun Modifier.paperTile(colors: KirieColors, shadow: Dp = 3.dp): Modifier =
    drawBehind {
        val s = shadow.toPx()
        translate(s, s) {
            drawRoundRect(colors.back, cornerRadius = CornerRadius(14.dp.toPx()))
        }
    }
        .clip(TileShape)
        .background(colors.card)
        .border(1.dp, colors.line, TileShape)

/** The vermilion 切 seal in the header. */
@Composable
internal fun Seal() {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.accent),
        contentAlignment = Alignment.Center,
    ) {
        Text("切", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.onAccent))
    }
}

@Composable
internal fun TextAction(label: String, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.6.sp, color = colors.ink))
    }
}

/**
 * Paper tabs in a recessed well, three to a row (later tabs wrap onto a row below);
 * the selected one is lifted out of it.
 */
@Composable
internal fun TabSwitch(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<DrawScope.(Color) -> Unit> = emptyList(),
) {
    val colors = KirieTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(colors.well)
            .padding(4.dp),
    ) {
        tabs.chunked(3).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { j, name ->
                    val i = rowIndex * 3 + j
                    val isSelected = i == selected
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .drawBehind {
                                            val s = 2.dp.toPx()
                                            translate(s, s) { drawRoundRect(colors.back, cornerRadius = CornerRadius(10.dp.toPx())) }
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
                        val tint = if (isSelected) colors.accent else colors.muted
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                            icons.getOrNull(i)?.let { glyph ->
                                Canvas(Modifier.size(13.dp)) { glyph(tint) }
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = Gothic,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (isSelected) colors.ink else colors.muted,
                                ),
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A numbered section heading (一, 二, …). Every section but the first has a hairline above it. */
@Composable
internal fun Section(numeral: String, title: String, first: Boolean = false) {
    val colors = KirieTheme.colors
    Column(Modifier.padding(top = 24.dp)) {
        if (!first) HorizontalDivider(thickness = 1.dp, color = colors.line, modifier = Modifier.padding(bottom = 14.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(numeral, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.accent))
            Text(title, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, color = colors.ink))
        }
    }
}

/** − value + in one tile. Each tap saves straight away. */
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
            TileLabel(label)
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

/** A tile that steps through an enum's values on each tap. */
@Composable
internal fun <T : Enum<T>> CycleTile(label: String, value: T, name: (T) -> String, onValue: (T) -> Unit) {
    val options: Array<T> = value.declaringJavaClass.enumConstants
    ValueTile(label, name(value)) {
        if (options.isNotEmpty()) onValue(options[(value.ordinal + 1) % options.size])
    }
}

/** A tile showing [value] in Mincho over its [label]; tapping it moves to the next choice. */
@Composable
internal fun ValueTile(label: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .paperTile(colors)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Change $label", onClick = onClick)
            .heightIn(min = 60.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f, fill = false)) {
            Text(
                value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp, color = colors.ink),
            )
            TileLabel(label)
        }
        Spacer(Modifier.width(10.dp))
        Canvas(Modifier.size(14.dp)) { drawUpDown(colors.accent) }
    }
}

/** A short muted note between rows. */
@Composable
internal fun NoteText(text: String) {
    Text(
        text,
        style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, lineHeight = 18.sp, color = KirieTheme.colors.muted),
        modifier = Modifier.padding(top = 10.dp),
    )
}

/**
 * A row of small outlines, one per choice, inside a paper tile; the chosen one is filled
 * in vermilion. Used for icon shapes.
 */
@Composable
internal fun <T> GlyphPicker(
    options: List<T>,
    selected: T,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    glyph: DrawScope.(T, Boolean, KirieColors) -> Unit,
) {
    val colors = KirieTheme.colors
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .padding(top = 16.dp, end = 3.dp, bottom = 3.dp)
            .fillMaxWidth()
            .paperTile(colors)
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(vertical = 6.dp),
            ) {
                Canvas(Modifier.size(26.dp)) { glyph(option, isSelected, colors) }
                Text(
                    name(option),
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 10.5.sp,
                        color = if (isSelected) colors.accent else colors.muted,
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TileLabel(text: String) {
    Text(
        text,
        maxLines = 1,
        style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, letterSpacing = 0.4.sp, color = KirieTheme.colors.muted),
    )
}

@Composable
internal fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    ) {
        RowText(label, description, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        // The paper switch: a square-cornered track with a seal-like thumb.
        val trackShape = RoundedCornerShape(10.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start,
            modifier = Modifier
                .width(52.dp)
                .height(32.dp)
                .clip(trackShape)
                .then(
                    if (checked) Modifier.background(colors.accent)
                    else Modifier.border(1.5.dp, colors.muted, trackShape),
                )
                .padding(horizontal = 5.dp),
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (checked) colors.sheet else colors.muted),
            )
        }
    }
}

/** A list row whose value (in vermilion) steps through an enum on each tap. */
@Composable
internal fun <T : Enum<T>> CycleRow(label: String, description: String, value: T, name: (T) -> String, onValue: (T) -> Unit) {
    val colors = KirieTheme.colors
    val options: Array<T> = value.declaringJavaClass.enumConstants
    ListRow(label, description, onClickLabel = "Change $label", onClick = {
        if (options.isNotEmpty()) onValue(options[(value.ordinal + 1) % options.size])
    }) {
        Text(name(value), style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.accent))
        Spacer(Modifier.width(6.dp))
        Canvas(Modifier.size(14.dp)) { drawUpDown(colors.accent) }
    }
}

/** A row that opens something outside Kirie (a system screen). */
@Composable
internal fun LinkRow(label: String, description: String, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    ListRow(label, description, onClickLabel = "Open", onClick = onClick) {
        Canvas(Modifier.size(14.dp)) { drawExternal(colors.muted) }
    }
}

/** A row that opens something inside Kirie, or runs an action, marked with a small chevron. */
@Composable
internal fun ActionRow(label: String, description: String, onClick: () -> Unit, danger: Boolean = false) {
    val colors = KirieTheme.colors
    ListRow(label, description, onClickLabel = label, onClick = onClick, labelColor = if (danger) colors.accent else null) {
        Canvas(Modifier.size(14.dp)) { drawChevron(colors.muted) }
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
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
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
                    Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onConfirm).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(confirm, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.accent))
                    }
                }
            }
        }
    }
}

@Composable
private fun ListRow(
    label: String,
    description: String,
    onClickLabel: String,
    onClick: () -> Unit,
    labelColor: Color? = null,
    trailing: @Composable () -> Unit,
) {
    val colors = KirieTheme.colors
    Column(Modifier.padding(top = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(vertical = 6.dp),
        ) {
            RowText(label, description, Modifier.weight(1f), labelColor)
            Spacer(Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.lineSoft)
    }
}

@Composable
private fun RowText(label: String, description: String, modifier: Modifier, labelColor: Color? = null) {
    val colors = KirieTheme.colors
    Column(modifier) {
        Text(label, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = labelColor ?: colors.ink))
        Text(
            description,
            style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, color = colors.muted),
            modifier = Modifier.padding(top = 2.dp),
        )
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

/** Two small chevrons, up and down: "tap to change". */
private fun DrawScope.drawUpDown(color: Color) {
    val w = size.width; val h = size.height
    stroke(color, Offset(w * 0.28f, h * 0.4f), Offset(w * 0.5f, h * 0.18f))
    stroke(color, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.72f, h * 0.4f))
    stroke(color, Offset(w * 0.28f, h * 0.6f), Offset(w * 0.5f, h * 0.82f))
    stroke(color, Offset(w * 0.5f, h * 0.82f), Offset(w * 0.72f, h * 0.6f))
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
