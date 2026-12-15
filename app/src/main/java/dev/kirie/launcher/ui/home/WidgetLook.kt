package dev.kirie.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import dev.kirie.launcher.ui.theme.KirieTheme

/*
 * The look every Kirie widget shares, in the spirit of Android 16's Material widgets:
 * a soft tonal surface tinted from the accent colour (light or dark with the system), no
 * outline, big rounded corners that turn into a pill on short widgets, and colours taken
 * from the same tonal family so numbers and rings sit on the card instead of fighting it.
 */

/** Colours for one widget surface. [strong] is the accent tuned to read on [fill]. */
@Immutable
internal data class WidgetLook(
    val fill: Brush,
    val bright: Color,
    val dim: Color,
    val faint: Color,
    val strong: Color,
    val onStrong: Color,
    /** A soft accent tone for chips and faces inside the card. */
    val soft: Color,
    val dark: Boolean,
)

internal val LocalWidgetLook = staticCompositionLocalOf<WidgetLook?> { null }

/** The tonal look from the current accent and light/dark mode, unless a widget set its own. */
@Composable
internal fun widgetLook(): WidgetLook {
    LocalWidgetLook.current?.let { return it }
    val colors = KirieTheme.colors
    val dark = colors.sheet.luminance() < 0.5f
    return remember(colors.accent, dark) { tonalLook(colors.accent, dark) }
}

/** Material-style tones of [accent]'s hue: a pale (or deep) container and readable text on it. */
internal fun tonalLook(accent: Color, dark: Boolean): WidgetLook {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    val hue = hsl[0]
    // Greys (sat near 0) stay grey instead of picking up a random hue.
    val sat = hsl[1]
    fun tone(s: Float, l: Float, alpha: Float = 1f) =
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, (s * sat / 0.6f).coerceIn(0f, s), l))).copy(alpha = alpha)
    return if (dark) {
        WidgetLook(
            fill = SolidColor(tone(0.22f, 0.13f)),
            bright = tone(0.30f, 0.93f),
            dim = tone(0.16f, 0.72f),
            faint = tone(0.28f, 0.26f),
            strong = tone(0.75f, 0.78f),
            onStrong = tone(0.55f, 0.14f),
            soft = tone(0.30f, 0.22f),
            dark = true,
        )
    } else {
        WidgetLook(
            fill = SolidColor(tone(0.55f, 0.93f)),
            bright = tone(0.35f, 0.12f),
            dim = tone(0.18f, 0.38f),
            faint = tone(0.40f, 0.84f),
            strong = tone(0.62f, 0.40f),
            onStrong = Color.White,
            soft = tone(0.60f, 0.86f),
            dark = false,
        )
    }
}

/**
 * Rounded corners of [max], or a full pill when the card is at least [pillRatio] times as
 * wide as it is tall (one-row widgets such as Battery and Next alarm).
 */
internal class WidgetShape(private val max: Dp = 32.dp, private val pillRatio: Float = 1.7f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val pill = size.width >= size.height * pillRatio
        val r = if (pill) size.minDimension / 2f else minOf(with(density) { max.toPx() }, size.minDimension / 2f)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r)))
    }
}

/** How tall a pill widget gets, however tall its row of cells is. */
internal val PillHeight = 76.dp

/** The card every Kirie widget sits on. [look] lets a widget (weather) bring its own colours. */
@Composable
internal fun Glass(
    modifier: Modifier = Modifier.fillMaxSize().padding(6.dp),
    round: Boolean = false,
    /** Keep the card square, centred in its cells, so a tall 2 × 2 spot doesn't stretch it. */
    square: Boolean = round,
    /** A one-row pill: at most [PillHeight] tall, centred in its cells, with fully round ends. */
    pill: Boolean = false,
    look: WidgetLook = widgetLook(),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape: Shape = if (round || pill) CircleShape else remember { WidgetShape() }
    CompositionLocalProvider(LocalWidgetLook provides look) {
        val box = if (pill) {
            modifier.wrapContentHeight(Alignment.CenterVertically).heightIn(max = PillHeight)
        } else if (square) {
            Modifier.wrapContentSize(Alignment.Center).aspectRatio(1f, matchHeightConstraintsFirst = true).let { sq -> modifier.then(sq) }
        } else modifier
        Box(
            box
                .clip(shape)
                .background(look.fill),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
