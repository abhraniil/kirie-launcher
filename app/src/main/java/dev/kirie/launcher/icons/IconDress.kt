package dev.kirie.launcher.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.ui.theme.kirieColors

/**
 * An icon style with the colours it has right now. Only what [look] really uses is set, so a change of
 * the wallpaper or of dark mode redraws no icons that would look the same.
 */
data class IconDress(
    val look: IconLook = IconLook.COLOUR,
    val plate: Int = 0,
    val ink: Int = 0,
    /** The symbol of a see-through style on the wallpaper: white, or dark over a light wallpaper. */
    val glassInk: Int = 0,
) {
    companion object {
        private const val WHITE_PLATE = 0xFFFFFFFF.toInt()
        private const val WHITE_INK = 0xFFECEEF1.toInt()
        private const val BLACK_PLATE = 0xFF26282C.toInt()
        private const val BLACK_INK = 0xFF1D1E21.toInt()

        /** [accent] is the colour of the wallpaper, or the one chosen in settings. */
        fun of(look: IconLook, accent: Int, dark: Boolean, lightWallpaper: Boolean = false): IconDress = when (look) {
            IconLook.COLOUR, IconLook.DARK, IconLook.CUT, IconLook.PIXEL -> IconDress(look)
            // The line's colour is picked from each icon.
            IconLook.PASTEL -> IconDress(look, BLACK_PLATE)
            // Black and white wherever the wallpaper isn't right behind them.
            IconLook.PLAIN, IconLook.LINES -> of(IconLook.MONO, accent, dark).copy(look = look, glassInk = if (lightWallpaper) BLACK_INK else WHITE_PLATE)
            IconLook.MONO -> if (dark) IconDress(look, BLACK_PLATE, WHITE_INK) else IconDress(look, WHITE_PLATE, BLACK_INK)
            IconLook.WHITE -> IconDress(look, WHITE_PLATE, BLACK_INK)
            IconLook.BLACK -> IconDress(look, BLACK_PLATE, WHITE_INK)
            IconLook.WALLPAPER, IconLook.GLASS -> {
                val c = kirieColors(Color(accent), dark)
                IconDress(
                    look, c.accentSoft.toArgb(), c.onAccentSoft.toArgb(),
                    glassInk = if (look != IconLook.GLASS) 0 else if (lightWallpaper) BLACK_INK else WHITE_PLATE,
                )
            }
        }
    }
}
