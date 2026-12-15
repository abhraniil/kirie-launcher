package dev.kirie.launcher.system

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the home wallpaper is light enough that dark text reads better than white, kept up
 * to date as the wallpaper changes (including Kirie's own wallpaper rotation).
 *
 * Android 12+ says so directly (HINT_SUPPORTS_DARK_TEXT, as the system uses for its own text);
 * Android 8.1–11 judges by the wallpaper's main colour; Android 8.0 has no wallpaper colours,
 * so it answers false (white text).
 */
@Composable
fun rememberWallpaperWantsDarkText(enabled: Boolean): Boolean {
    val context = LocalContext.current
    var dark by remember { mutableStateOf(if (enabled) wantsDarkText(context) else false) }
    DisposableEffect(enabled) {
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return@DisposableEffect onDispose { }
        dark = wantsDarkText(context)
        val wm = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) dark = wantsDarkText(colors)
        }
        wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { wm.removeOnColorsChangedListener(listener) }
    }
    return dark
}

private fun wantsDarkText(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return false
    return try {
        wantsDarkText(WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM))
    } catch (e: Exception) {
        false
    }
}

private fun wantsDarkText(colors: WallpaperColors?): Boolean {
    if (colors == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
    }
    val main = colors.primaryColor.toArgb()
    val r = (main shr 16 and 0xFF) / 255.0
    val g = (main shr 8 and 0xFF) / 255.0
    val b = (main and 0xFF) / 255.0
    // Relative luminance; above ~0.6 white text starts to wash out.
    return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.6
}
