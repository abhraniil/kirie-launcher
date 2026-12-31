package dev.kirie.launcher.data.importer

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import dev.kirie.launcher.data.Backup
import dev.kirie.launcher.data.BackupProblem
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipFile

/** What a file picked for import turned out to be. */
sealed interface LayoutFile {
    /** Kirie's own backup: settings, layout and app edits. */
    data class Kirie(val contents: Backup.Contents) : LayoutFile

    /** Another launcher's home screen. */
    data class Other(val layout: ForeignLayout) : LayoutFile

    companion object {
        private const val TAG = "KirieImport"

        /** Far bigger than any real launcher backup; stops a broken or hostile file filling the disk. */
        private const val MAX_BYTES = 64L * 1024 * 1024
        private const val MAX_TEXT = 8L * 1024 * 1024

        /** All the files taken out of one zip together. */
        private const val MAX_UNPACKED = 256L * 1024 * 1024

        /** More entries than any real backup has. */
        private const val MAX_ENTRIES = 2_000

        private const val NOT_A_BACKUP = "This isn't a backup Kirie knows. Pick one from Kirie, Nova, Lawnchair or another launcher."
        private const val CANT_OPEN = "Kirie couldn't open that file. Copy it to Downloads on your phone and pick it there."
        private const val DAMAGED = "This backup is damaged or only partly copied. Make a new one and try again."
        private const val EMPTY = "This backup has no home screen icons in it. Make a new one in your old launcher and try again."

        /**
         * Works out what [uri] is and reads it: a Kirie backup (.json), a Nova backup
         * (.novabackup, or its home layout as .json) or Lawnchair backup (.lawnchairbackup), any zip or bare database with a
         * Launcher3 `favorites` table, or Android's `<workspace>` layout XML. Files are told apart
         * by what is in them, never by their name.
         * Throws a [BackupProblem] that says what is wrong with it. Call off the main thread.
         */
        fun read(context: Context, uri: Uri): LayoutFile {
            val dir = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "import-").toFile()
            try {
                val raw = File(dir, "picked")
                try {
                    val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Nothing to read")
                    input.use { copyLimited(it, raw) }
                } catch (e: Exception) {
                    throw BackupProblem(CANT_OPEN, e)
                }
                return try {
                    readCopy(raw, dir)
                } catch (e: BackupProblem) {
                    throw e
                } catch (e: Exception) {
                    throw BackupProblem(DAMAGED, e)
                }
            } catch (e: BackupProblem) {
                Log.w(TAG, "Couldn't read $uri", e)
                throw e
            } finally {
                dir.deleteRecursively()
            }
        }

        private fun readCopy(raw: File, dir: File): LayoutFile {
            val head = raw.inputStream().buffered().use(::head)
            return when {
                head.isEmpty() -> throw BackupProblem(CANT_OPEN, IOException("The file is empty"))
                head.startsWith("PK") -> readZip(raw, dir)
                head.startsWith(SQLITE) -> fromDatabases(listOf(raw), "Launcher backup", nova = false, config = null)
                raw.length() > MAX_TEXT -> null
                else -> fromText(raw.readText())
            } ?: throw BackupProblem(NOT_A_BACKUP)
        }

        private fun fromText(text: String): LayoutFile? {
            // Some editors and mail apps put an invisible mark in front.
            val trimmed = text.removePrefix("\uFEFF").trimStart()
            return when {
                trimmed.startsWith("{") -> Backup.parse(trimmed)?.let(::Kirie)
                    ?: NovaJsonReader.read(trimmed)?.let { if (it.items.isEmpty()) throw BackupProblem(EMPTY) else Other(it) }
                WorkspaceXmlReader.looksLikeWorkspace(trimmed) -> WorkspaceXmlReader.read(trimmed)?.let(::Other)
                else -> null
            }
        }

        /** The first of [files] with a home screen in it. Null when none is a launcher's database. */
        private fun fromDatabases(files: List<File>, source: String, nova: Boolean, config: NovaConfig?): LayoutFile? {
            val read = files.mapNotNull { LauncherDbReader.read(it, source, nova, config) }
            if (read.isEmpty()) return null
            return Other(read.firstOrNull { it.items.isNotEmpty() } ?: throw BackupProblem(EMPTY))
        }

        private const val SQLITE = "SQLite format 3"

        private fun ByteArray.startsWith(prefix: String): Boolean =
            size >= prefix.length && prefix.indices.all { this[it] == prefix[it].code.toByte() }

        /** The first bytes of [input], which stays where it was. */
        private fun head(input: InputStream): ByteArray {
            input.mark(16)
            val bytes = ByteArray(16)
            var n = 0
            while (n < bytes.size) {
                val read = input.read(bytes, n, bytes.size - n)
                if (read < 0) break
                n += read
            }
            input.reset()
            return bytes.copyOf(n)
        }

        /**
         * Pulls the useful files out of a backup zip. Entries are saved under names of Kirie's own
         * in [dir], never under the names inside the zip, so a crafted entry can't write elsewhere.
         *
         * A launcher that was running while it made the backup may have its newest icons, or all
         * of them, in a "-wal" file next to the database: that has to be put beside it again.
         */
        private fun readZip(zip: File, dir: File): LayoutFile? {
            allowAnyEntryName()
            val databases = LinkedHashMap<String, File>()
            val logs = HashMap<String, File>()
            val texts = LinkedHashMap<String, String>()
            var lawnchair = false
            var unpacked = 0L
            fun took(bytes: Long) {
                unpacked += bytes
                if (unpacked > MAX_UNPACKED) throw IllegalStateException("Backup too big")
            }
            ZipFile(zip).use { file ->
                file.entries().asSequence().take(MAX_ENTRIES).filter { !it.isDirectory }.forEachIndexed { n, entry ->
                    val path = entry.name.lowercase()
                    if (path.substringAfterLast('/') == "info.pb") lawnchair = true
                    file.getInputStream(entry).buffered().use { input ->
                        val head = head(input)
                        val first = head.firstOrNull { it > ' '.code.toByte() }?.toInt()?.toChar()
                        when {
                            path.endsWith("-wal") -> logs[path.removeSuffix("-wal")] = File(dir, "log$n").also { took(copyLimited(input, it)) }
                            head.startsWith(SQLITE) -> databases[path] = File(dir, "base$n").also { took(copyLimited(input, it)) }
                            (first == '<' || first == '{') && entry.size <= MAX_TEXT -> texts[path] = readLimitedText(input).also { took(it.length.toLong()) }
                        }
                    }
                }
            }
            databases.forEach { (path, db) -> logs[path]?.renameTo(File(db.path + "-wal")) }
            val novaSettings = texts.values.firstOrNull { "\"desktop_grid\"" in it }
            val nova = novaSettings != null || databases.keys.any { it.substringAfterLast('/') == "nova.db" }
            val source = if (nova) "Nova Launcher" else if (lawnchair) "Lawnchair" else "Launcher backup"
            // The launcher's own database first: a backup can hold others (icons, statistics).
            val ordered = databases.entries.sortedBy { (path, _) ->
                val name = path.substringAfterLast('/')
                if (name == "nova.db") 0 else if (name.startsWith("launcher")) 1 else 2
            }.map { it.value }
            return fromDatabases(ordered, source, nova, novaSettings?.let(NovaConfig::parse))
                ?: texts.values.firstNotNullOfOrNull(::fromText)
        }

        /**
         * From Android 14 a zip with an entry called "/data/…" or "../…" can't even be opened,
         * to protect apps that unpack entries under their own names. Kirie never does that.
         */
        private fun allowAnyEntryName() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) dalvik.system.ZipPathValidator.clearCallback()
        }

        /** Returns how many bytes were copied. */
        private fun copyLimited(input: InputStream, to: File): Long {
            var total = 0L
            to.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) throw IllegalStateException("File too big")
                    out.write(buf, 0, read)
                }
            }
            return total
        }

        private fun readLimitedText(input: InputStream): String {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                if (out.size() + read > MAX_TEXT) throw IllegalStateException("Text too big")
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
