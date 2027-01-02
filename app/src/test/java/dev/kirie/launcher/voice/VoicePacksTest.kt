package dev.kirie.launcher.voice

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class VoicePacksTest {
    @Test fun eachLanguageNeedsTheSpeechFinderAndItsModel() {
        assertEquals(listOf("silero-vad", "en-ru-uk"), VoicePacks.filesFor(setOf(VoiceLanguage.ENGLISH)).map { it.id })
        assertEquals(listOf("silero-vad", "hi-mr-ur"), VoicePacks.filesFor(setOf(VoiceLanguage.HINDI)).map { it.id })
        assertEquals(
            listOf("silero-vad", "en-ru-uk", "hi-mr-ur"),
            VoicePacks.filesFor(setOf(VoiceLanguage.HINDI, VoiceLanguage.ENGLISH)).map { it.id },
        )
        assertTrue(VoicePacks.filesFor(emptySet()).isEmpty())
    }

    @Test fun onlyWhatIsMissingIsDownloaded() {
        val english = setOf(VoiceLanguage.ENGLISH)
        assertEquals(VoicePacks.VAD.bytes + VoicePacks.ENGLISH_FILE.bytes, VoicePacks.toDownload(english, emptySet()))
        assertEquals(VoicePacks.ENGLISH_FILE.bytes, VoicePacks.toDownload(english, setOf("silero-vad")))
        assertEquals(0L, VoicePacks.toDownload(english, setOf("silero-vad", "en-ru-uk")))
    }

    @Test fun downloadsComeFromTinyasrsOwnPlaces() {
        (VoicePacks.filesFor(VoiceLanguage.entries.toSet()) + VoicePacks.LID).forEach { f ->
            assertTrue(f.urls.all { it.startsWith("https://") })
            assertTrue(f.urls.any { it.contains(VoicePacks.TINYASR_COMMIT) })
            assertEquals(64, f.sha256.length)
        }
    }

    @Test fun theLibraryIsBuiltFromTheFilesVersion() {
        // Unit tests run in app/; the build script pins the same tinyasr commit as the downloads.
        val script = File("../native/tinyasr/build.sh").takeIf { it.isFile } ?: File("native/tinyasr/build.sh")
        assertTrue(script.readText().contains("TINYASR_COMMIT=${VoicePacks.TINYASR_COMMIT}"))
    }

    @Test fun aChangedFileNeedsANewVersionNumber() {
        // A phone tells old from new by the version in the file's name. If this fails because a
        // hash changed, raise that file's version and then update this list.
        val pinned = (VoicePacks.filesFor(VoiceLanguage.entries.toSet()) + VoicePacks.LID).map { "${it.fileName} ${it.sha256.take(8)}" }
        assertEquals(
            listOf("silero-vad-v1.onnx 4f4fd094", "en-ru-uk-v1.tzf 5215d4e6", "hi-mr-ur-v1.tzf 5f537351", "tinylid-v1.bin 3c5a84e8"),
            pinned,
        )
    }

    @Test fun startingLanguage() {
        val both = VoiceLanguage.entries.toSet()
        assertEquals(VoiceLanguage.HINDI, VoicePacks.startLanguage(VoiceLanguageMode.HINDI, both, VoiceLanguage.ENGLISH))
        assertEquals(VoiceLanguage.HINDI, VoicePacks.startLanguage(VoiceLanguageMode.BOTH, both, VoiceLanguage.HINDI))
        assertEquals(VoiceLanguage.ENGLISH, VoicePacks.startLanguage(VoiceLanguageMode.BOTH, both, null))
        // The chosen one isn't downloaded: the one that is.
        assertEquals(VoiceLanguage.ENGLISH, VoicePacks.startLanguage(VoiceLanguageMode.HINDI, setOf(VoiceLanguage.ENGLISH), null))
        assertEquals(null, VoicePacks.startLanguage(VoiceLanguageMode.ENGLISH, emptySet(), null))
        assertTrue(VoicePacks.detects(VoiceLanguageMode.BOTH, both, haveFinder = true))
        assertFalse(VoicePacks.detects(VoiceLanguageMode.BOTH, both, haveFinder = false))
        assertFalse(VoicePacks.detects(VoiceLanguageMode.ENGLISH, both, haveFinder = true))
    }

    @Test fun lessSoundNeedsMoreCertainty() {
        assertEquals(0.85f, VoicePacks.switchAt(1f))
        assertEquals(0.75f, VoicePacks.switchAt(2f))
        assertEquals(0.6f, VoicePacks.switchAt(8f))
    }

    private fun gz(bytes: ByteArray): ByteArray = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(bytes) } }.toByteArray()
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun fileFor(packed: ByteArray, unpacked: Int) = VoiceFile("t", 1, "models/t.bin.gz", sha(packed), packed.size.toLong(), unpacked.toLong())

    @Test fun aGoodDownloadIsUnpackedInPlace() {
        val dir = Files.createTempDirectory("voice").toFile()
        val content = ByteArray(200_000) { (it % 251).toByte() }
        val packed = gz(content)
        val dest = File(dir, "t.bin")
        var last = 0L
        PackInstaller.install(ByteArrayInputStream(packed), fileFor(packed, content.size), dest, onBytes = { last = it })
        assertTrue(dest.readBytes().contentEquals(content))
        assertEquals(packed.size.toLong(), last)
        assertEquals(listOf("t.bin"), dir.list()!!.toList())
    }

    @Test fun aChangedDownloadLeavesNothing() {
        val dir = Files.createTempDirectory("voice").toFile()
        val content = ByteArray(1000) { 7 }
        val packed = gz(content)
        val wrong = packed.copyOf().also { it[it.size - 9] = (it[it.size - 9] + 1).toByte() }
        val dest = File(dir, "t.bin")
        try {
            PackInstaller.install(ByteArrayInputStream(wrong), fileFor(packed, content.size), dest)
            fail()
        } catch (_: PackInstaller.BadFile) {
        }
        assertFalse(dest.exists())
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun aShortDownloadLeavesNothing() {
        val dir = Files.createTempDirectory("voice").toFile()
        val packed = gz(ByteArray(5000) { 1 })
        val dest = File(dir, "t.bin")
        try {
            PackInstaller.install(ByteArrayInputStream(packed.copyOf(packed.size - 10)), fileFor(packed, 5000), dest)
            fail()
        } catch (_: PackInstaller.BadFile) {
        }
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun aStoppedDownloadLeavesNothing() {
        val dir = Files.createTempDirectory("voice").toFile()
        val packed = gz(ByteArray(5000) { 1 })
        val dest = File(dir, "t.bin")
        try {
            PackInstaller.install(ByteArrayInputStream(packed), fileFor(packed, 5000), dest, keepGoing = { false })
            fail()
        } catch (_: InterruptedException) {
        }
        assertTrue(dir.list()!!.isEmpty())
    }
}
