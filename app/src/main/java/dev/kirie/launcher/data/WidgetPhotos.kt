package dev.kirie.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dev.kirie.launcher.system.WallpaperSetter
import java.io.File
import kotlin.math.max

/** The pictures of Photo widgets: copies in Kirie's own files, so they stay when the original moves. */
object WidgetPhotos {
    /** Plenty for a widget as wide as the screen. */
    private const val MAX_SIDE = 1080

    private fun file(context: Context, id: String) = File(File(context.filesDir, "widget-photos"), "$id.jpg")

    /** Copies the picked photo for widget [id]. False if it can't be read. Not for the main thread. */
    fun save(context: Context, id: String, uri: Uri): Boolean = runCatching {
        val photo = WallpaperSetter.load(context, uri, MAX_SIDE)
        val scale = MAX_SIDE.toFloat() / max(photo.width, photo.height)
        val small = if (scale >= 1f) photo else Bitmap.createScaledBitmap(photo, (photo.width * scale).toInt().coerceAtLeast(1), (photo.height * scale).toInt().coerceAtLeast(1), true)
        val target = file(context, id)
        target.parentFile?.mkdirs()
        // Written beside the old one first, so a full disk doesn't cost the picture that was there.
        val draft = File(target.path + ".new")
        val written = draft.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        written && draft.renameTo(target)
    }.getOrDefault(false)

    /** Null when there is none (also after a restore: a backup has no pictures). */
    fun load(context: Context, id: String): Bitmap? = file(context, id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    fun remove(context: Context, id: String) { file(context, id).delete() }
}
