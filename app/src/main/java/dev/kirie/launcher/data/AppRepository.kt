package dev.kirie.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Keeps the list of launchable apps for every user profile up to date,
 * using [LauncherApps] (the API Android provides for launchers).
 *
 * Icons go through [IconProvider], the hook where icon packs will plug in later.
 */
class AppRepository(
    private val context: Context,
    scope: CoroutineScope,
    private val iconProvider: IconProvider = SystemIconProvider,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _removedPackages = MutableSharedFlow<RemovedPackage>(extraBufferCapacity = 16)
    /** Emits when a package is uninstalled, so the home layout can drop its icons. */
    val removedPackages: SharedFlow<RemovedPackage> = _removedPackages.asSharedFlow()

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val iconSizePx = (context.resources.displayMetrics.density * ICON_BITMAP_DP).roundToInt()

    private val reloadRequests = MutableSharedFlow<Unit>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            forgetIcons(packageName, user)
            _removedPackages.tryEmit(RemovedPackage(packageName, serialOf(user)))
            requestReload()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            forgetIcons(packageName, user)
            requestReload()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            forgetIcons(packageName, user)
            requestReload()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            packageNames.forEach { forgetIcons(it, user) }
            requestReload()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            requestReload()
        }
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        scope.launch(Dispatchers.Default) {
            reloadRequests.collectLatest {
                _apps.value = loadAll()
                _loaded.value = true
            }
        }
        requestReload()
    }

    fun requestReload() {
        reloadRequests.tryEmit(Unit)
    }

    /** Call when the owning scope ends. */
    fun close() {
        launcherApps.unregisterCallback(callback)
    }

    fun keyOf(component: ComponentName, user: UserHandle): String =
        "${component.flattenToString()}#${serialOf(user)}"

    fun serialOf(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    private fun loadAll(): List<AppInfo> {
        val collator = Collator.getInstance()
        return userManager.userProfiles.flatMap { user ->
            val activities = try {
                launcherApps.getActivityList(null, user)
            } catch (e: SecurityException) {
                Log.w(TAG, "Can't list apps for $user", e)
                emptyList()
            }
            activities
                .filter { it.componentName.packageName != context.packageName }
                .map { toAppInfo(it, user) }
        }.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    private fun toAppInfo(info: LauncherActivityInfo, user: UserHandle): AppInfo {
        val key = keyOf(info.componentName, user)
        val icon = iconCache.getOrPut(key) {
            iconProvider.iconFor(context, info).toBitmap(iconSizePx, iconSizePx).asImageBitmap()
        }
        return AppInfo(
            key = key,
            label = info.label?.toString().orEmpty().ifBlank { info.componentName.packageName },
            component = info.componentName,
            user = user,
            icon = icon,
            isSystemApp = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            installedAt = info.firstInstallTime,
        )
    }

    private fun forgetIcons(packageName: String, user: UserHandle) {
        val suffix = "#${serialOf(user)}"
        iconCache.keys.removeAll { it.startsWith("$packageName/") && it.endsWith(suffix) }
    }

    data class RemovedPackage(val packageName: String, val userSerial: Long)

    companion object {
        private const val TAG = "KirieApps"
        /** Icons are rendered once at this size and scaled down for display. */
        private const val ICON_BITMAP_DP = 80
    }
}
