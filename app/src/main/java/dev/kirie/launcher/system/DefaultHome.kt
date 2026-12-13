package dev.kirie.launcher.system

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/**
 * Whether Kirie is the phone's home app, and how to ask to become it. A "Not now" on the
 * prompt snoozes it for a few days, so Kirie doesn't nag every time it opens.
 */
object DefaultHome {
    private const val PREFS = "default_home"
    private const val SNOOZED_UNTIL = "snoozed_until"
    private const val SNOOZE_MS = 3L * 24 * 60 * 60 * 1000

    fun isDefault(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) return roles.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun shouldPrompt(context: Context): Boolean =
        !isDefault(context) && System.currentTimeMillis() >= prefs(context).getLong(SNOOZED_UNTIL, 0L)

    fun snooze(context: Context) {
        prefs(context).edit().putLong(SNOOZED_UNTIL, System.currentTimeMillis() + SNOOZE_MS).apply()
    }

    /** The system "choose home app" dialog on Android 10+, or the home app settings page before that. */
    fun requestIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
        }
        return settingsIntent()
    }

    /** Settings > Apps > Default apps > Home app, for when the dialog can't be shown. */
    fun settingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
