package dev.kirie.launcher.ui.theme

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import dev.kirie.launcher.R

/**
 * Kirie's palette: washi paper, sumi ink and one vermilion accent, like layered paper cut-outs.
 * [back] is the darker sheet that peeks out from under a surface; [card] is a tile lifted off it.
 */
@Immutable
data class KirieColors(
    val ground: Color,
    val back: Color,
    val sheet: Color,
    val card: Color,
    val well: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val lineSoft: Color,
    val accent: Color,
    val onAccent: Color,
)

private val Light = KirieColors(
    ground = Color(0xFFE8E1D5),
    back = Color(0xFFDDD3C2),
    sheet = Color(0xFFF7F3EC),
    card = Color(0xFFFBF8F3),
    well = Color(0xFFEDE7DC),
    ink = Color(0xFF1F2A2F),
    muted = Color(0xFF5F6568),
    line = Color(0x241F2A2F),
    lineSoft = Color(0x121F2A2F),
    accent = Color(0xFFB8432F),
    onAccent = Color(0xFFF7F3EC),
)

private val Dark = KirieColors(
    ground = Color(0xFF0F0E0C),
    back = Color(0xFF2B2622),
    sheet = Color(0xFF1C1A17),
    card = Color(0xFF23201C),
    well = Color(0xFF141210),
    ink = Color(0xFFECE4D6),
    muted = Color(0xFFA39A8C),
    line = Color(0x24ECE4D6),
    lineSoft = Color(0x12ECE4D6),
    accent = Color(0xFFE07A5F),
    onAccent = Color(0xFF1C1A17),
)

/** Shippori Mincho: headings, numbers and the 切 seal. Bundled as a small Latin subset. */
val Mincho = FontFamily(Font(R.font.shippori_mincho_semibold, FontWeight.SemiBold))

/** Zen Kaku Gothic New: everything else. Characters outside the subset fall back to the system font. */
val Gothic = FontFamily(
    Font(R.font.zen_kaku_gothic_regular, FontWeight.Normal),
    Font(R.font.zen_kaku_gothic_medium, FontWeight.Medium),
)

private fun KirieColors.toMaterial(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        secondary = ink,
        onSecondary = sheet,
        tertiary = back,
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

private fun Typography.inGothic(): Typography {
    fun TextStyle.g() = copy(fontFamily = Gothic)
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

private val LocalKirieColors = staticCompositionLocalOf { Light }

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
    accent: Accent = Accent.VERMILION,
    /** Use the dark palette whatever the system says (for dark surfaces such as the Ink drawer). */
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = forceDark || isSystemInDarkTheme()
    val context = LocalContext.current
    val accentColor = remember(accent, dark) { accentColor(context, accent, dark) }
    val base = if (dark) Dark else Light
    val colors = if (accentColor == base.accent) base else base.copy(accent = accentColor)
    CompositionLocalProvider(LocalKirieColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterial(dark),
            typography = Typography().inGothic(),
            content = content,
        )
    }
}
