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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.graphics.ColorUtils
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.ui.theme.Brand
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
    /** A fuller accent tone for big shapes: a clock face, how full the battery is. [bright] reads on it. */
    val container: Color,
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
    // Greens and yellows look much brighter than blues of the same lightness: darken until text reads.
    fun readable(s: Float, l: Float, on: Color): Color {
        var light = l
        var color = tone(s, light)
        while (light > 0.08f && ColorUtils.calculateContrast(color.toArgb(), on.toArgb()) < 4.6) {
            light -= 0.02f
            color = tone(s, light)
        }
        return color
    }
    return if (dark) {
        WidgetLook(
            fill = SolidColor(tone(0.22f, 0.13f)),
            bright = tone(0.30f, 0.93f),
            dim = tone(0.16f, 0.72f),
            faint = tone(0.28f, 0.26f),
            strong = tone(0.75f, 0.78f),
            onStrong = tone(0.55f, 0.14f),
            soft = tone(0.30f, 0.22f),
            container = tone(0.42f, 0.31f),
            dark = true,
        )
    } else {
        val soft = tone(0.60f, 0.86f)
        WidgetLook(
            fill = SolidColor(tone(0.55f, 0.93f)),
            bright = tone(0.35f, 0.12f),
            dim = readable(0.18f, 0.38f, soft),
            faint = tone(0.40f, 0.84f),
            strong = readable(0.62f, 0.40f, soft),
            onStrong = Color.White,
            soft = soft,
            container = tone(0.62f, 0.76f),
            dark = false,
        )
    }
}

/** The same family turned inside out: a card in the solid accent, for the one widget that should stand out. */
internal fun WidgetLook.onAccent(): WidgetLook = copy(
    fill = SolidColor(strong),
    bright = onStrong,
    dim = onStrong.copy(alpha = 0.86f),
    faint = onStrong.copy(alpha = 0.24f),
    strong = onStrong,
    onStrong = strong,
    soft = onStrong.copy(alpha = 0.16f),
    container = onStrong.copy(alpha = 0.3f),
)

/** For a battery that is nearly empty: Material's error red, light or dark. */
internal val WidgetLook.warning: Color get() = if (dark) Color(0xFFF2B8B5) else Color(0xFFB3261E)

/** Widget text: Figtree, tight when it is big and bold, digits that don't jump about as they change. */
internal fun widgetText(size: TextUnit, color: Color, weight: FontWeight = FontWeight.Medium, line: Float = 1.2f) = TextStyle(
    fontFamily = Brand,
    fontWeight = weight,
    fontSize = size,
    lineHeight = size * line,
    letterSpacing = if (weight == FontWeight.Bold) (-0.02).em else TextUnit.Unspecified,
    color = color,
    fontFeatureSettings = "tnum",
)

/** A big number's size: a share of the card, whatever the phone's font size, or it wouldn't fit. */
@Composable
internal fun Dp.numeral(): TextUnit = with(LocalDensity.current) { this@numeral.toSp() }

/** Whether cards are a tablet's; null to go by the screen. The gallery's previews are always a phone's. */
internal val LocalLargeCards = staticCompositionLocalOf<Boolean?> { null }

/** Small text's size: follows the phone's font size as far as a card has room for, and larger on a tablet's larger cards. */
@Composable
internal fun Dp.caption(): TextUnit {
    val large = if (LocalLargeCards.current ?: (LocalConfiguration.current.smallestScreenWidthDp >= 600)) 1.2f else 1f
    return with(LocalDensity.current) { (this@caption * fontScale.coerceIn(0.9f, 1.2f) * large).toSp() }
}

/**
 * Rounded corners of [max], or a full pill when the card is at least [pillRatio] times as
 * wide as it is tall (one-row widgets such as Battery and Next alarm). A taller card keeps its
 * corners however wide it is: a pill's ends would cut into what is on it.
 */
internal class WidgetShape(private val max: Dp = 32.dp, private val pillRatio: Float = 1.7f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val pill = size.width >= size.height * pillRatio && size.height < with(density) { 130.dp.toPx() }
        val r = if (pill) size.minDimension / 2f else minOf(with(density) { max.toPx() }, size.minDimension / 2f)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r)))
    }
}

/** For cards with too much on them for a pill's round ends, however short they are. */
internal val CardCorners: Shape = WidgetShape(pillRatio = Float.MAX_VALUE)

/** Whether a widget keeps to a centred square: 2 × 2 and the like. Other shapes fill their cells. */
internal val HomeItem.Builtin.isSquare: Boolean get() = spanX == spanY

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
    /** Corners for a card that shouldn't turn into a pill when it is short, such as a cover. */
    corners: Shape? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape: Shape = corners ?: if (round || pill) CircleShape else remember { WidgetShape() }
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
