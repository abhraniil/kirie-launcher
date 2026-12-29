package dev.kirie.launcher.ui.common

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.wallpaper.ThemeWallpaper
import kotlinx.coroutines.flow.StateFlow

/** What the pictures of icon styles and themes need from the rest of Kirie. */
interface LookTools {
    /** The theme wallpaper being set now, or set a moment ago. Outlives the screen, which a new wallpaper starts again. */
    val wallpaperWork: StateFlow<Pair<ThemeWallpaper, Work>?>

    /** Sets [wallpaper] on the home screen; the lock screen keeps its own. */
    fun setWallpaper(wallpaper: ThemeWallpaper)

    /** The icons of [apps] as they would be with [look], on [wallpaper] or else on the present one. */
    suspend fun icons(apps: List<AppInfo>, look: LauncherSettings, wallpaper: ThemeWallpaper?, sizePx: Int): List<ImageBitmap>
}

/** Null where there are no real apps, such as in tests; the pictures then use the icons as they are. */
val LocalLookTools = staticCompositionLocalOf<LookTools?> { null }
