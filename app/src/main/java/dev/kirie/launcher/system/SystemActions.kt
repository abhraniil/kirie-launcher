package dev.kirie.launcher.system

import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import dev.kirie.launcher.data.AppInfo

/** Things the launcher asks the system to do. All of them fail softly with a toast. */
object SystemActions {
    private const val TAG = "KirieActions"

    fun launch(context: Context, app: AppInfo, sourceBounds: Rect? = null) = attempt(context, "Can't open ${app.label}") {
        context.getSystemService(LauncherApps::class.java)
            .startMainActivity(app.component, app.user, sourceBounds, null)
    }

    fun openAppInfo(context: Context, app: AppInfo) = attempt(context, "Can't open app info") {
        context.getSystemService(LauncherApps::class.java)
            .startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun uninstall(context: Context, app: AppInfo) = attempt(context, "Can't uninstall ${app.label}") {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        context.startActivity(intent)
    }

    /** Kirie's own wallpaper setter, which frames photos so Android doesn't zoom them. */
    fun pickWallpaper(context: Context) = attempt(context, "Can't open the wallpaper setter") {
        context.startActivity(
            Intent(context, dev.kirie.launcher.ui.wallpaper.WallpaperActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** The phone's own wallpaper pickers (live wallpapers, built-in styles). */
    fun openSystemWallpaperPicker(context: Context) = attempt(context, "No wallpaper picker found") {
        val chooser = Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose wallpaper")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun openDefaultHomeSettings(context: Context) = attempt(context, "Can't open default app settings") {
        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Android's Accessibility settings, where Kirie's notch gesture service is turned on. */
    fun openAccessibilitySettings(context: Context) = attempt(context, "Can't open Accessibility settings") {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Kirie's own App info page (where "Allow restricted settings" lives on Android 13+). */
    fun openKirieAppInfo(context: Context) = attempt(context, "Can't open app info") {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Android's list of apps allowed to read notifications (for notification dots). */
    fun openNotificationAccess(context: Context) = attempt(context, "Can't open notification access settings") {
        val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                dev.kirie.launcher.notifications.KirieNotificationListener.component(context).flattenToString(),
            )
        } else {
            Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Opens the phone's clock app (alarms). */
    fun openClock(context: Context) = attempt(context, "No clock app found") {
        context.startActivity(Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Searches the web for [query]: with the phone's own search app, or in the browser with
     * the chosen [engine].
     */
    fun webSearch(context: Context, query: String, engine: dev.kirie.launcher.data.WebEngine = dev.kirie.launcher.data.WebEngine.SYSTEM) =
        attempt(context, "No app can search the web") {
            val url = engine.url
            val intent = if (url == null) {
                Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query.trim())
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url + Uri.encode(query.trim())))
            }
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

    /** Starts any intent from search (call, message, settings page, contact), failing softly. */
    fun startIntent(context: Context, intent: Intent, failure: String = "No app can do that") = attempt(context, failure) {
        context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Pulls down the notification shade. Android has no public API for this, so it uses
     * the same StatusBarManager call other launchers use; if a device blocks it, nothing happens.
     */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandNotifications(context: Context) {
        try {
            val service = context.getSystemService("statusbar") ?: return
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandNotificationsPanel")
                .invoke(service)
        } catch (e: Exception) {
            Log.w(TAG, "Can't expand notifications", e)
        }
    }

    /** Pulls down quick settings, the same way as [expandNotifications]. */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expandQuickSettings(context: Context) {
        try {
            val service = context.getSystemService("statusbar") ?: return
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandSettingsPanel")
                .invoke(service)
        } catch (e: Exception) {
            Log.w(TAG, "Can't expand quick settings", e)
        }
    }

    private inline fun attempt(context: Context, failure: String, block: () -> Unit) {
        try {
            block()
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, failure, e)
            Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Log.w(TAG, failure, e)
            Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
        } catch (e: IllegalStateException) {
            Log.w(TAG, failure, e)
            Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
        }
    }
}
