package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppUsage
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.home.largestDrawerIcon
import dev.kirie.launcher.ui.home.largestHomeIcon
import dev.kirie.launcher.ui.home.rememberFitted
import dev.kirie.launcher.ui.home.windowSize

/** Whether the drawer's size was the last one moved, so the picture shows the drawer. */
private var drawerMoved by mutableStateOf(false)

/** Home > Icons. */
@Composable
internal fun IconSizeTopic(s: LauncherSettings, onChange: Change) {
    DisposableEffect(Unit) { onDispose { drawerMoved = false } }
    Section("Icon size", keywords = "icons bigger smaller drawer dock") { IconSizeSliders(s, onChange) }
}

/** One size for home and the dock, one for the drawer. Each stops where a larger one would look the same. */
@Composable
internal fun IconSizeSliders(s: LauncherSettings, onChange: Change) {
    val window = windowSize()
    val homeMost = largestHomeIcon(s, window)
    val drawerMost = largestDrawerIcon(s, window)
    IconSizeSlider("Home and dock", s.iconSizeDp, homeMost) { v ->
        drawerMoved = false
        // The drawer keeps the size it has now.
        onChange { it.copy(iconSizeDp = v, drawerIconSizeDp = it.drawerIconSizeDp ?: minOf(it.iconSizeDp, homeMost)) }
    }
    if (s.drawerStyle == DrawerStyle.LIST) {
        NoteText("The drawer's list has one icon size.")
    } else {
        IconSizeSlider("App drawer", s.drawerIconSizeDp ?: minOf(s.iconSizeDp, homeMost), drawerMost) { v ->
            drawerMoved = true
            onChange { it.copy(drawerIconSizeDp = v) }
        }
    }
}

@Composable
private fun IconSizeSlider(label: String, value: Int, most: Int, onValue: (Int) -> Unit) {
    val least = LauncherSettings.ICON_SIZE_RANGE.first
    // With many columns only the smallest size fits.
    if (most <= least) {
        NoteText("$label: only $least dp fits with this many columns.")
    } else {
        SliderRow(label, value.coerceAtMost(most), least..most, step = LauncherSettings.ICON_SIZE_STEP, unit = " dp", onValue = onValue)
    }
}

/** "56 dp", or both where they differ. */
internal fun iconSizeValue(s: LauncherSettings): String {
    val drawer = s.drawerIconSizeDp
    return if (drawer == null || drawer == s.iconSizeDp) "${s.iconSizeDp} dp" else "${s.iconSizeDp} / $drawer dp"
}

/** Home, or the drawer while its size is the one being changed, as the screen will draw them. */
@Composable
internal fun IconSizePreview(s: LauncherSettings, apps: List<AppInfo>, usage: AppUsage, ring: String?, onPart: (String) -> Unit) {
    val fitted = rememberFitted(s)
    if (drawerMoved) DrawerPreview(fitted, apps, usage, ring) else HomePreview(fitted, apps, ring, onPart)
}
