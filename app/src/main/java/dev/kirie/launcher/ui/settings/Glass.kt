package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.KirieTheme

/*
 * The settings screen's glass: only for what floats over scrolling content, the bar at the bottom.
 */

/** What a [glass] pane sees through itself: the content drawn by [glassSource]. */
@Stable
internal class GlassSource(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

@Composable
internal fun rememberGlassSource(): GlassSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassSource(layer) }
}

/** Content that glass above it blurs. It needs a background of its own, or the blur has holes. */
internal fun Modifier.glassSource(source: GlassSource): Modifier = this
    .onGloballyPositioned { source.origin = it.positionInRoot() }
    .drawWithContent {
        source.layer.record { this@drawWithContent.drawContent() }
        drawLayer(source.layer)
    }

/**
 * A pane of glass over [source]: what is under it shows blurred through a tint, with a thin rim of
 * light. Android can't blur inside a window before 12, so there the tint is nearly solid.
 */
@Composable
internal fun Modifier.glass(source: GlassSource, shape: Shape): Modifier {
    val colors = KirieTheme.colors
    val blurs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val pane = rememberGraphicsLayer()
    var at by remember { mutableStateOf(Offset.Zero) }
    val tint = colors.sheet.copy(alpha = if (!blurs) 0.96f else if (colors.dark) 0.62f else 0.58f)
    val rim = if (colors.dark) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)))
    else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.Black.copy(alpha = 0.10f)))
    return this
        .onGloballyPositioned { at = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            if (blurs) {
                val shift = source.origin - at
                val radius = 22.dp.toPx()
                pane.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                pane.record { translate(shift.x, shift.y) { drawLayer(source.layer) } }
                drawLayer(pane)
            }
            drawRect(tint)
        }
        .border(1.dp, rim, shape)
}
