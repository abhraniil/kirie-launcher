package dev.kirie.launcher.icons

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Rendered app icons kept as PNG files, so a cold start decodes each icon (about a millisecond)
 * instead of drawing it again through the icon pack, shape and theme (about ten).
 *
 * A file is found by a hash of everything that decides how the icon looks ([signature]): the app
 * and its installed APK (which changes path on every update), the icon size, shape, pack, theme,
 * the app's own icon edit, and the phone's own icon mask. Any change gives a new name, so a stale
 * icon is never shown; files no longer used are deleted after each full load ([keepOnly]).
 */
class IconDiskCache(context: Context) {
    private val dir = File(context.cacheDir, "icons").apply { mkdirs() }
    private val used = ConcurrentHashMap.newKeySet<String>()

    /** The phone's own adaptive-icon mask: a Pixel "icon shape" change must redraw icons too. */
    val systemMask: String = runCatching {
        val id = Resources.getSystem().getIdentifier("config_icon_mask", "string", "android")
        if (id == 0) "" else Resources.getSystem().getString(id)
    }.getOrDefault("")

    /** Notes that the icon with this [signature] is still in use, so [keepOnly] keeps its file. */
    fun markUsed(signature: String) {
        used += nameOf(signature)
    }

    fun read(signature: String): Bitmap? {
        val name = nameOf(signature)
        used += name
        val file = File(dir, name)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
        }.getOrNull()
    }

    fun write(signature: String, bitmap: Bitmap) {
        val name = nameOf(signature)
        used += name
        val tmp = File(dir, "$name.tmp")
        runCatching {
            tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!tmp.renameTo(File(dir, name))) tmp.delete()
        }.onFailure {
            Log.w(TAG, "Can't save icon", it)
            tmp.delete()
        }
    }

    /** Starts counting which files the next full load uses. */
    fun beginLoad() = used.clear()

    /** Deletes every icon file the last full load didn't use (old versions, old styles, removed apps). */
    fun keepOnly() {
        val keep = used.toSet()
        dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    companion object {
        private const val TAG = "KirieIconCache"
        /** Bump when IconRenderer's drawing changes, so old files aren't reused. */
        const val RENDER_VERSION = 2

        fun nameOf(signature: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest(signature.toByteArray())
            return digest.joinToString("") { "%02x".format(it) } + ".png"
        }

        /** Everything that decides how one icon looks, as one string. */
        fun signature(
            key: String,
            apk: String,
            apkModified: Long,
            sizePx: Int,
            shape: String,
            pack: String,
            packModified: Long,
            /** The icon style with its colours (see [IconDress]). */
            dress: String,
            onWallpaper: Boolean,
            override: String,
            mask: String,
        ): String = listOf(RENDER_VERSION, key, apk, apkModified, sizePx, shape, pack, packModified, dress, onWallpaper, override, mask).joinToString("|")
    }
}
