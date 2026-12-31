package dev.kirie.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.kirie.launcher.icons.IconDress
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.search.SearchRank
import kotlin.math.roundToInt

/** An app shortcut as Kirie shows it (in a long-press menu or on the home screen). */
@Immutable
data class AppShortcut(
    val packageName: String,
    val id: String,
    val user: UserHandle,
    val label: String,
    val icon: ImageBitmap?,
    val enabled: Boolean,
)

/**
 * App shortcuts ("New message", "Navigate home"…) through [LauncherApps]. Android only gives
 * shortcuts to the default home app, so every call quietly returns nothing otherwise.
 */
class ShortcutRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val iconPx = (context.resources.displayMetrics.density * 48).roundToInt()

    fun hasPermission(): Boolean = try {
        launcherApps.hasShortcutHostPermission()
    } catch (e: Exception) {
        false
    }

    /** The shortcuts an app offers in its menu, best first (at most [limit]). */
    fun forApp(app: AppInfo, limit: Int = 4): List<AppShortcut> {
        if (!hasPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.packageName)
            .setActivity(app.component)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        return query(query, app.user)
            .sortedWith(compareBy<ShortcutInfo>({ !it.isDeclaredInManifest }, { it.rank }))
            .take(limit)
            .map { it.toAppShortcut() }
    }

    /**
     * Every app's shortcuts whose name contains [query] (for search). Shortcuts of [hidden]
     * packages are left out.
     */
    fun search(query: String, hidden: Set<Pair<String, Long>>, limit: Int = 4): List<AppShortcut> {
        val q = query.trim()
        if (q.length < 2 || !hasPermission()) return emptyList()
        val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
        return userManager.userProfiles.asSequence()
            .flatMap { user -> query(LauncherApps.ShortcutQuery().setQueryFlags(flags), user).asSequence() }
            .filter { it.isEnabled && (it.`package` to serialOf(it.userHandle)) !in hidden }
            .mapNotNull { info ->
                val rank = listOfNotNull(info.shortLabel, info.longLabel).mapNotNull { SearchRank.of(it.toString(), q) }.minOrNull()
                // No guessing at typos here: with every app's shortcuts to pick from, it only adds noise.
                rank?.takeIf { it < SearchRank.TYPO }?.let { info to it }
            }
            .sortedBy { it.second }
            .map { it.first }
            // Some apps publish the same shortcut twice, once built in and once while running.
            .distinctBy { Triple(it.`package`, it.userHandle, (it.shortLabel ?: it.longLabel ?: it.id).toString().lowercase()) }
            .take(limit)
            .map { it.toAppShortcut() }
            .toList()
    }

    /** Pinned shortcuts by id, for drawing them on the home screen. */
    fun pinned(packageName: String, ids: List<String>, user: UserHandle): List<AppShortcut> {
        if (!hasPermission() || ids.isEmpty()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(packageName)
            .setShortcutIds(ids)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        return query(query, user).map { it.toAppShortcut(onWallpaper = true) }
    }

    fun start(packageName: String, id: String, user: UserHandle): Boolean = try {
        launcherApps.startShortcut(packageName, id, null, null, user)
        true
    } catch (e: Exception) {
        Log.w(TAG, "Can't start shortcut $packageName/$id", e)
        false
    }

    /** Pins one more shortcut of [packageName], keeping the ones already pinned. */
    fun pin(packageName: String, id: String, user: UserHandle) = changePins(packageName, user) { it + id }

    fun unpin(packageName: String, id: String, user: UserHandle) = changePins(packageName, user) { it - id }

    private fun changePins(packageName: String, user: UserHandle, change: (Set<String>) -> Set<String>) {
        if (!hasPermission()) return
        try {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(packageName)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            val current = query(query, user).map { it.id }.toSet()
            launcherApps.pinShortcuts(packageName, change(current).toList(), user)
        } catch (e: Exception) {
            Log.w(TAG, "Can't change pins of $packageName", e)
        }
    }

    fun userForSerial(serial: Long): UserHandle? = userManager.getUserForSerialNumber(serial)

    fun serialOf(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    private fun query(query: LauncherApps.ShortcutQuery, user: UserHandle): List<ShortcutInfo> = try {
        launcherApps.getShortcuts(query, user).orEmpty()
    } catch (e: Exception) {
        // SecurityException when Kirie isn't the default home app; IllegalStateException when the user is locked.
        emptyList()
    }

    /** Shape and style from settings, so shortcut icons match app icons. */
    @Volatile var style: () -> Pair<IconShape, IconDress> = { IconShape.SYSTEM to IconDress() }

    private fun iconOf(info: ShortcutInfo, onWallpaper: Boolean): ImageBitmap? = try {
        val (shape, dress) = style()
        launcherApps.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi)?.let { d ->
            // Plain bitmaps (Chrome's web shortcuts, for one) are set on a paper plate in the icon
            // shape like legacy app icons, instead of showing as a bare square.
            val s = if (shape == IconShape.SYSTEM && d !is android.graphics.drawable.AdaptiveIconDrawable) IconShape.CIRCLE else shape
            IconRenderer.render(d, iconPx, s, dress, onWallpaper = onWallpaper)
        }?.asImageBitmap()
    } catch (e: Exception) {
        null
    }

    private fun ShortcutInfo.toAppShortcut(onWallpaper: Boolean = false) = AppShortcut(
        packageName = `package`,
        id = id,
        user = userHandle,
        label = (shortLabel ?: longLabel ?: id).toString(),
        icon = iconOf(this, onWallpaper),
        enabled = isEnabled,
    )

    private companion object {
        const val TAG = "KirieShortcuts"
    }
}
