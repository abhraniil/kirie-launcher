package dev.kirie.launcher.voice

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dev.kirie.launcher.billing.Ultimate
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What is on the phone, and what is coming. */
data class VoicePackState(
    /** The ids of the files on the phone (see [VoicePacks]). */
    val files: Set<String> = emptySet(),
    /** The languages being downloaded now. */
    val downloading: Set<VoiceLanguage> = emptySet(),
    val done: Long = 0,
    val total: Long = 0,
    /** Why the last download stopped, for the settings page. */
    val error: String? = null,
) {
    fun has(language: VoiceLanguage) = VoicePacks.VAD.id in files && language.file.id in files
    val installed: Set<VoiceLanguage> get() = VoiceLanguage.entries.filter { has(it) }.toSet()
    val hasFinder: Boolean get() = VoicePacks.LID.id in files
}

/**
 * Downloads, checks and removes the language files. Only for Kirie Ultimate: nothing is downloaded
 * without it. The files live in the app's no-backup folder, so they stay on this phone, and each
 * tinyasr version has its own folder, so files of an older version are never loaded.
 */
class VoicePackManager private constructor(private val app: Context) {
    private val dir = File(app.noBackupFilesDir, "voice/v${VoicePacks.LIBRARY_VERSION}")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _state = MutableStateFlow(VoicePackState(files = onDisk()))
    val state: StateFlow<VoicePackState> = _state.asStateFlow()

    fun fileOf(file: VoiceFile) = File(dir, file.fileName)

    private fun onDisk(): Set<String> = ALL.filter { fileOf(it).isFile }.map { it.id }.toSet()

    /**
     * Downloads what [languages] need and isn't on the phone yet. Returns why it can't start, or null
     * when it started; how it goes is in [state].
     */
    fun download(languages: Set<VoiceLanguage>): String? {
        if (!Ultimate.get(app).owned) return "Offline voice is part of Kirie Ultimate"
        if (job?.isActive == true) return "A download is already going"
        val have = onDisk()
        val wanted = (state.value.installed + languages)
        val files = VoicePacks.filesFor(wanted).filter { it.id !in have }
        if (files.isEmpty()) return null
        if (VoiceSettings.get(app).value.wifiOnly && metered()) return "Waiting for Wi-Fi. You can allow mobile data below."
        dir.mkdirs()
        // Room for the packed file and the unpacked one, side by side, while the last one unpacks.
        val room = files.sumOf { it.unpacked } + files.maxOf { it.bytes }
        if (dir.usableSpace < room + FREE_MARGIN) return "Not enough free space: it needs about ${megabytes(room)}"
        val total = files.sumOf { it.bytes }
        _state.update { it.copy(downloading = languages, done = 0, total = total, error = null) }
        job = scope.launch {
            var before = 0L
            var error: String? = null
            for (file in files) {
                if (!isActive) break
                error = fetch(file) { got -> _state.update { it.copy(done = before + got) } }
                if (error != null) break
                before += file.bytes
                _state.update { it.copy(files = onDisk()) }
            }
            if (!isActive) error = null
            _state.update { it.copy(files = onDisk(), downloading = emptySet(), done = 0, total = 0, error = error) }
        }
        return null
    }

    fun cancel() {
        job?.cancel()
        _state.update { it.copy(downloading = emptySet(), done = 0, total = 0) }
    }

    /** Removes [language]'s model; the helpers go too once no language is left, and the finder with one. */
    fun delete(language: VoiceLanguage) {
        fileOf(language.file).delete()
        val left = VoiceLanguage.entries.filter { fileOf(it.file).isFile }
        if (left.size < 2) fileOf(VoicePacks.LID).delete()
        if (left.isEmpty()) fileOf(VoicePacks.VAD).delete()
        VoiceEngine.forget()
        _state.update { it.copy(files = onDisk(), error = null) }
    }

    /** Tries each place the file is kept, in turn. Returns why none worked, or null. */
    private suspend fun fetch(file: VoiceFile, onBytes: (Long) -> Unit): String? {
        var reason = "Kirie couldn't reach the download. Try again later."
        val job = kotlinx.coroutines.currentCoroutineContext()[Job]
        for (url in file.urls) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Kirie")
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) continue
                connection.inputStream.use { input ->
                    PackInstaller.install(input, file, fileOf(file), onBytes) { job?.isActive != false }
                }
                return null
            } catch (e: PackInstaller.BadFile) {
                reason = "The download didn't check out, so it wasn't used. Try again later."
            } catch (_: InterruptedException) {
                return null
            } catch (_: IOException) {
                reason = "The connection dropped. Try again."
            } finally {
                connection?.disconnect()
            }
        }
        return reason
    }

    private fun metered(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return true
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    companion object {
        private val ALL = listOf(VoicePacks.VAD, VoicePacks.LID) + VoiceLanguage.entries.map { it.file }
        private const val FREE_MARGIN = 50L * 1024 * 1024

        fun megabytes(bytes: Long): String = "${(bytes + 512 * 1024) / (1024 * 1024)} MB"

        @Volatile private var instance: VoicePackManager? = null

        fun get(context: Context): VoicePackManager = instance ?: synchronized(this) {
            instance ?: VoicePackManager(context.applicationContext).also { instance = it }
        }
    }
}
