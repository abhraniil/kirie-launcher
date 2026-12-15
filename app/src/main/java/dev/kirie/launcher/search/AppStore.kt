package dev.kirie.launcher.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * Finds where "look for an app called X" should go: the phone's own app store
 * (Play Store, Galaxy Store, F-Droid… whatever answers `market://`), or Google Play's
 * web page when no store app is installed.
 */
object AppStore {

    data class Target(val intent: Intent, val label: String)

    fun find(context: Context, query: String): Target {
        val q = Uri.encode(query)
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$q&c=apps"))
        val pm = context.packageManager
        val store = runCatching { pm.resolveActivity(market, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull()
        // With several stores Android returns its chooser ("android"/ResolverActivity): keep the
        // generic wording then and let the person pick.
        if (store != null && store.activityInfo.packageName != "android") {
            return Target(market, store.loadLabel(pm).toString())
        }
        if (store != null) return Target(market, "App store")
        return Target(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$q&c=apps")), "Google Play on the web")
    }
}
