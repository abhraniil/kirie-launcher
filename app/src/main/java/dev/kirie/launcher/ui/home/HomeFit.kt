package dev.kirie.launcher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.LauncherSettings
import kotlin.math.floor
import kotlin.math.roundToInt

/** The widest a cell of the home screen gets. Beyond it (tablets, landscape) the page is centred instead of stretched. */
private val MAX_CELL = 148.dp

/** The narrowest place an app gets in the drawer on a screen with room for more than the chosen columns. */
private val DRAWER_CELL = 104.dp

/** The widest the drawer's and the widget picker's contents get. */
internal val MAX_CONTENT = 840.dp

/** Tablets and unfolded phones, either way up. */
internal val DpSize.isLarge: Boolean get() = minOf(width, height) >= 600.dp

/** The window Kirie is in. */
@Composable
internal fun windowSize(): DpSize {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
}

/** Space beside the home pages and the dock: the chosen one, or more where the cells would get too wide. */
internal fun homeSidePadding(settings: LauncherSettings, window: DpSize): Dp {
    val chosen = settings.edgePadding.dp.dp
    return maxOf(chosen, (window.width - MAX_CELL * settings.gridColumns) / 2)
}

/**
 * These settings as this window can show them, only for drawing (never saved): icons a little larger
 * on a large screen and never touching each other on a small one, and more columns in a wide drawer.
 */
internal fun LauncherSettings.fittedTo(window: DpSize): LauncherSettings {
    if (window.width <= 0.dp) return this
    val home = window.width - homeSidePadding(this, window) * 2
    val wanted = if (window.isLarge) iconSizeDp * 1.15f else iconSizeDp.toFloat()
    val grid = home / gridColumns - ICON_GAP
    val dock = if (dockSlots > 0) (home - 8.dp) / dockSlots - ICON_GAP else grid
    val icon = minOf(wanted.dp, grid, dock).coerceAtLeast(MIN_ICON)
    val columns = floor(minOf(window.width, MAX_CONTENT) / DRAWER_CELL).toInt()
    return copy(
        iconSizeDp = icon.value.roundToInt(),
        drawerColumns = if (window.isLarge) maxOf(drawerColumns, columns) else drawerColumns,
    )
}

@Composable
internal fun rememberFitted(settings: LauncherSettings): LauncherSettings {
    val window = windowSize()
    return remember(settings, window) { settings.fittedTo(window) }
}

/** How tall an icon can be in a cell [height] tall with [label] under it (0 for none). */
internal fun iconForHeight(wanted: Dp, height: Dp, label: Dp): Dp =
    minOf(wanted, height - 8.dp - if (label > 0.dp) label + 4.dp else 0.dp).coerceAtLeast(SMALLEST_ICON)

/** The least space between two icons. */
private val ICON_GAP = 14.dp
private val MIN_ICON = 28.dp

/** On the lowest cells an icon gives way further, so that the name under it stays whole. */
private val SMALLEST_ICON = 22.dp
