package dev.kirie.launcher.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/**
 * One launchable activity, in one user profile (personal or work).
 *
 * [key] is stable across restarts and is what the home layout stores:
 * "<package>/<activity>#<user serial number>".
 */
@Immutable
data class AppInfo(
    val key: String,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val icon: ImageBitmap,
    val isSystemApp: Boolean,
    /** When the app was first installed, in epoch milliseconds (for the drawer's "Newest" order). */
    val installedAt: Long,
    /** The app's own name, before any rename. */
    val defaultLabel: String = label,
) {
    val packageName: String get() = component.packageName
}
