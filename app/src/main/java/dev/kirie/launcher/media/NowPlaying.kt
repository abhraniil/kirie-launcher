package dev.kirie.launcher.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import dev.kirie.launcher.notifications.KirieNotificationListener
import dev.kirie.launcher.notifications.NotificationStore

/** A song, podcast or video that some app is playing or has paused. */
data class NowPlaying(
    val controller: MediaController,
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val canSkipBack: Boolean,
    val canSkipNext: Boolean,
    val durationMs: Long,
    private val positionMs: Long,
    private val positionAt: Long,
    private val speed: Float,
    /** The player's own shuffle button, if it offers one to the system's media controls. */
    val shuffleAction: PlaybackState.CustomAction? = null,
) {
    /** How far through it is, 0–1, or -1 when the app doesn't say (radio, live video). */
    fun fraction(elapsed: Long = SystemClock.elapsedRealtime()): Float {
        if (durationMs <= 0 || positionMs < 0) return -1f
        return (position(positionMs, positionAt, speed, playing, elapsed).toFloat() / durationMs).coerceIn(0f, 1f)
    }

    fun playPause() = if (playing) controller.transportControls.pause() else controller.transportControls.play()
    fun next() = controller.transportControls.skipToNext()
    fun previous() = controller.transportControls.skipToPrevious()
    /** Whether the player says shuffle is on; false when it doesn't say. */
    val shuffleOn: Boolean get() = isShuffleOn(shuffleAction?.name)

    fun shuffle() {
        shuffleAction?.let { controller.transportControls.sendCustomAction(it, it.extras) }
    }

    companion object {
        /** Android has no shuffle command of its own here: players add it as an extra button, told apart by its name. */
        fun isShuffle(action: String, name: CharSequence?): Boolean =
            action.contains("shuffle", ignoreCase = true) || name?.contains("shuffle", ignoreCase = true) == true

        /**
         * YouTube Music names its button for how things stand, "Shuffle off" or "Shuffle on". Only those
         * English words are understood; any other name leaves the button unlit.
         */
        fun isShuffleOn(name: CharSequence?): Boolean = name?.toString()?.trim().equals("shuffle on", ignoreCase = true)

        /** Players report a position once and leave it to us to move it on while playing. */
        fun position(positionMs: Long, reportedAt: Long, speed: Float, playing: Boolean, now: Long): Long =
            if (!playing || reportedAt <= 0) positionMs else positionMs + ((now - reportedAt) * speed).toLong()
    }
}

/**
 * Follows the phone's media sessions between [start] and [stop]. Android shows them only to
 * apps with notification access, the same access Kirie's notification dots use. Main thread only.
 */
class NowPlayingWatcher(private val context: Context, private val onChange: (NowPlaying?) -> Unit) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var controllers: List<MediaController> = emptyList()
    private var lastArt: Bitmap? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() = publish()
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { follow(it.orEmpty()) }

    /** False when Kirie has no notification access. */
    fun start(): Boolean {
        if (manager == null || !NotificationStore.isAccessGranted(context)) return false
        return try {
            val component = KirieNotificationListener.component(context)
            manager.addOnActiveSessionsChangedListener(sessions, component, handler)
            follow(manager.getActiveSessions(component))
            true
        } catch (e: SecurityException) {
            Log.w("KirieMedia", "No access to media sessions", e)
            false
        }
    }

    fun stop() {
        manager?.removeOnActiveSessionsChangedListener(sessions)
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = emptyList()
    }

    private fun follow(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        // Every session, not only the one shown: another app may start playing.
        list.forEach { it.registerCallback(callback, handler) }
        publish()
    }

    private fun publish() {
        val withMedia = controllers.mapNotNull(::read)
        val shown = withMedia.firstOrNull { it.playing } ?: withMedia.firstOrNull()
        lastArt = shown?.art
        onChange(shown)
    }

    /** Every read hands out a new copy of the same cover: keep the old one, so nothing is worked out again on each pause or seek. */
    private fun keep(art: Bitmap?): Bitmap? = lastArt?.takeIf { art != null && it.sameAs(art) } ?: art

    private fun read(c: MediaController): NowPlaying? {
        val meta = c.metadata ?: return null
        val title = meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty()
            .ifBlank { meta.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty() }
        if (title.isBlank()) return null
        val state = c.playbackState
        // Stopped or never started: nothing is on.
        if (state == null || state.state == PlaybackState.STATE_NONE || state.state == PlaybackState.STATE_STOPPED) return null
        val actions = state.actions
        return NowPlaying(
            controller = c,
            packageName = c.packageName,
            title = title,
            artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
                .ifBlank { meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty() }
                .ifBlank { meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty() },
            art = keep(
                meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
            ),
            playing = state.state == PlaybackState.STATE_PLAYING || state.state == PlaybackState.STATE_BUFFERING,
            canSkipBack = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
            canSkipNext = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
            durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION),
            positionMs = state.position,
            positionAt = state.lastPositionUpdateTime,
            speed = state.playbackSpeed,
            shuffleAction = state.customActions.firstOrNull { NowPlaying.isShuffle(it.action, it.name) },
        )
    }
}

/** Picks a cover's main colour. */
object CoverColour {
    /** The cover's colour as ARGB, or null when it is all but grey. */
    fun of(art: Bitmap): Int? = try {
        // Hardware bitmaps can't be read back; copy those first.
        val soft = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
        val small = Bitmap.createScaledBitmap(soft, SIDE, SIDE, true)
        val pixels = IntArray(SIDE * SIDE)
        small.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
        dominant(pixels)
    } catch (e: Exception) {
        null
    }

    /** The cover as a soft wash of its own colours, to lay behind text. Small, so it is meant to be stretched. */
    fun wash(art: Bitmap): Bitmap? = try {
        val soft = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
        // Down to a few pixels and back up in steps, smoothing each time: a blur on every Android version.
        val tiny = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(soft, SIDE, SIDE, true), 6, 6, true)
        Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(tiny, SIDE, SIDE, true), SIDE * 4, SIDE * 4, true)
    } catch (e: Exception) {
        null
    }

    /**
     * The strongest hue: pixels vote for one of 12 hue groups with their colourfulness, and the
     * winning group's average is the answer. A plain average of a colourful cover is mud.
     */
    fun dominant(pixels: IntArray): Int? {
        val weight = FloatArray(BINS)
        val r = FloatArray(BINS); val g = FloatArray(BINS); val b = FloatArray(BINS)
        var total = 0f
        for (p in pixels) {
            val pr = (p shr 16 and 0xFF) / 255f
            val pg = (p shr 8 and 0xFF) / 255f
            val pb = (p and 0xFF) / 255f
            val max = maxOf(pr, pg, pb)
            val chroma = max - minOf(pr, pg, pb)
            if (chroma < 0.08f) continue
            val hue = when (max) {
                pr -> ((pg - pb) / chroma + 6f) % 6f
                pg -> (pb - pr) / chroma + 2f
                else -> (pr - pg) / chroma + 4f
            }
            val i = (hue / 6f * BINS).toInt().coerceIn(0, BINS - 1)
            weight[i] += chroma; r[i] += pr * chroma; g[i] += pg * chroma; b[i] += pb * chroma
            total += chroma
        }
        if (pixels.isEmpty() || total / pixels.size < 0.03f) return null
        val best = weight.indices.maxByOrNull { weight[it] } ?: return null
        val w = weight[best]
        fun channel(sum: Float) = (sum / w * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r[best]) shl 16) or (channel(g[best]) shl 8) or channel(b[best])
    }

    private const val SIDE = 24
    private const val BINS = 12
}
