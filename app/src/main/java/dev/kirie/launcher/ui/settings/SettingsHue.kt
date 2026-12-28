package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * The little colour there is in settings and on the sheets, all else being black, white and grey: a
 * switch that is on, a place that is chosen, and the icons in lists on the sheets.
 */
internal enum class Hue(private val onWhite: Long, private val onBlack: Long) {
    BLUE(0xFF2F5BEA, 0xFF8FABFF),
    GREEN(0xFF1F8A4C, 0xFF6FD19A),
    RED(0xFFC5221F, 0xFFFF8D85),
    VIOLET(0xFF7A3FC4, 0xFFC3A0F5),
    AMBER(0xFFB06000, 0xFFF3B765),
    ORANGE(0xFFC4501B, 0xFFFF9F74),
    PINK(0xFFB3206E, 0xFFF58BC0),
    TEAL(0xFF1B7F86, 0xFF74CFD4);

    val color: Color
        @Composable @ReadOnlyComposable get() = Color(if (KirieTheme.colors.dark) onBlack else onWhite)
}
