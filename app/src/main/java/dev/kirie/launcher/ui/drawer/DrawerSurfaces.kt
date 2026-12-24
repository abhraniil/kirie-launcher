package dev.kirie.launcher.ui.drawer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * The tones laid on the drawer's own background: [card] behind groups, [well] for the search
 * field and chips. See-through drawers let a little of the wallpaper into these too, so they
 * look like one material.
 */
@Immutable
internal data class DrawerSurfaces(val card: Color, val well: Color)

internal val LocalDrawerSurfaces = compositionLocalOf<DrawerSurfaces> { error("Only available inside the drawer") }

@Composable
internal fun drawerSurfaces(style: DrawerBackground): DrawerSurfaces {
    val colors = KirieTheme.colors
    return when (style) {
        DrawerBackground.PAPER -> DrawerSurfaces(colors.card, colors.well)
        DrawerBackground.TRANSLUCENT, DrawerBackground.INK ->
            DrawerSurfaces(colors.card.copy(alpha = 0.72f), colors.well.copy(alpha = 0.8f))
        // Dark enough for pale text over a white wallpaper.
        DrawerBackground.CLEAR -> DrawerSurfaces(colors.card.copy(alpha = 0.68f), colors.card.copy(alpha = 0.68f))
    }
}
