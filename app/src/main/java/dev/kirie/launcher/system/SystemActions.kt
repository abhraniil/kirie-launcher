package dev.kirie.launcher.system

import android.content.ComponentName
import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import dev.kirie.launcher.ui.legal.AccessConsentActivity
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import dev.kirie.launcher.data.AppInfo

/** Things the launcher asks the system to do. All of them fail softly with a toast. */
object SystemActions {
    /**
     * Asks which file manager to pick a file with, or null when the phone has none. Android's photo
     * picker says it takes any file too, but it can't: it only restarts itself, so it is left out.
     */
    fun fileManagerIntent(context: Context): Intent? {
        val pick = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        val (photos, managers) = context.packageManager.queryIntentActivities(pick, 0)
            .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
            .partition { it.className.contains("photopicker", ignoreCase = true) }
        if (managers.isEmpty()) return null
        return Intent.createChooser(pick, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, photos.toTypedArray())
    }

    private const val TAG = "KirieActions"

    fun launch(
        context: Context,
        app: AppInfo,
        sourceBounds: Rect? = null,
        /** The view [sourceBounds] is measured in (Kirie's root), so the app can grow out of its icon. */
        sourceView: android.view.View? = null,
    ): Boolean {
        var opened = false
        attempt(context, "Can't open ${app.label}") {
            val options = openOptions(sourceView, sourceBounds)
            context.getSystemService(LauncherApps::class.java)
                .startMainActivity(app.component, app.user, sourceBounds, options)
            opened = true
        }
        return opened
    }

    /**
     * The window animation for opening an app from an icon: a clip reveal that grows the app out
     * of the icon's square. Android's own animation when the icon's place isn't known.
     */
    private fun openOptions(view: android.view.View?, bounds: Rect?): android.os.Bundle? {
        if (view == null || bounds == null || bounds.isEmpty) return null
        return android.app.ActivityOptions.makeClipRevealAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height()).toBundle()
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
    /** Explains what Kirie's service does and, if agreed, opens Accessibility settings. */
    fun openAccessibilitySettings(context: Context) = AccessConsentActivity.ask(context, AccessConsentActivity.Access.ACCESSIBILITY)

    internal fun showAccessibilitySettings(context: Context) = attempt(context, "Can't open Accessibility settings") {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Kirie's own App info page (where "Allow restricted settings" lives on Android 13+). */
    fun openKirieAppInfo(context: Context) = attempt(context, "Can't open app info") {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Android's list of apps allowed to read notifications (for notification dots). */
    fun openNotificationAccess(context: Context) = AccessConsentActivity.ask(context, AccessConsentActivity.Access.NOTIFICATIONS)

    internal fun showNotificationAccess(context: Context) = attempt(context, "Can't open notification access settings") {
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

    /** Opens Android's battery page. */
    fun openBatterySettings(context: Context) = attempt(context, "Can't open battery settings") {
        context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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

    /** Opens a web address in the browser. */
    fun openWeb(context: Context, url: String) = attempt(context, "No app can open this page") {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Opens a Google Play link in the Play Store app, so it is used with the phone's Play account (the one
     * purchases are checked against), and in a browser only when the Play Store can't take it.
     */
    fun openInPlayStore(context: Context, url: String) {
        val inPlay = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(PLAY_STORE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(inPlay) }.isFailure) openWeb(context, url)
    }

    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
    const val PLAY_STORE = "com.android.vending"
    private const val CHROME = "com.android.chrome"
    private const val LENS_APP = "com.google.ar.lens"

    /** Whether the Google app is installed and enabled. */
    fun hasGoogleApp(context: Context): Boolean = resolves(context, googleSearchIntent())

    /**
     * Opens the Google app's search screen, the same one the Pixel bar opens.
     * Returns false when the Google app isn't there, so the caller can fall back.
     * It grows out of [bar], measured in [view], when that is known.
     */
    fun openGoogleSearch(context: Context, bar: Rect? = null, view: android.view.View? = null): Boolean =
        startIfResolves(context, googleSearchIntent(), openOptions(view, bar))

    /** Shows Google's results for [query] in the Google app. False when it's missing. */
    fun googleSearchFor(context: Context, query: String): Boolean =
        startIfResolves(context, Intent(Intent.ACTION_WEB_SEARCH).setPackage(GOOGLE_APP).putExtra(SearchManager.QUERY, query.trim()))

    /**
     * Opens the browser's own search screen with the keyboard up. Chrome (and browsers built on
     * it) answer WEB_SEARCH with an empty query by showing their search box. The default browser
     * is tried first, then Chrome; if neither has a search screen, the [engine]'s home page opens
     * in the browser. False only when no browser at all can be opened.
     */
    fun openBrowserSearch(context: Context, engine: dev.kirie.launcher.data.WebEngine, bar: Rect? = null, view: android.view.View? = null): Boolean {
        val options = openOptions(view, bar)
        val browser = defaultBrowser(context)
        if (browser != null && startIfResolves(context, Intent(Intent.ACTION_WEB_SEARCH).setPackage(browser), options)) return true
        if (startIfResolves(context, Intent(Intent.ACTION_WEB_SEARCH).setPackage(CHROME), options)) return true
        val home = engine.url?.let { Uri.parse(it).buildUpon().path("/").clearQuery().build() } ?: Uri.parse("https://www.google.com/")
        return startIfResolves(context, Intent(Intent.ACTION_VIEW, home), options)
    }

    /**
     * What the bar's Lens button opens, or null when neither is on the phone. Lens itself turns
     * away apps that start its activities directly (only Google's own apps may), so Kirie opens
     * the Google Lens app the way any launcher opens an app, from its home-screen entry. Without
     * that app, the button opens the Google app's search screen, where Lens is one tap away.
     */
    fun lensIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(LENS_APP)
            ?: googleSearchIntent().takeIf { resolves(context, it) }

    fun openLens(context: Context) = attempt(context, "Google Lens isn't on this phone") {
        context.startActivity((lensIntent(context) ?: throw ActivityNotFoundException()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The Play Store's launch intent, or null when it isn't installed. */
    fun playStoreIntent(context: Context): Intent? = context.packageManager.getLaunchIntentForPackage(PLAY_STORE)

    fun openPlayStore(context: Context) = attempt(context, "Play Store isn't on this phone") {
        context.startActivity((playStoreIntent(context) ?: throw ActivityNotFoundException()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Opens the calendar app on today. */
    fun openCalendar(context: Context) = attempt(context, "No calendar app found") {
        val today = android.provider.CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            .appendPath(System.currentTimeMillis().toString()).build()
        context.startActivity(Intent(Intent.ACTION_VIEW, today).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun googleSearchIntent() = Intent("android.search.action.GLOBAL_SEARCH").setPackage(GOOGLE_APP)

    private fun defaultBrowser(context: Context): String? {
        val info = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.MATCH_DEFAULT_ONLY,
        ) ?: return null
        // "android" is the chooser: no default browser is set.
        return info.activityInfo?.packageName?.takeIf { it != "android" }
    }

    private fun resolves(context: Context, intent: Intent): Boolean =
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null

    private fun startIfResolves(context: Context, intent: Intent, options: android.os.Bundle? = null): Boolean {
        if (!resolves(context, intent)) return false
        return try {
            context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Can't start $intent", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to start $intent", e)
            false
        }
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
