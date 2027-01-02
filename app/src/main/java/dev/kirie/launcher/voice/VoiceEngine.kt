package dev.kirie.launcher.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Where one dictation is. */
enum class VoicePhase { STARTING, LISTENING, DONE, CANCELLED, FAILED }

data class Heard(
    val text: String = "",
    val phase: VoicePhase = VoicePhase.STARTING,
    val language: VoiceLanguage? = null,
    /** How loud the last moment was, 0 to 1, for the mic's ring. */
    val level: Float = 0f,
    val error: String? = null,
)

/** One dictation: its words as they come, and the way to end it. */
class Listening internal constructor(private val job: Job, private val stopFlag: () -> Unit, val state: StateFlow<Heard>) {
    /** Stops listening and keeps what was heard (it ends as DONE). */
    fun stop() = stopFlag()

    /** Stops and drops it (CANCELLED). */
    fun cancel() = job.cancel()
}

/**
 * Kirie's own speech recognition: tinyasr, on the phone, with the language files the person
 * downloaded. The microphone is only open while a [Listening] runs, and the sound never leaves the
 * phone or goes to disk. A loaded model takes about 120 MB of memory, so it is let go half a minute
 * after the last dictation.
 */
object VoiceEngine {
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "kirie-voice") }
    private val dispatcher = thread.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    // Only touched on [thread].
    private var models = 0L
    private var modelsOf: VoiceLanguage? = null
    private var lid = 0L
    private var cores = -1
    private var unload: Job? = null

    private const val RATE = 16_000
    private const val CHUNK = RATE / 10
    private const val MAX_SECONDS = 20f
    private const val QUIET_SECONDS = 6f
    private const val UNLOAD_AFTER_MS = 30_000L

    /** When the language finder listens again: later answers are better (INTEGRATION.md). */
    private val CHECKS = floatArrayOf(1f, 2f, 5f)

    val available: Boolean get() = TinyAsrNative.available

    /**
     * Starts listening in [language]; with [detect], the language finder may switch to the other
     * installed one. [expect] are names to listen for, such as apps, the most wanted first. Ends by itself after a
     * sentence when [untilPause], after a few seconds of silence, or after [MAX_SECONDS].
     */
    fun listen(
        context: Context,
        language: VoiceLanguage,
        detect: Boolean,
        expect: List<String> = emptyList(),
        untilPause: Boolean = true,
    ): Listening {
        val app = context.applicationContext
        val packs = VoicePackManager.get(app)
        val state = MutableStateFlow(Heard(language = language))
        val stopAsked = java.util.concurrent.atomic.AtomicBoolean(false)
        val job = scope.launch {
            unload?.cancel()
            var session = 0L
            var record: AudioRecord? = null
            try {
                if (!available) return@launch fail(state, "Offline voice doesn't work on this phone")
                if (ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    return@launch fail(state, "Kirie needs the microphone to hear you")
                }
                if (cores < 0) cores = TinyAsrNative.pinBigCores()
                var lang = language
                load(packs, lang)
                val finder = detect && loadFinder(packs)
                session = newSession(lang, expect)
                ensureActive() // Cancelled while the model loaded: the mic never opens.
                record = openMic() ?: return@launch fail(state, "The microphone is busy in another app")
                record.startRecording()
                state.update { it.copy(phase = VoicePhase.LISTENING) }

                val transcript = Transcript()
                val chunk = FloatArray(CHUNK)
                // Kept for the language finder, which hears the start again after a switch.
                val heard = if (finder) FloatArray(RATE * 30) else FloatArray(0)
                var count = 0
                var seconds = 0f
                var checks = 0
                while (isActive && !stopAsked.get()) {
                    val n = record.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                    if (n <= 0) break
                    seconds += n.toFloat() / RATE
                    if (finder && count + n <= heard.size) {
                        System.arraycopy(chunk, 0, heard, count, n)
                        count += n
                    }
                    transcript.apply(TinyAsrNative.sessionPush(session, chunk, n))
                    if (finder && checks < CHECKS.size && seconds >= CHECKS[checks]) {
                        checks++
                        val other = detected(heard, count, seconds, lang)
                        if (other != null) {
                            // Heard the other language: start again in it, from the beginning.
                            TinyAsrNative.sessionFree(session)
                            session = 0
                            lang = other
                            load(packs, lang)
                            session = newSession(lang, expect)
                            transcript.clear()
                            var at = 0
                            while (at < count) {
                                val part = minOf(CHUNK, count - at)
                                System.arraycopy(heard, at, chunk, 0, part)
                                transcript.apply(TinyAsrNative.sessionPush(session, chunk, part))
                                at += part
                            }
                        }
                    }
                    ensureActive() // Cancelled during the read: nothing more is published.
                    state.update { it.copy(text = transcript.text, level = level(chunk, n), language = lang) }
                    if (untilPause && !transcript.isEmpty && transcript.endOfTurn > 0.5f) break
                    if (transcript.isEmpty && seconds > QUIET_SECONDS) break
                    if (seconds > MAX_SECONDS) break
                }
                record.stop()
                // cancel() only ends the loop; without this a dropped dictation would end as DONE and search.
                ensureActive()
                transcript.apply(TinyAsrNative.sessionFinish(session))
                ensureActive()
                VoiceSettings.get(app).update { it.copy(last = lang) }
                state.update { it.copy(text = transcript.text, phase = VoicePhase.DONE, level = 0f, language = lang) }
            } catch (e: CancellationException) {
                // On the JVM it is an IllegalStateException too: it must not read as a broken file.
                throw e
            } catch (e: IllegalStateException) {
                fail(state, "The language file didn't load. Download it again in Kirie settings.")
                android.util.Log.w("KirieVoice", "tinyasr: ${e.message}")
            } finally {
                runCatching { record?.release() }
                if (session != 0L) TinyAsrNative.sessionFree(session)
                if (state.value.phase != VoicePhase.DONE && state.value.phase != VoicePhase.FAILED) {
                    state.update { it.copy(phase = VoicePhase.CANCELLED, level = 0f) }
                }
                unload = scope.launch {
                    delay(UNLOAD_AFTER_MS)
                    release()
                }
            }
        }
        return Listening(job, { stopAsked.set(true) }, state.asStateFlow())
    }

    /** Lets go of the loaded models now, as when a language file is deleted. */
    fun forget() {
        scope.launch { release() }
    }

    private fun release() {
        if (models == 0L && lid == 0L) return
        TinyAsrNative.free(models)
        models = 0
        modelsOf = null
        TinyAsrNative.lidFree(lid)
        lid = 0
    }

    private fun fail(state: MutableStateFlow<Heard>, why: String) {
        state.update { it.copy(phase = VoicePhase.FAILED, error = why, level = 0f) }
    }

    /** One model at a time: two would take a quarter of a gigabyte. */
    private fun load(packs: VoicePackManager, language: VoiceLanguage) {
        if (modelsOf == language && models != 0L) return
        TinyAsrNative.free(models)
        models = 0
        modelsOf = null
        models = try {
            TinyAsrNative.load(packs.fileOf(language.file).path, packs.fileOf(VoicePacks.VAD).path, if (cores > 0) cores else 2)
        } catch (e: IllegalStateException) {
            // A file tinyasr can't read is deleted, as its guide says, so settings offers it again.
            packs.delete(language)
            throw e
        }
        modelsOf = language
    }

    private fun loadFinder(packs: VoicePackManager): Boolean {
        if (lid != 0L) return true
        val file = packs.fileOf(VoicePacks.LID)
        if (!file.isFile) return false
        lid = runCatching { TinyAsrNative.lidLoad(file.path, packs.fileOf(VoicePacks.VAD).path) }.getOrDefault(0L)
        return lid != 0L
    }

    private fun newSession(language: VoiceLanguage, expect: List<String>): Long {
        val session = TinyAsrNative.sessionNew(models, language.code, 0)
        if (expect.isNotEmpty()) TinyAsrNative.sessionContext(session, null, context(expect))
        return session
    }

    /** The other language when the finder is sure enough that it is spoken, else null. */
    private fun detected(heard: FloatArray, count: Int, seconds: Float, current: VoiceLanguage): VoiceLanguage? {
        val answer = TinyAsrNative.lidDetect(lid, heard, count, VoiceLanguage.entries.joinToString(",") { it.code }) ?: return null
        val code = answer.substringBefore('\t')
        val p = answer.substringAfter('\t').toFloatOrNull() ?: return null
        val language = VoiceLanguage.entries.firstOrNull { it.code == code } ?: return null
        return language.takeIf { it != current && p >= VoicePacks.switchAt(seconds) && modelsOf != null }
    }

    @SuppressLint("MissingPermission") // Checked by the caller, just before.
    private fun openMic(): AudioRecord? {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        if (min <= 0) return null
        val record = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, maxOf(min, CHUNK * 4 * 4))
        }.getOrNull() ?: return null
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        return record
    }

    /** tinyasr keeps at most this many words to expect (MAX_PHRASES in its context.rs). */
    private const val MAX_WORDS = 32

    /**
     * App names for the recognizer to expect, the most wanted first. tinyasr picks among what it is
     * given by how unusual a word is, not by order, so only as many words as it keeps are passed.
     */
    internal fun context(names: List<String>): String = names
        .flatMap { it.split(Regex("[^\\p{L}\\p{M}\\p{N}'’-]+")) }
        .filter { it.length >= 3 } // tinyasr drops shorter words.
        .distinctBy { it.lowercase() }
        .take(MAX_WORDS)
        .joinToString(", ")

    private fun level(chunk: FloatArray, n: Int): Float {
        var sum = 0.0
        for (i in 0 until n) sum += chunk[i] * chunk[i]
        // Speech is around 0.05 to 0.3 RMS; spread that over the ring.
        return (sqrt(sum / maxOf(n, 1)) * 5).toFloat().coerceIn(0f, 1f)
    }
}
