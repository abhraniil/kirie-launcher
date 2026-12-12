package dev.kirie.launcher.data

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.graphics.drawable.Drawable

/**
 * Supplies the icon drawn for an app. Version 1 uses the app's own icon;
 * icon-pack support will be another implementation of this interface.
 */
fun interface IconProvider {
    fun iconFor(context: Context, info: LauncherActivityInfo): Drawable
}

/** The app's own icon, with the work-profile badge when it applies. */
val SystemIconProvider = IconProvider { _, info -> info.getBadgedIcon(0) }
