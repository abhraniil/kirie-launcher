package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** How far a job is that a button started. */
enum class Work { IDLE, WORKING, DONE }

/** The least time a job shows for: a ring that only flashes by looks like a fault. */
const val WORK_SHOWS_MILLIS = 650L

/**
 * The filled pill of settings for something that takes a moment. While it works it draws in to a
 * circle with a ring going round, then it opens again with a tick and [doneLabel]; without one it
 * stays a circle with the tick. It keeps its place and its size, so nothing round it moves.
 */
@Composable
internal fun WorkButton(label: String, work: Work, onClick: () -> Unit, modifier: Modifier = Modifier, doneLabel: String? = null) {
    val colors = KirieTheme.colors
    val small = work == Work.WORKING || (work == Work.DONE && doneLabel == null)
    // Read while drawing only.
    val drawnIn = animateFloatAsState(if (small) 1f else 0f, KirieMotion.spatial(), label = "work")
    val labelShown = animateFloatAsState(if (work == Work.IDLE) 1f else 0f, KirieMotion.effects(), label = "work-label")
    val ringShown = animateFloatAsState(if (work == Work.WORKING) 1f else 0f, KirieMotion.effects(), label = "work-ring")
    val tickShown = animateFloatAsState(if (work == Work.DONE) 1f else 0f, KirieMotion.spatial(), label = "work-tick")
    // Each stays until it has faded, so the button is never blank between two of them.
    val ringThere by remember { derivedStateOf { ringShown.value > 0.01f } }
    val tickThere by remember { derivedStateOf { tickShown.value > 0.01f } }
    val style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onAccent)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(KirieShapes.Pill)
            .drawBehind {
                val width = size.width + (minOf(size.height, size.width) - size.width) * drawnIn.value.coerceIn(0f, 1f)
                drawRoundRect(colors.accent, Offset((size.width - width) / 2, 0f), Size(width, size.height), CornerRadius(size.height / 2))
            }
            .clickable(enabled = work == Work.IDLE, role = Role.Button, onClick = onClick)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                if (work != Work.IDLE) stateDescription = if (work == Work.WORKING) "Working" else doneLabel ?: "Done"
            }
            .padding(horizontal = 22.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, maxLines = 1, style = style, modifier = Modifier.graphicsLayer { alpha = labelShown.value })
        if (ringThere) {
            val turn by rememberInfiniteTransition(label = "work").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "turn")
            Canvas(Modifier.size(22.dp).graphicsLayer { alpha = ringShown.value; rotationZ = turn }) {
                val line = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(colors.onAccent.copy(alpha = 0.25f), style = Stroke(2.5.dp.toPx()))
                drawArc(colors.onAccent, -90f, 100f, useCenter = false, style = line)
            }
        }
        if (tickThere) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    alpha = tickShown.value.coerceIn(0f, 1f)
                    val scale = 0.6f + 0.4f * tickShown.value
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(22.dp))
                if (doneLabel != null) Text(doneLabel, maxLines = 1, style = style)
            }
        }
    }
}
