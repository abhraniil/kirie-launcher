package dev.kirie.launcher.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** The song Now playing showed last, for when its player has stopped or gone. */
data class LastTrack(val packageName: String, val title: String, val artist: String, val art: Bitmap?)

/** Keeps [LastTrack] in memory and in the cache, so it outlasts Kirie being closed but is never backed up. */
object LastTracks {
    @Volatile
    var current: LastTrack? = null
        private set

    /** Records what is on. Players drop the cover just before they stop, so the same song keeps the one it had. */
    fun see(packageName: String, title: String, artist: String, art: Bitmap?): LastTrack {
        val before = current?.takeIf { it.packageName == packageName && it.title == title && it.artist == artist }
        return LastTrack(packageName, title, artist, art ?: before?.art).also { current = it }
    }

    @Synchronized
    fun save(context: Context, track: LastTrack) {
        // A newer song has come along meanwhile: its own save writes it.
        if (track !== current) return
        try {
            val cover = File(context.cacheDir, COVER)
            val art = track.art
            if (art == null) cover.delete() else cover.outputStream().use { small(art).compress(Bitmap.CompressFormat.PNG, 100, it) }
            DataOutputStream(File(context.cacheDir, WORDS).outputStream()).use {
                it.writeUTF(track.packageName)
                it.writeUTF(track.title.take(MAX_CHARS))
                it.writeUTF(track.artist.take(MAX_CHARS))
            }
        } catch (e: Exception) {
            Log.w("KirieMedia", "Couldn't keep the last song", e)
        }
    }

    @Synchronized
    fun load(context: Context): LastTrack? {
        current?.let { return it }
        val words = File(context.cacheDir, WORDS)
        if (!words.exists()) return null
        return try {
            DataInputStream(words.inputStream()).use {
                val cover = File(context.cacheDir, COVER)
                LastTrack(it.readUTF(), it.readUTF(), it.readUTF(), if (cover.exists()) BitmapFactory.decodeFile(cover.path) else null)
            }.also { current = it }
        } catch (e: Exception) {
            null
        }
    }

    /** For tests: as after Kirie was closed. */
    internal fun forget() {
        current = null
    }

    private fun small(art: Bitmap): Bitmap {
        // Hardware bitmaps can't be scaled; copy those first.
        val soft = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
        val longest = maxOf(soft.width, soft.height)
        if (longest <= MAX_SIDE) return soft
        return Bitmap.createScaledBitmap(soft, maxOf(1, soft.width * MAX_SIDE / longest), maxOf(1, soft.height * MAX_SIDE / longest), true)
    }

    private const val COVER = "last_song_cover.png"
    private const val WORDS = "last_song"
    private const val MAX_SIDE = 384
    private const val MAX_CHARS = 500
}
