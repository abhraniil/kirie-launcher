package dev.kirie.launcher.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.roundToInt

private val BAR_HEIGHT = 64.dp
private val TITLE_HEIGHT = 68.dp

/** How small the title gets in the bar, against its full size. */
private const val SMALL_TITLE = 0.68f

/**
 * How far a header's big title has folded into the bar. Scrolling down folds it before the
 * content moves; scrolling back up opens it once the content is at its top. Attach [connection]
 * round the header and what scrolls.
 */
@Stable
internal class CollapsingTitle(private val range: Float) {
    /** From 0 (open) to -[range] (folded), in pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    val fraction: Float get() = -offset / range

    private fun moveBy(dy: Float): Float {
        val before = offset
        offset = (before + dy).coerceIn(-range, 0f)
        return offset - before
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y < 0f) Offset(0f, moveBy(available.y)) else Offset.Zero

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0f) Offset(0f, moveBy(available.y)) else Offset.Zero

        // Never left half folded: it settles to the nearer end.
        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (offset < 0f && offset > -range) {
                val end = if (fraction > 0.5f) -range else 0f
                AnimationState(offset).animateTo(end, spring(stiffness = 700f)) { offset = value.coerceIn(-range, 0f) }
            }
            return Velocity.Zero
        }
    }
}

@Composable
internal fun rememberCollapsingTitle(): CollapsingTitle {
    val density = LocalDensity.current
    return remember(density) { CollapsingTitle(with(density) { TITLE_HEIGHT.toPx() }) }
}

/** A back arrow and actions in a bar, with the big title under it, folding into it on scroll. */
@Composable
internal fun SettingsHeader(
    title: String,
    state: CollapsingTitle,
    backLabel: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    val colors = KirieTheme.colors
    val density = LocalDensity.current
    // Already big, so it follows the text size only part of the way and stays on one line.
    val titleSize = with(density) { (30.dp * density.fontScale.coerceAtMost(1.15f)).toSp() }
    Box(
        Modifier
            .fillMaxWidth()
            // Folding only changes layout and drawing, never composition.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height + state.offset.roundToInt()) { placeable.place(0, 0) }
            }
            .height(BAR_HEIGHT + TITLE_HEIGHT),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(BAR_HEIGHT).padding(horizontal = 8.dp),
        ) {
            BackButton(backLabel, onBack)
            Spacer(Modifier.weight(1f))
            actions()
        }
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = titleSize, letterSpacing = (-0.5).sp, color = colors.ink),
            modifier = Modifier
                .padding(start = 20.dp, end = 20.dp, top = BAR_HEIGHT + 10.dp)
                .graphicsLayer {
                    val f = state.fraction
                    val scale = 1f + (SMALL_TITLE - 1f) * f
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    // From its own place to the middle of the bar, beside the arrow.
                    translationX = f * 40.dp.toPx()
                    translationY = f * ((BAR_HEIGHT.toPx() - size.height * SMALL_TITLE) / 2 - (BAR_HEIGHT + 10.dp).toPx())
                }
                .semantics { heading() },
        )
    }
}

@Composable
internal fun BackButton(label: String, onClick: () -> Unit) {
    IconButton(onClick) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = label, tint = KirieTheme.colors.ink, modifier = Modifier.size(24.dp))
    }
}

/** One tab: its name and icon. */
internal class TabLabel(val name: String, val icon: ImageVector)

/** The tabs on one tonal bar; a soft pill springs to the chosen one. */
@Composable
internal fun TabBar(tabs: List<TabLabel>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    val pill = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { pill.animateTo(selected.toFloat(), KirieMotion.spatial()) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(KirieShapes.Card)
            .background(colors.card)
            .padding(4.dp)
            .drawBehind {
                val cell = size.width / tabs.size
                drawRoundRect(colors.chosen, Offset(pill.value * cell, 0f), Size(cell, size.height), CornerRadius(20.dp.toPx()))
            }
            .selectableGroup(),
    ) {
        tabs.forEachIndexed { i, tab ->
            val isSelected = i == selected
            val tint by animateColorAsState(if (isSelected) colors.onAccentSoft else colors.muted, KirieMotion.effects(), label = "tab")
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(KirieShapes.Inner)
                    .selectable(selected = isSelected, role = Role.Tab) {
                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(i)
                    }
                    .padding(vertical = 6.dp),
            ) {
                Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Text(
                    tab.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp, color = tint),
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}
