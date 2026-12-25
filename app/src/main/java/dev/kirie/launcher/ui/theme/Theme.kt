package dev.kirie.launcher.ui.theme

import androidx.core.graphics.ColorUtils
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.SettingsTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import dev.kirie.launcher.R

/**
 * Kirie's colours: quiet surfaces that carry a hint of the accent, so the app matches the
 * wallpaper, and one accent for what matters. Depth comes from tone, not from outlines or shadows.
 *
 * From back to front: [ground] is a full screen, [sheet] a menu or panel over the wallpaper,
 * [card] a group on either, [well] something pressed into a card (a field, a track, a chip).
 */
@Immutable
data class KirieColors(
    val ground: Color,
    val sheet: Color,
    val card: Color,
    val well: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val lineSoft: Color,
    val accent: Color,
    val onAccent: Color,
    /** A pale (or deep) accent for selected rows, chips and icon plates, with [onAccentSoft] on it. */
    val accentSoft: Color,
    val onAccentSoft: Color,
    val dark: Boolean,
) {
    /** For what removes something, and for warnings. */
    val danger: Color get() = if (dark) Color(0xFFFF8A80) else Color(0xFFC5221F)
}

/**
 * The whole palette from one accent colour. With [plain] the surfaces and text are neutral, on pure
 * white or pure black, and only the accent keeps its colour.
 */
internal fun kirieColors(accent: Color, dark: Boolean, plain: Boolean = false): KirieColors {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    // A grey accent keeps its surfaces grey instead of picking up a random hue.
    val strength = (hsl[1] / 0.45f).coerceIn(0f, 1f)
    fun tone(sat: Float, light: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], sat * strength, light)))
    val accentSoft = if (dark) tone(0.34f, 0.24f) else tone(0.62f, 0.88f)
    val onAccentSoft = if (dark) tone(0.60f, 0.88f) else tone(0.55f, 0.22f)
    val onAccent = if (accent.luminance() > 0.36f) Color(0xFF17130F) else Color.White
    if (plain) {
        val ink = if (dark) tone(0f, 0.95f) else tone(0f, 0.08f)
        return KirieColors(
            ground = if (dark) Color.Black else Color.White,
            sheet = if (dark) tone(0f, 0.065f) else Color.White,
            card = if (dark) tone(0f, 0.095f) else tone(0f, 0.955f),
            well = if (dark) tone(0f, 0.165f) else tone(0f, 0.895f),
            ink = ink,
            muted = if (dark) tone(0f, 0.68f) else tone(0f, 0.36f),
            line = ink.copy(alpha = 0.12f),
            lineSoft = ink.copy(alpha = 0.07f),
            accent = accent,
            onAccent = onAccent,
            accentSoft = accentSoft,
            onAccentSoft = onAccentSoft,
            dark = dark,
        )
    }
    val ink = if (dark) tone(0.14f, 0.93f) else tone(0.18f, 0.11f)
    return KirieColors(
        ground = if (dark) tone(0.12f, 0.055f) else tone(0.22f, 0.945f),
        sheet = if (dark) tone(0.12f, 0.095f) else tone(0.30f, 0.965f),
        card = if (dark) tone(0.12f, 0.135f) else tone(0.40f, 0.992f),
        well = if (dark) tone(0.12f, 0.185f) else tone(0.22f, 0.915f),
        ink = ink,
        muted = if (dark) tone(0.10f, 0.68f) else tone(0.10f, 0.39f),
        line = ink.copy(alpha = 0.12f),
        lineSoft = ink.copy(alpha = 0.07f),
        accent = accent,
        onAccent = onAccent,
        accentSoft = accentSoft,
        onAccentSoft = onAccentSoft,
        dark = dark,
    )
}

/** The same palette with see-through cards and wells, so they show on any surface under them. */
private fun KirieColors.frosted(): KirieColors = copy(
    card = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.045f),
    well = if (dark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.07f),
)

/** Figtree: everything Kirie writes itself, from big headings to small captions. */
@OptIn(ExperimentalTextApi::class)
private fun figtree(weight: FontWeight) =
    Font(R.font.figtree, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Brand = FontFamily(
    figtree(FontWeight.Normal),
    figtree(FontWeight.Medium),
    figtree(FontWeight.SemiBold),
    figtree(FontWeight.Bold),
)

/** Shippori Mincho: a choice for app names and the text clock. Bundled as a small Latin subset. */
val Mincho = FontFamily(Font(R.font.shippori_mincho_semibold, FontWeight.SemiBold))

/** Zen Kaku Gothic New: a choice for app names. Characters outside the subset fall back to the system font. */
val Gothic = FontFamily(
    Font(R.font.zen_kaku_gothic_regular, FontWeight.Normal),
    Font(R.font.zen_kaku_gothic_medium, FontWeight.Medium),
)

private fun KirieColors.toMaterial(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = onAccentSoft,
        secondaryContainer = accentSoft,
        onSecondaryContainer = onAccentSoft,
        secondary = ink,
        onSecondary = sheet,
        tertiary = accentSoft,
        background = sheet,
        onBackground = ink,
        surface = sheet,
        onSurface = ink,
        surfaceVariant = well,
        onSurfaceVariant = muted,
        surfaceContainerLowest = sheet,
        surfaceContainerLow = sheet,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = well,
        outline = muted,
        outlineVariant = line,
    )
}

private fun Typography.inBrand(): Typography {
    fun TextStyle.g() = copy(fontFamily = Brand)
    return copy(
        displayLarge = displayLarge.g(), displayMedium = displayMedium.g(), displaySmall = displaySmall.g(),
        headlineLarge = headlineLarge.g(), headlineMedium = headlineMedium.g(), headlineSmall = headlineSmall.g(),
        titleLarge = titleLarge.g(), titleMedium = titleMedium.g(), titleSmall = titleSmall.g(),
        bodyLarge = bodyLarge.g(), bodyMedium = bodyMedium.g(), bodySmall = bodySmall.g(),
        labelLarge = labelLarge.g(), labelMedium = labelMedium.g(), labelSmall = labelSmall.g(),
    )
}

/**
 * The accent colour for [accent]. WALLPAPER uses Android's wallpaper-based (Material You) colour
 * on Android 12+, and vermilion on older versions.
 */
fun accentColor(context: Context, accent: Accent, dark: Boolean): Color {
    if (accent == Accent.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return scheme.primary
    }
    return Color(if (dark) accent.dark else accent.light)
}

private val LocalKirieColors = staticCompositionLocalOf { kirieColors(Color(Accent.VERMILION.light), dark = false) }

object KirieTheme {
    val colors: KirieColors
        @Composable @ReadOnlyComposable get() = LocalKirieColors.current
}

/**
 * Theme for Kirie's own surfaces (drawer, menus, settings). It follows the system's
 * light or dark mode. Home icons sit on the wallpaper and don't use it.
 */
@Composable
fun KirieTheme(
    accent: Accent = Accent.WALLPAPER,
    /** Use the dark palette whatever the system says (for dark surfaces such as the Ink drawer). */
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dark = forceDark || isSystemInDarkTheme()
    val accentColor = remember(accent, dark) { accentColor(context, accent, dark) }
    Themed(remember(accentColor, dark) { kirieColors(accentColor, dark) }, content)
}

/** The one colour of the settings' own controls. It never follows the accent or the wallpaper. */
private val SettingsBlue = Color(0xFF2F5BEA)
private val SettingsBlueOnBlack = Color(0xFF8FABFF)

/**
 * The theme of the settings screen: plain white or plain black, by the phone's mode or by choice,
 * with one blue for what is on or chosen. Everything else colourful on it is in the preview.
 */
@Composable
fun KirieSettingsTheme(theme: SettingsTheme, content: @Composable () -> Unit) {
    val dark = theme.isDark()
    Themed(remember(dark) { kirieColors(if (dark) SettingsBlueOnBlack else SettingsBlue, dark, plain = true).frosted() }, content)
}

@Composable
@ReadOnlyComposable
fun SettingsTheme.isDark(): Boolean = when (this) {
    SettingsTheme.AUTO -> isSystemInDarkTheme()
    SettingsTheme.WHITE -> false
    SettingsTheme.BLACK -> true
}

@Composable
private fun Themed(colors: KirieColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalKirieColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterial(colors.dark),
            typography = Typography().inBrand(),
            content = content,
        )
    }
}
