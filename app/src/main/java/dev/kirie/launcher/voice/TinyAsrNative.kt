package dev.kirie.launcher.voice

/**
 * tinyasr (github.com/dkaraush/tinyasr, Apache-2.0), through native/tinyasr/kirie_asr_jni.c. Handles
 * are native pointers; 0 is "none", and every call takes 0 without harm. Call only from
 * [VoiceEngine]'s own thread: tinyasr objects are not thread-safe.
 */
internal object TinyAsrNative {
    /** False when this build or this phone has no copy of the library (see native/tinyasr/build.sh). */
    val available: Boolean by lazy {
        try {
            System.loadLibrary("kirie_asr")
            version() == VoicePacks.LIBRARY_VERSION
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    @JvmStatic external fun version(): Int

    /** Keeps the calling thread on the phone's fast cores; returns how many there are (0: unknown). */
    @JvmStatic external fun pinBigCores(): Int

    /** Loads a speech model and the speech finder; throws IllegalStateException with tinyasr's reason. */
    @JvmStatic external fun load(asrPath: String, vadPath: String, threads: Int): Long
    @JvmStatic external fun free(models: Long)
    @JvmStatic external fun languages(models: Long): Array<String>?

    /** One dictation in [lang]; throws IllegalStateException when the model doesn't have it. */
    @JvmStatic external fun sessionNew(models: Long, lang: String, beam: Int): Long

    /** Words the recognizer should expect, such as the names of the apps on the phone. */
    @JvmStatic external fun sessionContext(session: Long, title: String?, description: String?)

    /** Sound in (mono, 16 kHz, -1 to 1); tinyasr's events out, as JSON. */
    @JvmStatic external fun sessionPush(session: Long, pcm: FloatArray, count: Int): String?
    @JvmStatic external fun sessionFinish(session: Long): String?
    @JvmStatic external fun sessionFree(session: Long)

    @JvmStatic external fun lidLoad(lidPath: String, vadPath: String): Long

    /** Which of [candidates] ("en,hi") is spoken: "code<TAB>probability", or null without speech. */
    @JvmStatic external fun lidDetect(lid: Long, pcm: FloatArray, count: Int, candidates: String): String?
    @JvmStatic external fun lidFree(lid: Long)
}
