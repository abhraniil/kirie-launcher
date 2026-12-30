package dev.kirie.launcher.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import dev.kirie.launcher.ui.legal.AccessConsentActivity
import android.net.Uri
import android.os.Process
import android.provider.Settings
import android.util.Log

/**
 * Which apps were used most lately, from Android's usage statistics. Needs "Usage access",
 * which only the person can turn on (in system settings); Kirie asks only when they choose
 * "Fill with my most-used apps".
 */
object MostUsedApps {
    private const val DAYS = 28L

    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Explains what Kirie reads and, if agreed, opens Usage access. */
    fun openAccessSettings(context: Context) = AccessConsentActivity.ask(context, AccessConsentActivity.Access.USAGE)

    /** Opens the system's Usage access screen, on Kirie's own switch where the phone supports it. */
    fun showAccessSettings(context: Context) {
        val own = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        val list = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        for (intent in listOf(own, list)) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: Exception) {
                // Some phones only open the list; try that next.
            }
        }
    }

    /** Package → milliseconds in the foreground over the last four weeks. Empty without access. */
    fun ranked(context: Context): Map<String, Long> {
        if (!hasAccess(context)) return emptyMap()
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val end = System.currentTimeMillis()
        // The old home app spends the most time in front of all; it doesn't belong on the home screen.
        val homeApps = try {
            context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                .mapTo(HashSet()) { it.activityInfo.packageName }
        } catch (e: Exception) {
            emptySet()
        }
        return try {
            usm.queryAndAggregateUsageStats(end - DAYS * 24 * 60 * 60 * 1000, end)
                .mapValues { it.value.totalTimeInForeground }
                .filter { (pkg, time) -> time > 0 && pkg !in homeApps }
        } catch (e: Exception) {
            Log.w("KirieMostUsed", "Usage stats failed", e)
            emptyMap()
        }
    }
}
