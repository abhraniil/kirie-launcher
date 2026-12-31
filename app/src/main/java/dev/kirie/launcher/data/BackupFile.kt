package dev.kirie.launcher.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.IOException

/** Why a backup couldn't be saved or read: [message] is for the person, the cause for whoever helps them. */
class BackupProblem(override val message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** The cause in one line, short enough to read out or copy from a screenshot. */
    val detail: String? = cause?.let { "${it.javaClass.simpleName}: ${it.message.orEmpty()}".take(200) }
}

/** Puts a backup's text into a file. */
object BackupFile {
    private const val TAG = "KirieBackup"
    const val MIME = "application/json"

    /** Where a backup ended up. */
    enum class Saved { PICKED, DOWNLOADS }

    /**
     * Saves [text] to the [picked] file. When nothing could be picked (the phone has no file
     * picker) or that place can't be written, it goes to Downloads as [name] instead.
     * Throws a [BackupProblem] when neither works. Call off the main thread.
     */
    fun save(context: Context, picked: Uri?, name: String, text: String): Saved {
        val failure = if (picked == null) null else try {
            write(context.contentResolver, picked, text)
            return Saved.PICKED
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save to $picked", e)
            e
        }
        try {
            saveToDownloads(context, name, text)
            return Saved.DOWNLOADS
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save to Downloads", e)
            throw BackupProblem("Kirie couldn't write the file. Check that your phone has free space, or pick another folder.", failure ?: e)
        }
    }

    /** Writes [text] to [uri] and reads it back, so "saved" is only said about a file that can be restored. */
    internal fun write(resolver: ContentResolver, uri: Uri, text: String) {
        val bytes = text.toByteArray()
        // "wt" empties the file first, but not every storage app knows it; some only take "rwt" or "w".
        var failure: Exception? = null
        val opened = listOf("wt", "rwt", "w").any { mode ->
            try {
                val out = resolver.openOutputStream(uri, mode) ?: throw IOException("No stream for mode $mode")
                out.use { it.write(bytes) }
                true
            } catch (e: Exception) {
                if (failure == null) failure = e
                false
            }
        }
        if (!opened) throw failure ?: IOException("Couldn't open the file")
        // A place that can be written but not read (some cloud folders) can't be checked: that is fine.
        val back = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        if (back != null && !back.contentEquals(bytes)) throw IOException("The file holds ${back.size} of ${bytes.size} bytes")
    }

    /** Writes over [previous], an earlier file of Kirie's in Downloads, or makes a new one as [name]. */
    fun replaceInDownloads(context: Context, previous: Uri?, name: String, text: String): Uri {
        if (previous != null) {
            try {
                write(context.contentResolver, previous, text)
                return previous
            } catch (e: Exception) {
                Log.w(TAG, "The earlier backup file is gone", e)
            }
        }
        return saveToDownloads(context, name, text)
    }

    private fun saveToDownloads(context: Context, name: String, text: String): Uri {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Android 8 and 9 want a storage permission for this, which Kirie doesn't ask for.
            throw IOException("Downloads needs Android 10")
        }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, MIME)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("Downloads refused the file")
        try {
            write(resolver, uri, text)
            return uri
        } catch (e: Exception) {
            // No half-written file left behind.
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }
}
