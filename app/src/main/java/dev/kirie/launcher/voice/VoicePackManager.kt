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
    /** Ids of files that are on the phone only in an older version, which is not used. */
    val outdated: Set<String> = emptySet(),
    /** The languages being downloaded now. */
    val downloading: Set<VoiceLanguage> = emptySet(),
    /** The language finder is being downloaded now. */
    val gettingFinder: Boolean = false,
    val done: Long = 0,
    val total: Long = 0,
    /** Why the last download stopped, for the settings page. */
    val error: String? = null,
) {
    fun has(language: VoiceLanguage) = VoicePacks.VAD.id in files && language.file.id in files
    val installed: Set<VoiceLanguage> get() = VoiceLanguage.entries.filter { has(it) }.toSet()
    /** [language] was downloaded, but Kirie now pins a newer file: it needs the person's say-so again. */
    fun needsUpdate(language: VoiceLanguage) = !has(language) &&
        (language.file.id in outdated || language.file.id in files && VoicePacks.VAD.id in outdated)
    val outdatedLanguages: Set<VoiceLanguage> get() = VoiceLanguage.entries.filter { needsUpdate(it) }.toSet()
    val hasFinder: Boolean get() = VoicePacks.LID.id in files
    val busy: Boolean get() = downloading.isNotEmpty() || gettingFinder
}

/**
 * Downloads, checks and removes the language files. Only for Kirie Ultimate: nothing is downloaded
 * without it. The files live in the app's no-backup folder, so they stay on this phone. Their folder
 * carries the tinyasr version and their names carry their own, so an older file is never loaded; it
 * is removed once the person has downloaded the new one.
 */
class VoicePackManager private constructor(private val app: Context) {
    private val root = File(app.noBackupFilesDir, "voice")
    private val dir = File(root, "v${VoicePacks.LIBRARY_VERSION}")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _state = MutableStateFlow(VoicePackState(files = onDisk(), outdated = outdated()))
    val state: StateFlow<VoicePackState> = _state.asStateFlow()

    fun fileOf(file: VoiceFile) = File(dir, file.fileName)

    private fun onDisk(): Set<String> = ALL.filter { fileOf(it).isFile }.map { it.id }.toSet()

    /** Versions of [file] other than the one this Kirie uses. */
    private fun olderThan(file: VoiceFile): List<File> = root.walk()
        .filter { it.isFile && it.name.startsWith("${file.id}-v") && !it.name.endsWith(".part") && it != fileOf(file) }
        .toList()

    private fun outdated(): Set<String> = ALL.filter { !fileOf(it).isFile && olderThan(it).isNotEmpty() }.map { it.id }.toSet()

    private fun VoicePackState.reread() = copy(files = onDisk(), outdated = outdated())

    /**
     * Downloads [language]'s model, and the speech finder if it isn't on the phone yet. Nothing else:
     * every download is one the person asked for. Returns why it can't start, or null when it
     * started; how it goes is in [state].
     */
    fun download(language: VoiceLanguage): String? = start(VoicePacks.filesFor(setOf(language)), setOf(language))

    /** Downloads the small model that tells the two languages apart, for listening in both. */
    fun downloadFinder(): String? = start(listOf(VoicePacks.VAD, VoicePacks.LID), emptySet())

    @Synchronized
    private fun start(needed: List<VoiceFile>, languages: Set<VoiceLanguage>): String? {
        if (!Ultimate.get(app).owned) return "Offline voice is part of Kirie Ultimate"
        if (state.value.busy) return "A download is already going"
        val have = onDisk()
        val files = needed.filter { it.id !in have }
        if (files.isEmpty()) return null
        if (waitingForWifi()) return NEEDS_WIFI
        dir.mkdirs()
        // Left behind by a download that was stopped or killed.
        dir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        // Room for the packed file and the unpacked one, side by side, while the last one unpacks.
        val room = files.sumOf { it.unpacked } + files.maxOf { it.bytes }
        if (dir.usableSpace < room + FREE_MARGIN) return "Not enough free space: it needs about ${megabytes(room)}"
        val total = files.sumOf { it.bytes }
        val run = ++generation
        _state.update { it.copy(downloading = languages, gettingFinder = languages.isEmpty(), done = 0, total = total, error = null) }
        job = scope.launch {
            var before = 0L
            var error: String? = null
            for (file in files) {
                if (!isActive) break
                error = fetch(file) { got -> report(run) { it.copy(done = before + got) } }
                if (error != null) break
                // Only once the new one is in place: a stopped download keeps the old one.
                if (fileOf(file).isFile) olderThan(file).forEach { it.delete() }
                before += file.bytes
                report(run) { it.reread() }
            }
            report(run) { it.reread().copy(downloading = emptySet(), gettingFinder = false, done = 0, total = 0, error = error) }
        }
        return null
    }

    /** Which download [state] is about: a stopped one may still be winding down beside the next. */
    private var generation = 0

    @Synchronized
    private fun report(run: Int, change: (VoicePackState) -> VoicePackState) {
        if (run == generation) _state.update(change)
    }

    @Synchronized
    fun cancel() {
        generation++
        job?.cancel()
        _state.update { it.reread().copy(downloading = emptySet(), gettingFinder = false, done = 0, total = 0) }
    }

    private fun waitingForWifi() = VoiceSettings.get(app).value.wifiOnly && metered()

    /** Removes [language]'s model; the helpers go too once no language is left, and the finder with one. */
    fun delete(language: VoiceLanguage) {
        fileOf(language.file).delete()
        olderThan(language.file).forEach { it.delete() }
        val left = VoiceLanguage.entries.filter { fileOf(it.file).isFile }
        if (left.size < 2) fileOf(VoicePacks.LID).delete()
        // A download going on counts on the speech finder staying.
        if (left.isEmpty() && !state.value.busy) fileOf(VoicePacks.VAD).delete()
        VoiceEngine.forget()
        _state.update { it.reread().copy(error = null) }
    }

    /** Reads the folder again. */
    internal fun rescan() = _state.update { it.reread() }

    /** Tries each place the file is kept, in turn. Returns why none worked, or null. */
    private suspend fun fetch(file: VoiceFile, onBytes: (Long) -> Unit): String? {
        var reason = "Kirie couldn't reach the download. Try again later."
        val job = kotlinx.coroutines.currentCoroutineContext()[Job]
        for (url in file.urls) {
            // Checked before every file and every place: Wi-Fi may have dropped since the start.
            if (waitingForWifi()) return NEEDS_WIFI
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
        private const val NEEDS_WIFI = "This network is metered. Connect to Wi-Fi, or turn off \"Download on Wi-Fi only\"."
        private const val FREE_MARGIN = 50L * 1024 * 1024

        fun megabytes(bytes: Long): String = "${(bytes + 512 * 1024) / (1024 * 1024)} MB"

        @Volatile private var instance: VoicePackManager? = null

        fun get(context: Context): VoicePackManager = instance ?: synchronized(this) {
            instance ?: VoicePackManager(context.applicationContext).also { instance = it }
        }
    }
}
