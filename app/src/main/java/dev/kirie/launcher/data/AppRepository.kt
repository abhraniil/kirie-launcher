package dev.kirie.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import dev.kirie.launcher.icons.IconDiskCache
import dev.kirie.launcher.icons.IconDress
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconRenderer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.Collator
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Keeps the list of launchable apps for every user profile up to date,
 * using [LauncherApps] (the API Android provides for launchers).
 *
 * Icons go through the chosen icon pack, icon shape and icon style (see [IconRenderer]),
 * and each app's own rename or icon from [AppOverride].
 */
class AppRepository(
    private val context: Context,
    scope: CoroutineScope,
    iconConfig: Flow<IconConfig>,
    overrides: Flow<Map<String, AppOverride>>,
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
    /** The icons for right on the wallpaper, when the style has other ones there. */
    private val homeIconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val diskCache = IconDiskCache(context)
    private val packs = ConcurrentHashMap<String, IconPack>()
    @Volatile private var config = IconConfig()
    @Volatile private var overrideMap: Map<String, AppOverride> = emptyMap()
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
        // Redraw every icon when the pack, shape or theme changes; only the changed apps when
        // a single app is edited.
        scope.launch(Dispatchers.Default) {
            combine(iconConfig.distinctUntilChanged(), overrides.distinctUntilChanged()) { c, o -> c to o }
                .collect { (c, o) ->
                    if (c != config) {
                        if (c.pack != config.pack) packs.clear()
                        iconCache.clear()
                        homeIconCache.clear()
                    } else {
                        (o.keys + overrideMap.keys).filter { o[it] != overrideMap[it] }.forEach {
                            iconCache.remove(it)
                            homeIconCache.remove(it)
                        }
                    }
                    config = c
                    overrideMap = o
                    requestReload()
                }
        }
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

    private suspend fun loadAll(): List<AppInfo> {
        val started = SystemClock.elapsedRealtime()
        diskCache.beginLoad()
        val collator = Collator.getInstance()
        val activities = userManager.userProfiles.flatMap { user ->
            val list = try {
                launcherApps.getActivityList(null, user)
            } catch (e: SecurityException) {
                Log.w(TAG, "Can't list apps for $user", e)
                emptyList()
            }
            // Kirie's only own entry is the "Kirie Settings" icon, which is meant to show here.
            list.map { it to user }
        }
        // Parse the icon pack once up front, rather than in several threads at the same time.
        config.pack.takeIf { it.isNotEmpty() }?.let { pack(it) }
        // Drawing icons is most of the start-up work: spread it over the CPU cores, so the
        // home screen and drawer fill in sooner after Kirie starts or the icon style changes.
        val chunk = (activities.size / (Runtime.getRuntime().availableProcessors() * 4)).coerceAtLeast(2)
        val apps = coroutineScope {
            activities.chunked(chunk).map { part ->
                async { part.map { (info, user) -> toAppInfo(info, user) } }
            }.awaitAll().flatten()
        }.sortedWith { a, b -> collator.compare(a.label, b.label) }
        // Only after a complete load is it safe to say which saved icons are no longer needed.
        runCatching { diskCache.keepOnly() }
        Log.i(TAG, "Loaded ${apps.size} apps in ${SystemClock.elapsedRealtime() - started} ms")
        return apps
    }

    private fun toAppInfo(info: LauncherActivityInfo, user: UserHandle): AppInfo {
        val key = keyOf(info.componentName, user)
        val override = overrideMap[key]
        val icon = iconOf(info, user, key, override, onWallpaper = false)
        val homeIcon = if (dressFor(config, override).look == IconLook.GLASS) iconOf(info, user, key, override, onWallpaper = true) else icon
        val defaultLabel = info.label?.toString().orEmpty().ifBlank { info.componentName.packageName }
        return AppInfo(
            key = key,
            label = override?.label?.takeIf { it.isNotBlank() } ?: defaultLabel,
            defaultLabel = defaultLabel,
            component = info.componentName,
            user = user,
            icon = icon,
            isSystemApp = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            installedAt = info.firstInstallTime,
            category = info.applicationInfo.category,
            isWork = user != android.os.Process.myUserHandle(),
            homeIcon = homeIcon,
        )
    }

    private fun iconOf(info: LauncherActivityInfo, user: UserHandle, key: String, override: AppOverride?, onWallpaper: Boolean): ImageBitmap {
        // Worked out even when the icon is already in memory, so its saved file is kept (see keepOnly).
        val signature = runCatching { signatureOf(info, key, override, onWallpaper) }.getOrNull()
        signature?.let { diskCache.markUsed(it) }
        return (if (onWallpaper) homeIconCache else iconCache).getOrPut(key) {
            try {
                val saved = signature?.let { diskCache.read(it) }
                saved?.asImageBitmap() ?: renderIcon(info, user, key, override, config, iconSizePx, onWallpaper).also { bitmap ->
                    if (signature != null) diskCache.write(signature, bitmap)
                }.asImageBitmap()
            } catch (e: Exception) {
                Log.w(TAG, "Icon failed for $key", e)
                info.getBadgedIcon(0).toBitmap(iconSizePx, iconSizePx).asImageBitmap()
            }
        }
    }

    /** The style for one app: none for those that keep their own colours. */
    private fun dressFor(cfg: IconConfig, override: AppOverride?): IconDress = if (override?.plainIcon == true) IconDress() else cfg.dress

    /** [apps] as their icons would be with [cfg], for pictures of a choice. Slow: call off the main thread. */
    fun iconsWith(cfg: IconConfig, apps: List<AppInfo>, sizePx: Int): List<ImageBitmap> = apps.map { app ->
        runCatching {
            val info = launcherApps.getActivityList(app.packageName, app.user).first { it.componentName == app.component }
            renderIcon(info, app.user, app.key, overrideMap[app.key], cfg, sizePx, onWallpaper = true).asImageBitmap()
        }.getOrDefault(app.icon)
    }

    /**
     * What decides how this app's icon looks (see [IconDiskCache]), or null when that can't be told
     * for sure, in which case the icon is simply drawn and not saved.
     */
    private fun signatureOf(info: LauncherActivityInfo, key: String, override: AppOverride?, onWallpaper: Boolean): String? {
        val apk = info.applicationInfo.sourceDir ?: return null
        val cfg = config
        val packName = override?.iconPack?.takeIf { override.iconDrawable != null } ?: cfg.pack
        val packModified = if (packName.isEmpty()) 0L else apkModified(packName) ?: return null
        return IconDiskCache.signature(
            key = key,
            apk = apk,
            apkModified = File(apk).lastModified(),
            sizePx = iconSizePx,
            shape = cfg.shape.name,
            pack = cfg.pack + "/" + packName,
            packModified = packModified,
            dress = dressFor(cfg, override).toString(),
            onWallpaper = onWallpaper,
            override = override?.let { "${it.iconPack}/${it.iconDrawable}" } ?: "",
            mask = diskCache.systemMask,
        )
    }

    private fun apkModified(packageName: String): Long? = runCatching {
        @Suppress("DEPRECATION")
        val ai = context.packageManager.getApplicationInfo(packageName, 0)
        File(ai.sourceDir).lastModified() + ai.sourceDir.hashCode()
    }.getOrNull()

    private fun pack(packageName: String): IconPack? =
        packs[packageName] ?: IconPack.load(context, packageName)?.also { packs[packageName] = it }

    /** Loads an icon pack (cached) for the icon picker. Call off the main thread. */
    fun iconPack(packageName: String): IconPack? = pack(packageName)

    private fun renderIcon(info: LauncherActivityInfo, user: UserHandle, key: String, override: AppOverride?, cfg: IconConfig, sizePx: Int, onWallpaper: Boolean): android.graphics.Bitmap {
        val density = context.resources.displayMetrics.densityDpi
        var fromPack = false
        var drawable: Drawable? = null
        if (override?.iconPack != null && override.iconDrawable != null) {
            drawable = pack(override.iconPack)?.drawable(override.iconDrawable, density)
            fromPack = drawable != null
        }
        if (drawable == null && cfg.pack.isNotEmpty()) {
            val p = pack(cfg.pack)
            drawable = p?.iconFor(info.componentName, density)
            if (drawable == null && p != null && p.themesOthers) {
                drawable = p.restyle(info.getIcon(density), sizePx, density, key.hashCode())
            }
            fromPack = drawable != null
        }
        val base = drawable ?: info.getIcon(density)
        var bitmap = if (fromPack) IconRenderer.render(base, sizePx, cfg.shape, wrapLegacy = false)
        else IconRenderer.render(base, sizePx, cfg.shape, dressFor(cfg, override), onWallpaper = onWallpaper)
        if (user != android.os.Process.myUserHandle()) {
            // Work-profile badge on top of whatever icon was chosen.
            val badged = context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, bitmap), user)
            bitmap = badged.toBitmap(sizePx, sizePx)
        }
        return bitmap
    }

    private fun forgetIcons(packageName: String, user: UserHandle) {
        val suffix = "#${serialOf(user)}"
        listOf(iconCache, homeIconCache).forEach { cache -> cache.keys.removeAll { it.startsWith("$packageName/") && it.endsWith(suffix) } }
    }

    /** What decides how icons look. */
    data class IconConfig(
        val pack: String = "",
        val shape: IconShape = IconShape.SYSTEM,
        val dress: IconDress = IconDress(),
    )

    data class RemovedPackage(val packageName: String, val userSerial: Long)

    companion object {
        private const val TAG = "KirieApps"
        /** Icons are rendered once at this size and scaled down for display. */
        private const val ICON_BITMAP_DP = 80
    }
}
