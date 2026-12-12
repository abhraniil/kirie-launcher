package dev.kirie.launcher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.kirie.launcher.data.ThemeMode

// Kirie palette: washi paper, sumi ink, vermilion and pine, like layered paper cut-outs.
private val Washi = Color(0xFFF4EFE6)
private val WashiShade = Color(0xFFE6DDCD)
private val Sumi = Color(0xFF23343B)
private val Vermilion = Color(0xFFC8553D)
private val Pine = Color(0xFF3E7C6B)
private val Ochre = Color(0xFFE8B04B)

private val NightPaper = Color(0xFF1F1C19)
private val NightShade = Color(0xFF2E2924)
private val NightInk = Color(0xFFEDE6DA)

private val LightPaper: ColorScheme = lightColorScheme(
    primary = Vermilion,
    onPrimary = Color.White,
    secondary = Pine,
    onSecondary = Color.White,
    tertiary = Ochre,
    background = Washi,
    onBackground = Sumi,
    surface = Washi,
    onSurface = Sumi,
    surfaceVariant = WashiShade,
    onSurfaceVariant = Sumi.copy(alpha = 0.75f),
    surfaceContainer = Washi,
    surfaceContainerHigh = WashiShade,
    outline = Sumi.copy(alpha = 0.3f),
)

private val DarkPaper: ColorScheme = darkColorScheme(
    primary = Color(0xFFE07A5F),
    onPrimary = Color.Black,
    secondary = Color(0xFF7FB7A5),
    onSecondary = Color.Black,
    tertiary = Ochre,
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = NightShade,
    onSurfaceVariant = NightInk.copy(alpha = 0.75f),
    surfaceContainer = NightPaper,
    surfaceContainerHigh = NightShade,
    outline = NightInk.copy(alpha = 0.3f),
)

/** Theme for Kirie's own surfaces (drawer, menus, settings). Home icons sit on the wallpaper. */
@Composable
fun KirieTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) DarkPaper else LightPaper, content = content)
}

/** True when Kirie's surfaces are light, so system bar icons over them should be dark. */
@Composable
fun isKirieLight(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> !isSystemInDarkTheme()
    ThemeMode.LIGHT -> true
    ThemeMode.DARK -> false
}
