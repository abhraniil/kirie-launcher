package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Icons in settings: Google's Material icons, white on a plate of one bright colour, as in the
 * settings of Android and iOS. A subject keeps its colour everywhere, so it can be found by it.
 */

private val Blue = Color(0xFF1A73E8)
private val Green = Color(0xFF1E8E3E)
private val Orange = Color(0xFFE8620A)
private val Red = Color(0xFFD93025)
private val Purple = Color(0xFF9334E6)
private val Pink = Color(0xFFD01884)
private val Teal = Color(0xFF00858F)
private val Indigo = Color(0xFF4A5BE0)
private val Amber = Color(0xFFC77700)
private val Grey = Color(0xFF5F6368)

/** The icons of each colour, by name. One that is not here is blue. */
private val COLORS: Map<String, Color> = buildMap {
    fun put(color: Color, vararg names: String) = names.forEach { put(it, color) }
    put(Green, "Apps", "Dock", "FileUpload", "Contacts", "ArrowUpward", "Swipe", "Add", "AllInclusive", "Smartphone", "Place")
    put(Orange, "Category", "TouchApp", "Tune", "WbSunny", "Wallpaper", "OpenInFull", "FlashlightOn", "Folder", "Autorenew", "Keyboard")
    put(Red, "Event", "Notifications", "RestartAlt", "Delete", "Accessibility", "PowerSettingsNew", "PushPin", "DoneAll")
    put(Purple, "Gesture", "Palette", "Layers", "CloseFullscreen", "Widgets", "History", "Screenshot", "AspectRatio")
    put(Pink, "TextFields", "InvertColors", "KeyboardArrowUp", "SelfImprovement", "Star", "Style", "Shuffle")
    put(Teal, "Tab", "TravelExplore", "SettingsBackupRestore", "KeyboardArrowDown", "Refresh", "Schedule", "ViewCarousel", "Wifi")
    put(Indigo, "Lock", "Language", "FileDownload", "MoreHoriz", "VisibilityOff", "Link", "Home")
    put(Amber, "AutoAwesome", "FolderOpen", "Label")
    put(Grey, "MenuBook", "Settings", "Block", "Close", "Edit", "ArrowBack", "ArrowForward")
}

/** The colour of [icon] wherever it shows in settings. */
internal fun iconColor(icon: ImageVector): Color = COLORS[icon.name.substringAfterLast('.')] ?: Blue

/** An [icon] in white on a plate of its colour. */
@Composable
internal fun IconPlate(icon: ImageVector, size: Dp = 32.dp, fill: Color = iconColor(icon), tint: Color = Color.White) {
    Box(Modifier.size(size).background(fill, RoundedCornerShape(percent = 32)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.6f))
    }
}
