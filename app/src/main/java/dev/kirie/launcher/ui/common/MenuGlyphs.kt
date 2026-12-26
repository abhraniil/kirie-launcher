package dev.kirie.launcher.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Picks the icon for a menu row from its label. Menu actions are built in several places with
 * plain labels, so the look is decided here, in one place, rather than at every call site.
 */
internal fun menuIconFor(label: String): ImageVector {
    val l = label.lowercase()
    return when {
        l == "app info" -> Icons.Outlined.Info
        l.startsWith("edit") || l.startsWith("rename") -> Icons.Rounded.Edit
        l.startsWith("uninstall") || l.startsWith("delete") -> Icons.Rounded.Delete
        l.startsWith("remove") -> Icons.Rounded.RemoveCircleOutline
        l.startsWith("stack") || l.startsWith("add to stack") -> Icons.Rounded.Layers
        l.startsWith("stop turning") -> Icons.Rounded.Pause
        l.startsWith("turn") -> Icons.Rounded.SwapVert
        l.startsWith("take out") -> Icons.AutoMirrored.Rounded.OpenInNew
        l.startsWith("add to folder") -> Icons.Rounded.CreateNewFolder
        l.startsWith("add") -> Icons.Rounded.Add
        l.startsWith("hide") -> Icons.Rounded.VisibilityOff
        l.startsWith("unhide") || l.startsWith("show") -> Icons.Rounded.Visibility
        l.startsWith("pin") || l.startsWith("unpin") -> Icons.Rounded.PushPin
        l.startsWith("colour") -> Icons.Rounded.Palette
        l.startsWith("swipe up") -> Icons.Rounded.SwipeUp
        l.startsWith("open") -> Icons.Rounded.FolderOpen
        else -> Icons.Rounded.ChevronRight
    }
}

/** Actions that can't be undone from Kirie: drawn in the error colour as a gentle warning. */
internal fun isDestructive(label: String): Boolean {
    val l = label.lowercase()
    return l.startsWith("uninstall") || l.startsWith("delete")
}

/** The three actions every app has. They share one compact row of round buttons in its menu. */
internal fun isSystemAction(label: String): Boolean {
    val l = label.lowercase()
    return l == "app info" || l == "edit" || l == "uninstall"
}
