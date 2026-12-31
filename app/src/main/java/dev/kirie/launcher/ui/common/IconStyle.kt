package dev.kirie.launcher.ui.common

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.notifications.AppNotifications

/** How icons on the wallpaper are dressed: label colour and shadow, and notification dots. */
@Immutable
data class IconStyle(
    val labelColor: Color = Color.White,
    val labelShadow: Boolean = true,
    /** True when Auto labels are ink (a light wallpaper): text widgets without a card follow it. */
    val darkLabels: Boolean = false,
    /** True over a light wallpaper, whatever colour the labels are: see-through symbols are dark then. */
    val lightWallpaper: Boolean = false,
    val iconLook: dev.kirie.launcher.data.IconLook = dev.kirie.launcher.data.IconLook.COLOUR,
    val dots: DotStyle = DotStyle.OFF,
    /** Notifications per app, keyed like [dev.kirie.launcher.notifications.NotificationStore.keyForApp]. */
    /**
     * A [State], so a new message redraws only the icons whose own count or text changed, not
     * everything that reads this style. Read it inside derivedStateOf.
     */
    val notifications: State<Map<String, AppNotifications>> = NoNotifications,
    /** Typeface of app names; null is the system font. */
    val labelFont: FontFamily? = null,
    val folderPreview: dev.kirie.launcher.data.FolderPreviewStyle = dev.kirie.launcher.data.FolderPreviewStyle.GRID,
    val folderFill: dev.kirie.launcher.data.FolderFill = dev.kirie.launcher.data.FolderFill.FROSTED,
    /** Closed folders take this outline; SYSTEM keeps Kirie's rounded square. */
    val folderShape: dev.kirie.launcher.data.IconShape = dev.kirie.launcher.data.IconShape.SYSTEM,
)

private val NoNotifications: State<Map<String, AppNotifications>> = mutableStateOf(emptyMap())

/** True where see-through icons would vanish into what is behind them, so they keep their plates. */
val LocalPlatedIcons = compositionLocalOf { false }

// Not static: notifications change this often, and a static local would recompose the whole UI
// under it each time instead of just the icons that read it.
val LocalIconStyle = compositionLocalOf { IconStyle() }

/**
 * [size] for a name under an icon. It follows the system font size up to [MAX_LABEL_SCALE]: a cell
 * doesn't grow with the font, so beyond that names would only be cut shorter.
 */
@Composable
@ReadOnlyComposable
fun homeLabelSize(size: TextUnit): TextUnit {
    val scale = LocalDensity.current.fontScale
    return if (scale > MAX_LABEL_SCALE) size * (MAX_LABEL_SCALE / scale) else size
}

private const val MAX_LABEL_SCALE = 1.15f

/** True where cells are so narrow that even a name of six letters may have to shrink. */
val LocalNarrowCells = staticCompositionLocalOf { false }

/** The apps in the drawer by package name, for widgets that show apps with the person's own icons and names. */
val LocalAppsByPackage = compositionLocalOf<Map<String, AppInfo>> { emptyMap() }

/** Every installed app by [AppInfo.key], for widgets that hold apps. */
val LocalAppsByKey = compositionLocalOf<Map<String, AppInfo>> { emptyMap() }

/**
 * Extras for an app's long-press menu: the newest notification as a preview, and the app's
 * shortcuts (each can be opened, or pinned to the home screen).
 */
interface AppMenuExtras {
    fun notificationFor(app: AppInfo): AppNotifications?
    /** Runs off the main thread. */
    fun shortcutsFor(app: AppInfo): List<AppShortcut>
    fun openShortcut(shortcut: AppShortcut)
    /** Null when shortcuts can't be pinned right now (layout locked). */
    val pinShortcut: ((AppShortcut) -> Unit)?
}

val LocalAppMenuExtras = compositionLocalOf<AppMenuExtras?> { null }
