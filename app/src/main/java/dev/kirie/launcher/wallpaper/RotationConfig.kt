package dev.kirie.launcher.wallpaper

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** Where rotating wallpapers come from. */
enum class RotationSource { FOLDER, LINK }

/** Which screens a rotated wallpaper goes on. */
enum class RotationTarget(val home: Boolean, val lock: Boolean) { HOME(true, false), LOCK(false, true), BOTH(true, true) }

/**
 * The wallpaper rotation setup: a folder on the phone or a web link, how often to change, and
 * how to show each photo.
 *
 * Kept in its own small store rather than in LauncherSettings: the background worker reads it
 * without starting the launcher's DataStore, and a folder permission can't be carried over in a
 * backup anyway.
 */
data class RotationConfig(
    val enabled: Boolean = false,
    val source: RotationSource = RotationSource.FOLDER,
    /** The folder's tree URI from the system folder picker, with a persisted read grant. */
    val folderUri: String = "",
    val folderName: String = "",
    /** An image URL, or a page, feed or JSON list that links images. */
    val link: String = "",
    val intervalMinutes: Int = 60,
    val target: RotationTarget = RotationTarget.BOTH,
    val shuffle: Boolean = true,
    /** Whole photo on a blurred backdrop instead of filling (and cropping to) the screen. */
    val wholePhoto: Boolean = false,
    /** For links: only download on Wi-Fi (unmetered networks). */
    val wifiOnly: Boolean = true,
) {
    val hasSource: Boolean
        get() = when (source) {
            RotationSource.FOLDER -> folderUri.isNotEmpty()
            RotationSource.LINK -> link.isNotBlank()
        }

    companion object {
        /** Android runs periodic work at most every 15 minutes, so that is the shortest choice. */
        val INTERVALS = listOf(15, 30, 60, 180, 360, 720, 1440)
    }
}

/** What the last change did, for the status line in settings. */
data class RotationStatus(
    val lastChangedAt: Long = 0L,
    /** The last photo used (a document or image URL), so the next pick can avoid it. */
    val lastKey: String = "",
    /** How many photos the source held at the last change. */
    val photoCount: Int = 0,
    /** Why the last attempt failed, or "" if it worked. */
    val error: String = "",
)

class RotationStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE)

    fun config(): RotationConfig {
        val d = RotationConfig()
        return RotationConfig(
            enabled = prefs.getBoolean(K_ENABLED, d.enabled),
            source = enumOr(prefs.getString(K_SOURCE, null), d.source),
            folderUri = prefs.getString(K_FOLDER, d.folderUri) ?: "",
            folderName = prefs.getString(K_FOLDER_NAME, d.folderName) ?: "",
            link = prefs.getString(K_LINK, d.link) ?: "",
            intervalMinutes = prefs.getInt(K_INTERVAL, d.intervalMinutes).takeIf { it in RotationConfig.INTERVALS } ?: d.intervalMinutes,
            target = enumOr(prefs.getString(K_TARGET, null), d.target),
            shuffle = prefs.getBoolean(K_SHUFFLE, d.shuffle),
            wholePhoto = prefs.getBoolean(K_WHOLE, d.wholePhoto),
            wifiOnly = prefs.getBoolean(K_WIFI, d.wifiOnly),
        )
    }

    fun status() = RotationStatus(
        lastChangedAt = prefs.getLong(K_LAST_AT, 0L),
        lastKey = prefs.getString(K_LAST_KEY, "") ?: "",
        photoCount = prefs.getInt(K_COUNT, 0),
        error = prefs.getString(K_ERROR, "") ?: "",
    )

    fun saveConfig(c: RotationConfig) {
        prefs.edit()
            .putBoolean(K_ENABLED, c.enabled)
            .putString(K_SOURCE, c.source.name)
            .putString(K_FOLDER, c.folderUri)
            .putString(K_FOLDER_NAME, c.folderName)
            .putString(K_LINK, c.link)
            .putInt(K_INTERVAL, c.intervalMinutes)
            .putString(K_TARGET, c.target.name)
            .putBoolean(K_SHUFFLE, c.shuffle)
            .putBoolean(K_WHOLE, c.wholePhoto)
            .putBoolean(K_WIFI, c.wifiOnly)
            .apply()
    }

    fun recordSuccess(key: String, count: Int, at: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(K_LAST_AT, at).putString(K_LAST_KEY, key).putInt(K_COUNT, count).putString(K_ERROR, "").apply()
    }

    fun recordError(message: String) {
        prefs.edit().putString(K_ERROR, message).apply()
    }

    /** Emits the config and status now and after every change (from settings or the worker). */
    fun changes(): Flow<Pair<RotationConfig, RotationStatus>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(config() to status()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(config() to status())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default

    private companion object {
        const val K_ENABLED = "enabled"
        const val K_SOURCE = "source"
        const val K_FOLDER = "folder_uri"
        const val K_FOLDER_NAME = "folder_name"
        const val K_LINK = "link"
        const val K_INTERVAL = "interval_minutes"
        const val K_TARGET = "target"
        const val K_SHUFFLE = "shuffle"
        const val K_WHOLE = "whole_photo"
        const val K_WIFI = "wifi_only"
        const val K_LAST_AT = "last_changed_at"
        const val K_LAST_KEY = "last_key"
        const val K_COUNT = "photo_count"
        const val K_ERROR = "error"
    }
}
