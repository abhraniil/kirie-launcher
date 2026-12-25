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
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.accentColor

/*
 * The settings screen's glass. Three layers: a backdrop of soft light in the wallpaper's colour,
 * frosted cards on it (the settings themselves: translucent, never blurred, so text stays clear),
 * and real glass only for what floats over scrolling content, the bar at the bottom.
 */

/**
 * Soft lights in the wallpaper's colour behind the settings. The white and black themes stay
 * plain ([colourful] false).
 */
@Composable
internal fun Modifier.settingsBackdrop(colourful: Boolean): Modifier {
    val colors = KirieTheme.colors
    if (!colourful) return background(colors.ground)
    val context = LocalContext.current
    val base = accentColor(context, Accent.WALLPAPER, colors.dark)
    val lights = remember(base, colors.dark) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(base.toArgb(), hsl)
        // A grey wallpaper keeps a grey backdrop.
        val strength = (hsl[1] / 0.45f).coerceIn(0f, 1f)
        // Light enough (or dark enough) everywhere for the muted text that sits right on it.
        fun light(turn: Float) = Color(
            ColorUtils.HSLToColor(floatArrayOf((hsl[0] + turn + 360f) % 360f, (if (colors.dark) 0.50f else 0.75f) * strength, if (colors.dark) 0.19f else 0.885f)),
        )
        listOf(light(0f), light(-38f), light(46f))
    }
    val ground = colors.ground
    return drawWithCache {
        fun glow(c: Color, x: Float, y: Float, r: Float) =
            Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), Offset(size.width * x, size.height * y), size.maxDimension * r)
        val glows = listOf(glow(lights[0], 0.05f, 0.04f, 0.50f), glow(lights[1], 1.0f, 0.42f, 0.46f), glow(lights[2], 0.1f, 0.95f, 0.52f))
        onDrawBehind {
            drawRect(ground)
            glows.forEach { drawRect(it) }
        }
    }
}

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
