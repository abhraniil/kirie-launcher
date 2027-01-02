package dev.kirie.launcher.voice

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * One file Kirie's voice features download: a speech model or a helper model of tinyasr, at a fixed
 * version. [sha256] is of the gzipped file, checked before it is unpacked, so a changed or broken
 * download is never loaded. [urls] are tried in order.
 */
data class VoiceFile(
    val id: String,
    /**
     * Kirie's own version of this file. Raise it whenever [sha256] changes: the file already on a
     * phone then counts as old, and the new one is fetched only when the person presses Update.
     */
    val version: Int,
    /** Where it is in tinyasr's repositories, gzipped. */
    val path: String,
    val sha256: String,
    /** The gzipped size, as downloaded. */
    val bytes: Long,
    /** The size once unpacked, as stored on the phone. */
    val unpacked: Long,
    /** Hugging Face's copy at [VoicePacks.HF_REVISION] is this same file (checked by hash on 2 January 2027). */
    val onHuggingFace: Boolean = false,
) {
    /** The unpacked file's name on the phone, with the version in it. */
    val fileName: String get() = "$id-v$version." + path.removeSuffix(".gz").substringAfterLast('.')

    /** The commit the library is built from first, then Hugging Face's copy where it is the same file. */
    val urls: List<String>
        get() = listOfNotNull(
            "https://raw.githubusercontent.com/dkaraush/tinyasr/${VoicePacks.TINYASR_COMMIT}/$path",
            if (onHuggingFace) "https://huggingface.co/TelegramMessenger/TinyASR/resolve/${VoicePacks.HF_REVISION}/$path" else null,
        )
}

/** The languages Kirie can listen in. [code] is the one tinyasr is asked for. */
enum class VoiceLanguage(val code: String, val label: String, val file: VoiceFile) {
    ENGLISH("en", "English", VoicePacks.ENGLISH_FILE),
    HINDI("hi", "हिन्दी · Hindi", VoicePacks.HINDI_FILE),
}

/** How Kirie picks the language to listen in. */
enum class VoiceLanguageMode { ENGLISH, HINDI, BOTH }

object VoicePacks {
    /**
     * The tinyasr version these files belong to: the library is built from this commit (see
     * native/tinyasr/build.sh), and files from another version may not load in it.
     */
    const val TINYASR_COMMIT = "82df8aaa266baacd80f54f80459028dd24e55b31"

    /**
     * A fixed Hugging Face revision. Its English model and speech finder are the same files as the
     * commit's; its Hindi model and language finder are newer ones, so those only come from GitHub.
     */
    const val HF_REVISION = "688bb321efd4609a4ff1378647faba0a6ce4e48e"

    /** The library version these files are for (tinyasr_version()). */
    const val LIBRARY_VERSION = 10

    val ENGLISH_FILE = VoiceFile(
        "en-ru-uk", 1, "models/en-ru-uk.tzf.gz",
        "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53", 33_400_935, 38_257_705, onHuggingFace = true,
    )
    val HINDI_FILE = VoiceFile(
        "hi-mr-ur", 1, "models/hi-mr-ur.tzf.gz",
        "5f537351717b1770462a9d5b5c073e02a8f861b7610afcf517f7b7127cff3840", 31_845_599, 42_916_681,
    )

    /** Finds the speech in the sound; every language needs it. */
    val VAD = VoiceFile(
        "silero-vad", 1, "models/silero_vad.onnx.gz",
        "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13", 1_936_861, 2_204_103, onHuggingFace = true,
    )

    /** Tells the languages apart, only needed to listen in both. */
    val LID = VoiceFile(
        "tinylid", 1, "models/tinylid.bin.gz",
        "3c5a84e8ef21c8245f07a9fe1f3ea2c0bf1366b2a2db7ecc26668d491ecf8e79", 3_878_012, 4_443_098,
    )

    /** The files [languages] need to listen: the helper that finds speech and a model for each. The language finder is asked for apart. */
    fun filesFor(languages: Set<VoiceLanguage>): List<VoiceFile> = buildList {
        if (languages.isEmpty()) return@buildList
        add(VAD)
        VoiceLanguage.entries.filter { it in languages }.forEach { add(it.file) }
    }

    /** What is left to download for [languages], in bytes, when [have] are already on the phone. */
    fun toDownload(languages: Set<VoiceLanguage>, have: Set<String>): Long =
        filesFor(languages).filter { it.id !in have }.sumOf { it.bytes }

    /** Which language to listen in: the one chosen, or with both, the last one used until the finder hears another. */
    fun startLanguage(mode: VoiceLanguageMode, installed: Set<VoiceLanguage>, last: VoiceLanguage?): VoiceLanguage? = when {
        installed.isEmpty() -> null
        mode == VoiceLanguageMode.ENGLISH && VoiceLanguage.ENGLISH in installed -> VoiceLanguage.ENGLISH
        mode == VoiceLanguageMode.HINDI && VoiceLanguage.HINDI in installed -> VoiceLanguage.HINDI
        last != null && last in installed -> last
        else -> VoiceLanguage.entries.first { it in installed }
    }

    /** Whether to ask the language finder: both languages are on the phone and both were asked for. */
    fun detects(mode: VoiceLanguageMode, installed: Set<VoiceLanguage>, haveFinder: Boolean): Boolean =
        mode == VoiceLanguageMode.BOTH && installed.size > 1 && haveFinder

    /**
     * How sure the language finder has to be to switch, after [seconds] of sound: less sound, surer.
     * The numbers are tinyasr's own web demo's (INTEGRATION.md).
     */
    fun switchAt(seconds: Float): Float = when {
        seconds < 2f -> 0.85f
        seconds < 5f -> 0.75f
        else -> 0.6f
    }
}

/** Puts a downloaded file in place: checks it, unpacks it and moves it in, or leaves nothing behind. */
object PackInstaller {
    class BadFile(message: String) : Exception(message)

    /**
     * Copies [input] to a file beside [dest] while counting and hashing it, checks its size and
     * SHA-256 against [file], then unpacks it to [dest]. [onBytes] hears how much has come in so far;
     * [keepGoing] is asked between reads and stops the copy when it says false.
     */
    fun install(input: InputStream, file: VoiceFile, dest: File, onBytes: (Long) -> Unit = {}, keepGoing: () -> Boolean = { true }) {
        dest.parentFile?.mkdirs()
        // Names of their own, so a stopped download can't delete the next one's files.
        val packed = File.createTempFile(dest.name, ".gz.part", dest.parentFile)
        val unpacking = File.createTempFile(dest.name, ".part", dest.parentFile)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            packed.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (!keepGoing()) throw InterruptedException("Stopped")
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > file.bytes) throw BadFile("The download is bigger than it should be")
                    digest.update(buf, 0, n)
                    out.write(buf, 0, n)
                    onBytes(total)
                }
            }
            if (total != file.bytes) throw BadFile("The download stopped before the end")
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            if (sha != file.sha256) throw BadFile("The download isn't the file Kirie expects")
            GZIPInputStream(FileInputStream(packed), 64 * 1024).use { gz ->
                unpacking.outputStream().use { out -> gz.copyTo(out, 64 * 1024) }
            }
            if (unpacking.length() != file.unpacked) throw BadFile("The file didn't unpack as expected")
            if (!unpacking.renameTo(dest)) throw BadFile("The file couldn't be saved")
        } finally {
            packed.delete()
            unpacking.delete()
        }
    }
}
