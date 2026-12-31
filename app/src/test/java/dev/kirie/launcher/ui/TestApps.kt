package dev.kirie.launcher.ui

import android.content.ComponentName
import android.graphics.Bitmap
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import dev.kirie.launcher.data.AppInfo

/** A made-up installed app. The names used in tests match no calculation, place or setting. */
internal fun testApp(label: String): AppInfo {
    val pkg = "test." + label.lowercase()
    return AppInfo(
        key = "$pkg/$pkg.Main#0",
        label = label,
        component = ComponentName(pkg, "$pkg.Main"),
        user = Process.myUserHandle(),
        icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).asImageBitmap(),
        isSystemApp = false,
        installedAt = 0,
    )
}
