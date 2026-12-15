package dev.kirie.launcher.data.importer

import android.content.Context
import android.net.Uri
import android.util.Log
import dev.kirie.launcher.data.Backup
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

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

        /**
         * Works out what [uri] is and reads it: a Kirie backup (.json), a Nova backup
         * (.novabackup: a zip holding nova.db and nova.xml), a Lawnchair backup
         * (.lawnchairbackup: a zip holding launcher.db), any zip or bare database with a
         * Launcher3 `favorites` table, or Android's `<workspace>` layout XML.
         * Returns null when it's none of these. Call off the main thread.
         */
        fun read(context: Context, uri: Uri): LayoutFile? {
            val dir = File(context.cacheDir, "import").apply { deleteRecursively(); mkdirs() }
            try {
                val raw = File(dir, "picked")
                context.contentResolver.openInputStream(uri)?.use { copyLimited(it, raw) } ?: return null
                val head = raw.inputStream().use { s -> ByteArray(16).let { it.copyOf(s.read(it).coerceAtLeast(0)) } }
                return when {
                    head.startsWith("PK") -> readZip(raw, dir)
                    head.startsWith("SQLite format 3") -> LauncherDbReader.read(raw, "Launcher backup", nova = false)?.let(::Other)
                    else -> {
                        val text = raw.readText()
                        val trimmed = text.trimStart()
                        when {
                            trimmed.startsWith("{") -> Backup.parse(text)?.let(::Kirie)
                            WorkspaceXmlReader.looksLikeWorkspace(trimmed) -> WorkspaceXmlReader.read(text)?.let(::Other)
                            else -> null
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't read $uri", e)
                return null
            } finally {
                dir.deleteRecursively()
            }
        }

        private fun ByteArray.startsWith(prefix: String): Boolean =
            size >= prefix.length && prefix.indices.all { this[it] == prefix[it].code.toByte() }

        /**
         * Pulls the useful files out of a backup zip. Entries are saved under fixed names in
         * [dir], never under the names inside the zip, so a crafted entry can't write elsewhere.
         */
        private fun readZip(zip: File, dir: File): LayoutFile? {
            var novaDb: File? = null
            var novaXml: String? = null
            var launcherDb: File? = null
            var otherDb: File? = null
            var lawnchair = false
            var xml: String? = null
            var json: String? = null
            ZipInputStream(zip.inputStream().buffered()).use { zis ->
                var n = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name.substringAfterLast('/').lowercase()
                    when {
                        name == "nova.db" -> novaDb = File(dir, "nova.db").also { copyLimited(zis, it) }
                        name == "nova.xml" -> novaXml = readLimitedText(zis)
                        name == "launcher.db" -> launcherDb = File(dir, "launcher.db").also { copyLimited(zis, it) }
                        name == "info.pb" -> lawnchair = true
                        name.endsWith(".db") && otherDb == null -> otherDb = File(dir, "other${n++}.db").also { copyLimited(zis, it) }
                        name.endsWith(".xml") && xml == null -> readLimitedText(zis).takeIf { WorkspaceXmlReader.looksLikeWorkspace(it) }?.let { xml = it }
                        name.endsWith(".json") && json == null -> json = readLimitedText(zis)
                    }
                }
            }
            novaDb?.let { db ->
                val config = novaXml?.let(NovaConfig::parse)
                LauncherDbReader.read(db, "Nova Launcher", nova = true, config = config)?.let { return Other(it) }
            }
            launcherDb?.let { db ->
                LauncherDbReader.read(db, if (lawnchair) "Lawnchair" else "Launcher backup", nova = false)?.let { return Other(it) }
            }
            otherDb?.let { db -> LauncherDbReader.read(db, "Launcher backup", nova = false)?.let { return Other(it) } }
            xml?.let { text -> WorkspaceXmlReader.read(text)?.let { return Other(it) } }
            json?.let { text -> Backup.parse(text)?.let { return Kirie(it) } }
            return null
        }

        private fun copyLimited(input: InputStream, to: File) {
            to.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) throw IllegalStateException("File too big")
                    out.write(buf, 0, read)
                }
            }
        }

        private fun readLimitedText(input: InputStream): String {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                if (out.size() + read > 8 * 1024 * 1024) throw IllegalStateException("Text too big")
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
