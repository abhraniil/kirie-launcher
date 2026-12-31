package dev.kirie.launcher.ui.theme

import androidx.core.graphics.ColorUtils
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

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

/** The whole palette from one accent colour. */
internal fun kirieColors(accent: Color, dark: Boolean): KirieColors {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    // A grey accent keeps its surfaces grey instead of picking up a random hue.
    val strength = (hsl[1] / 0.45f).coerceIn(0f, 1f)
    fun tone(sat: Float, light: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], sat * strength, light)))
    val accentSoft = if (dark) tone(0.34f, 0.24f) else tone(0.62f, 0.88f)
    val onAccentSoft = if (dark) tone(0.60f, 0.88f) else tone(0.55f, 0.22f)
    val onAccent = if (accent.luminance() > 0.36f) Color(0xFF151618) else Color.White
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

/** Greys that stand for a light, a dark and an in-between surface in swatches and small pictures. All of one kind. */
internal val PaleGrey = Color(0xFFF1F2F4)
internal val DeepGrey = Color(0xFF26282C)
internal val MidGrey = Color(0xFF8D9196)

/** Settings' blue for what is on or chosen. It never follows the accent or the wallpaper. */
private val SettingsBlue = Color(0xFF0A6FE8)

/**
 * The colours of the settings screen: white cards on a pale ground under [SettingsSky], with a blue
 * for what is on or chosen. There is no dark set: settings are light whatever the phone says.
 */
private val SettingsColors = KirieColors(
    ground = Color(0xFFF4F4F8),
    sheet = Color.White,
    card = Color.White,
    well = Color(0x1F767680),
    ink = Color(0xFF1C1D22),
    muted = Color(0xFF62636B),
    line = Color(0x173C3C5A),
    lineSoft = Color(0x103C3C5A),
    accent = SettingsBlue,
    onAccent = Color.White,
    accentSoft = Color(0xFFE3EEFD),
    onAccentSoft = Color(0xFF0A468F),
    dark = false,
)

/** The soft sky behind the top of settings, over [KirieColors.ground]. */
internal val SettingsSky = Brush.verticalGradient(
    0f to Color(0xFFCFE0FF),
    0.2f to Color(0xFFE4DDFA),
    0.34f to Color(0xFFF8EAF0),
    0.5f to Color(0xFFF4F4F8),
)

/** The theme of the settings screen and of the sheets that look like it. */
@Composable
fun KirieSettingsTheme(content: @Composable () -> Unit) {
    Themed(SettingsColors, content)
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
