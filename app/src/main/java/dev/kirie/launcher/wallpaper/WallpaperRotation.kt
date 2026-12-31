package dev.kirie.launcher.wallpaper

import dev.kirie.launcher.billing.Ultimate
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.kirie.launcher.system.WallpaperSetter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

/**
 * Changes the wallpaper on a timer, from a folder on the phone or from a web link.
 *
 * WorkManager runs [RotationWorker] every [RotationConfig.intervalMinutes]; it survives reboots
 * and Android batches it with other work to save battery, so a change can come a few minutes
 * late. Each photo goes through the same renderer as Kirie's wallpaper editor
 * ([WallpaperSetter.render]): an exact screen-size bitmap, so Android doesn't zoom or crop it.
 */
object WallpaperRotation {
    private const val PERIODIC = "kirie-wallpaper-rotation"
    const val NOW = "kirie-wallpaper-now"

    /** Photos smaller than this on their short side are icons or thumbnails, not wallpapers. */
    private const val MIN_SIDE = 320
    private const val MAX_DOWNLOAD = 64L * 1024 * 1024
    private const val MAX_PAGE = 4 * 1024 * 1024
    private const val MAX_FOLDER_DEPTH = 3
    private const val MAX_FOLDER_FILES = 5000

    private val lock = Mutex()

    /** A problem the user can fix; its message is shown under the setting as is. */
    class RotationException(message: String) : Exception(message)

    /** Starts, updates or stops the timer to match the saved setup. */
    fun reschedule(context: Context) {
        val config = RotationStore(context).config()
        val wm = WorkManager.getInstance(context)
        if (!config.enabled || !config.hasSource) {
            wm.cancelUniqueWork(PERIODIC)
            // A change still waiting (say for Wi-Fi) must not replace what is chosen after this.
            wm.cancelUniqueWork(NOW)
            return
        }
        val minutes = config.intervalMinutes.toLong()
        val request = PeriodicWorkRequestBuilder<RotationWorker>(minutes, TimeUnit.MINUTES)
            .setInitialDelay(minutes, TimeUnit.MINUTES)
            .setConstraints(constraints(config, manual = false))
            .build()
        // UPDATE keeps the current schedule's timing when only the details change.
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Changes the wallpaper as soon as possible (a link waits for a network connection). */
    fun changeNow(context: Context) {
        val config = RotationStore(context).config()
        val request = OneTimeWorkRequestBuilder<RotationWorker>()
            .setInputData(androidx.work.workDataOf(RotationWorker.MANUAL to true))
            .setConstraints(constraints(config, manual = true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }

    private fun constraints(config: RotationConfig, manual: Boolean): Constraints {
        if (config.source != RotationSource.LINK) return Constraints.NONE
        // "Change now" is an explicit ask, so it may use mobile data even when timed changes don't.
        val type = if (config.wifiOnly && !manual) NetworkType.UNMETERED else NetworkType.CONNECTED
        return Constraints.Builder().setRequiredNetworkType(type).build()
    }

    /** Keeps read access to a folder chosen in the system picker, dropping any older folder's. */
    fun takeFolder(context: Context, tree: Uri, previous: String): String {
        val resolver = context.contentResolver
        // The new folder first: if Android refuses it, the old one keeps working.
        resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (previous.isNotEmpty() && previous != tree.toString()) {
            runCatching { resolver.releasePersistableUriPermission(Uri.parse(previous), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return runCatching {
            resolver.query(root, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: tree.lastPathSegment?.substringAfterLast(':')?.ifEmpty { null } ?: "Folder"
    }

    /**
     * Picks the next photo and sets it. Records the result (or the reason it failed) for the
     * status line. Throws [IOException] for network failures worth retrying.
     */
    suspend fun changeWallpaper(context: Context) = lock.withLock {
        // Changing wallpapers is Ultimate's; without it the one that is up stays.
        if (!Ultimate.get(context).owned) return@withLock
        withContext(Dispatchers.IO) {
            val store = RotationStore(context)
            val config = store.config()
            try {
                if (!config.hasSource) throw RotationException("Choose a folder or add a link first.")
                val screen = WallpaperSetter.screenSize(context)
                val maxSide = max(screen.x, screen.y)
                val (key, count, photo) = when (config.source) {
                    RotationSource.FOLDER -> fromFolder(context, config, store.status().lastKey, maxSide)
                    RotationSource.LINK -> fromLink(context, config, store.status().lastKey, maxSide)
                }
                val framing = WallpaperSetter.Framing(mode = if (config.wholePhoto) WallpaperSetter.Mode.FIT else WallpaperSetter.Mode.FILL)
                // Same render as the wallpaper editor (PR 12), including the Android 11+ zoom correction.
                val bitmap = WallpaperSetter.render(photo, screen.x, screen.y, framing, WallpaperSetter.systemZoom())
                // Turned off while the photo was on its way: leave the wallpaper alone.
                ensureActive()
                WallpaperSetter.apply(context, bitmap, config.target.home, config.target.lock)
                store.recordSuccess(key, count)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RotationException) {
                store.recordError(e.message ?: "Couldn't change the wallpaper.")
            } catch (e: IOException) {
                store.recordError("Couldn't download: ${e.message ?: "network error"}")
                throw e
            } catch (e: SecurityException) {
                store.recordError("Kirie lost access to the folder. Choose it again.")
            } catch (e: Exception) {
                store.recordError("Couldn't change the wallpaper (${e.javaClass.simpleName}).")
            }
        }
    }

    private data class Picked(val key: String, val count: Int, val photo: android.graphics.Bitmap)

    private fun fromFolder(context: Context, config: RotationConfig, lastKey: String, maxSide: Int): Picked {
        val tree = Uri.parse(config.folderUri)
        val images = listImages(context, tree)
        if (images.isEmpty()) throw RotationException("No photos in “${config.folderName}”.")
        val keys = images.map { it.first }
        val tried = mutableSetOf<String>()
        var last = lastKey
        // A file that won't decode (damaged, or a format the phone can't read) is skipped.
        repeat(min(3, keys.size)) {
            val id = RotationPicker.nextUntried(keys, lastKey, last, tried, config.shuffle) ?: return@repeat
            tried += id
            last = id
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            val photo = runCatching { WallpaperSetter.load(context, uri, maxSide) }.getOrNull()
            if (photo != null) return Picked(id, keys.size, photo)
        }
        throw RotationException("Couldn't open the photos in “${config.folderName}”.")
    }

    /** Every image in the folder and its subfolders (a few levels deep), sorted by name: (id, name). */
    private fun listImages(context: Context, tree: Uri): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        fun walk(docId: String, depth: Int, path: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            val dirs = mutableListOf<Pair<String, String>>()
            context.contentResolver.query(children, cols, null, null, null)?.use { c ->
                while (c.moveToNext() && out.size < MAX_FOLDER_FILES) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: ""
                    val mime = c.getString(2) ?: ""
                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR -> if (!name.startsWith(".")) dirs += id to name
                        mime.startsWith("image/") -> out += id to "$path$name"
                    }
                }
            }
            if (depth < MAX_FOLDER_DEPTH) dirs.forEach { (id, name) -> walk(id, depth + 1, "$path$name/") }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), 0, "")
        return out.sortedBy { it.second.lowercase() }
    }

    private fun fromLink(context: Context, config: RotationConfig, lastKey: String, maxSide: Int): Picked {
        val link = config.link.trim()
        if (!RotationPicker.isWebLink(link)) throw RotationException("That link isn't a web address. Check it and save it again.")
        val file = File(context.cacheDir, "rotation-download")
        val first = download(link, file)
        if (first.isImage) {
            // A direct image. Sites that serve a random photo at one address give a new one each time.
            val photo = decode(context, file, maxSide) ?: throw RotationException("The link's image is too small or couldn't be opened.")
            return Picked(link, 1, photo)
        }
        val links = RotationPicker.imageLinks(first.text, first.finalUrl)
        if (links.isEmpty()) throw RotationException("No images found at that link.")
        val tried = mutableSetOf<String>()
        var last = lastKey
        // Pages list icons and thumbnails too; try a few until one is wallpaper-sized.
        repeat(min(8, links.size)) {
            val url = RotationPicker.nextUntried(links, lastKey, last, tried, config.shuffle) ?: return@repeat
            tried += url
            last = url
            for (candidate in RotationPicker.variants(url)) {
                val got = runCatching { download(candidate, file) }.getOrNull()
                if (got != null && got.isImage) {
                    decode(context, file, maxSide)?.let { return Picked(url, links.size, it) }
                }
            }
        }
        throw RotationException("The images at that link are too small or couldn't be opened.")
    }

    private class Download(val isImage: Boolean, val text: String, val finalUrl: String)

    /** Fetches [url]: an image is saved to [file]; anything else is returned as text (a page or feed). */
    private fun download(url: String, file: File): Download {
        var current = try {
            URL(url)
        } catch (e: java.net.MalformedURLException) {
            throw RotationException("That doesn't look like a web link.")
        }
        var conn: HttpURLConnection
        var hops = 0
        while (true) {
            if (current.protocol != "https" && current.protocol != "http") throw RotationException("Links must start with https://")
            // Android blocks plain http, so ask for the same address over https instead.
            if (current.protocol == "http") current = URL("https", current.host, current.port.takeIf { it != 80 } ?: -1, current.file)
            conn = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "KirieLauncher/1.0 (Android wallpaper rotation)")
                setRequestProperty("Accept", "image/*, text/html, application/json, application/rss+xml, */*;q=0.5")
            }
            val code = conn.responseCode
            // Follows redirects by hand, since HttpURLConnection won't go from http to https.
            if (code in 300..399 && hops < 5) {
                val location = conn.getHeaderField("Location") ?: break
                conn.disconnect()
                current = URL(current, location)
                hops++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                if (code in 500..599) throw IOException("server error $code")
                // Too many requests: a passing limit, so a timed change tries again a little later.
                if (code == 429) throw IOException("the site is busy (error 429), try again later")
                throw RotationException("The link answered with error $code.")
            }
            break
        }
        try {
            val type = conn.contentType?.lowercase() ?: ""
            val length = conn.contentLengthLong
            if (length > MAX_DOWNLOAD) throw RotationException("That image is too large to download.")
            val looksLikeImage = type.startsWith("image/") ||
                (type.isEmpty() || type.startsWith("application/octet-stream")) && Regex("""\.(jpe?g|png|webp|avif|heic|gif)$""", RegexOption.IGNORE_CASE).containsMatchIn(current.path)
            if (looksLikeImage) {
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_DOWNLOAD) throw RotationException("That image is too large to download.")
                            out.write(buf, 0, n)
                        }
                    }
                }
                return Download(true, "", current.toString())
            }
            val bytes = conn.inputStream.use { input ->
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(32 * 1024)
                while (buf.size() < MAX_PAGE) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    buf.write(chunk, 0, n)
                }
                buf.toByteArray()
            }
            return Download(false, String(bytes, Charsets.UTF_8), current.toString())
        } finally {
            conn.disconnect()
        }
    }

    private fun decode(context: Context, file: File, maxSide: Int): android.graphics.Bitmap? {
        val photo = runCatching { WallpaperSetter.load(context, Uri.fromFile(file), maxSide) }.getOrNull() ?: return null
        return photo.takeIf { min(it.width, it.height) >= MIN_SIDE }
    }
}

/** The background job behind [WallpaperRotation]: one wallpaper change per run. */
class RotationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        WallpaperRotation.changeWallpaper(applicationContext)
        Result.success()
    } catch (e: IOException) {
        // Network trouble: a timed change tries again a little later, but not forever. "Change now"
        // shows the error straight away instead, so the user isn't left waiting on a retry.
        if (!inputData.getBoolean(MANUAL, false) && runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        const val MANUAL = "manual"
    }
}
