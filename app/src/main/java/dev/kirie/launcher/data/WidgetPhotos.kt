package dev.kirie.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import dev.kirie.launcher.system.WallpaperSetter
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.max

/** The pictures of Photo widgets: copies in Kirie's own files, so they stay when the original moves. */
object WidgetPhotos {
    /** Plenty for a widget as wide as the screen. */
    private const val MAX_SIDE = 1080

    private val legacyId = Regex("[A-Za-z0-9_-]{1,128}")

    internal fun photoName(id: String): String = MessageDigest.getInstance("SHA-256")
        .digest(id.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) } + ".jpg"

    private fun file(context: Context, id: String): File {
        val directory = File(context.filesDir, "widget-photos")
        val target = File(directory, photoName(id))
        if (!target.exists() && legacyId.matches(id)) {
            val previous = File(directory, "$id.jpg")
            if (previous.isFile && !previous.renameTo(target)) return previous
        }
        return target
    }

    /** Copies the picked photo for widget [id]. False if it can't be read. Not for the main thread. */
    fun save(context: Context, id: String, uri: Uri): Boolean = runCatching {
        val photo = WallpaperSetter.load(context, uri, MAX_SIDE)
        val scale = MAX_SIDE.toFloat() / max(photo.width, photo.height)
        val small = if (scale >= 1f) photo else Bitmap.createScaledBitmap(photo, (photo.width * scale).toInt().coerceAtLeast(1), (photo.height * scale).toInt().coerceAtLeast(1), true)
        saveBitmap(context, id, small)
        true
    }.getOrDefault(false)

    @Synchronized
    private fun saveBitmap(context: Context, id: String, photo: Bitmap) {
        val file = AtomicFile(file(context, id))
        val out = file.startWrite()
        try {
            if (!photo.compress(Bitmap.CompressFormat.JPEG, 90, out)) throw IOException("Couldn't encode widget photo")
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    /** Null when there is none (also after a restore: a backup has no pictures). */
    @Synchronized
    fun load(context: Context, id: String): Bitmap? = try {
        AtomicFile(file(context, id)).openRead().use { BitmapFactory.decodeStream(it) }
    } catch (_: IOException) {
        null
    }

    @Synchronized
    fun remove(context: Context, id: String) { AtomicFile(file(context, id)).delete() }
}
