package dev.kirie.launcher.ui.home

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.media.CoverColour
import dev.kirie.launcher.media.LastTrack
import dev.kirie.launcher.media.LastTracks
import dev.kirie.launcher.media.NowPlaying
import dev.kirie.launcher.media.NowPlayingWatcher
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/** What a song looks like: its cover, that cover washed out to lay behind text, and its main colour. */
internal class CoverArt(val image: ImageBitmap, val wash: ImageBitmap?, val tint: Int?)

/** Everything the player card draws, apart from the buttons' actions. */
internal class PlayerState(
    val title: String,
    val artist: String,
    val cover: CoverArt?,
    val playing: Boolean,
    val canSkipBack: Boolean,
    val canSkipNext: Boolean,
    /** How far through it is, 0 to 1, read while drawing; null for radio and live streams. */
    val progress: FloatState?,
    val shuffleOn: Boolean = false,
)

internal class PlayerActions(
    val back: () -> Unit,
    val playPause: () -> Unit,
    val next: () -> Unit,
    /** Null when the player offers no shuffle. Only the one-row player shows it. */
    val shuffle: (() -> Unit)? = null,
)

/**
 * What's playing. The cover is the card: large at the side or behind everything, and its colours
 * fill the rest. Tap opens the player. Works with every app that shows media controls in the
 * notification shade; needs notification access, and says so until it has it.
 */
@Composable
internal fun NowPlayingWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(true) }
    var now by remember { mutableStateOf<NowPlaying?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        // Only while Kirie is on screen. Coming back also notices access that was just granted.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val watcher = NowPlayingWatcher(context) { now = it }
            allowed = watcher.start()
            if (!allowed) now = null
            try {
                awaitCancellation()
            } finally {
                watcher.stop()
            }
        }
    }
    // The song last seen stays on the card after the player stops or its notification is swiped away.
    var last by remember { mutableStateOf(LastTracks.current) }
    LaunchedEffect(Unit) {
        if (last == null) last = withContext(Dispatchers.IO) { LastTracks.load(context) }
    }
    LaunchedEffect(now?.packageName, now?.title, now?.artist, now?.art) {
        val playing = now ?: return@LaunchedEffect
        val track = LastTracks.see(playing.packageName, playing.title, playing.artist, playing.art)
        last = track
        withContext(Dispatchers.IO) { LastTracks.save(context, track) }
    }
    val resting = last?.takeIf { allowed && now == null && context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
    val art = if (now != null) now?.art else resting?.art
    val scope = rememberCoroutineScope()
    // Asks the player to carry on; one that is gone for good is opened instead.
    fun resume(track: LastTrack) {
        sendPlayKey(context)
        scope.launch {
            delay(3_000)
            if (now == null && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) openApp(context, track.packageName)
        }
    }
    val cover by produceState<CoverArt?>(null, art) {
        // The last cover stays up until the next one is ready, instead of flashing the plain card.
        value = if (art == null) null else withContext(Dispatchers.Default) {
            CoverArt(art.asImageBitmap(), CoverColour.wash(art)?.asImageBitmap(), CoverColour.of(art))
        }
    }

    WidgetFrame(item, drag, draggable, "Now playing", menuActions, onLongPress, onClick = {
        val playing = now
        when {
            !allowed -> SystemActions.openNotificationAccess(context)
            playing != null -> openPlayer(context, playing)
            resting != null -> openApp(context, resting.packageName)
            else -> SystemActions.startIntent(
                context,
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC),
                "No music app found",
            )
        }
    }) {
        val playing = now
        PlayerCard(
            playing?.let { PlayerState(it.title, it.artist, cover, it.playing, it.canSkipBack, it.canSkipNext, rememberProgress(it), it.shuffleOn) }
                ?: resting?.let { PlayerState(it.title, it.artist, cover, playing = false, canSkipBack = false, canSkipNext = false, progress = null) },
            allowed,
            PlayerActions(
                back = { playing?.previous() },
                playPause = { if (playing != null) playing.playPause() else resting?.let(::resume) },
                next = { playing?.next() },
                shuffle = playing?.takeIf { it.shuffleAction != null }?.let { it::shuffle },
            ),
        )
    }
}

/** How far through [playing] is, moved on each second while it plays and can be seen; null when the app doesn't say. */
@Composable
private fun rememberProgress(playing: NowPlaying): FloatState? {
    val fraction = remember(playing) { mutableFloatStateOf(playing.fraction()) }
    WhileSeen(playing) {
        while (true) {
            fraction.floatValue = playing.fraction()
            if (!playing.playing) break
            delay(1_000)
        }
    }
    return fraction.takeIf { playing.durationMs > 0 && playing.fraction() >= 0f }
}

/** White on the cover's own colours, darkened enough to read; the play button takes the cover's hue. */
private fun coverLook(cover: CoverArt, base: WidgetLook): WidgetLook {
    val tones = cover.tint?.let { tonalLook(Color(it), dark = true) } ?: tonalLook(Color.Gray, dark = true)
    return base.copy(
        fill = tones.fill,
        bright = Color.White,
        dim = Color.White.copy(alpha = 0.88f),
        faint = Color.White.copy(alpha = 0.28f),
        strong = tones.strong,
        onStrong = tones.onStrong,
        soft = Color.White.copy(alpha = 0.16f),
        container = tones.container,
        dark = true,
    )
}

/** The card for [state], or an invitation when nothing is playing ([allowed]) or Kirie may not know. */
@Composable
internal fun PlayerCard(state: PlayerState?, allowed: Boolean, actions: PlayerActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Wide and one row tall (inside the card's 6dp margin): the record bar.
        if (state != null && maxWidth >= 252.dp && maxHeight < 142.dp) RecordBar(state, actions)
        else CardPlayer(state, allowed, actions)
    }
}

@Composable
private fun CardPlayer(state: PlayerState?, allowed: Boolean, actions: PlayerActions) {
    val base = widgetLook()
    val cover = state?.cover
    val look = remember(cover, base) { if (cover == null) base else coverLook(cover, base) }
    Glass(look = look, corners = remember { WidgetShape(28.dp, pillRatio = Float.MAX_VALUE) }) {
        val wash = cover?.wash
        if (wash != null) {
            Image(
                wash,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    drawRect(Color.Black.copy(alpha = 0.62f))
                },
            )
        }
        if (state == null) NothingPlaying(allowed) else Player(state, actions)
    }
}

/** Opens the player's own screen for this session, or else its app. */
private fun openPlayer(context: Context, playing: NowPlaying) {
    val screen = playing.controller.sessionActivity
    if (screen != null) {
        try {
            // Android 14+ asks the sender to say its (visible) window may start the activity.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                screen.send(context, 0, null, null, null, null, options.toBundle())
            } else {
                screen.send()
            }
            return
        } catch (e: PendingIntent.CanceledException) {
            // The player took it back: open the app instead.
        }
    }
    openApp(context, playing.packageName)
}

private fun openApp(context: Context, packageName: String) {
    context.packageManager.getLaunchIntentForPackage(packageName)?.let { SystemActions.startIntent(context, it) }
}

/** A headset's play button: Android hands it to whichever app played last, starting it if need be. */
private fun sendPlayKey(context: Context) {
    val audio = context.getSystemService(AudioManager::class.java) ?: return
    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY))
    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY))
}

@Composable
private fun NothingPlaying(allowed: Boolean) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        // A wide card keeps note and words together in the middle, however tall it is.
        val besides = maxHeight < 130.dp || maxWidth >= 240.dp
        val icon = minOf(maxHeight, maxWidth * 0.3f, if (maxHeight < 130.dp) 72.dp else 92.dp)
        val note = @Composable {
            Box(Modifier.size(icon).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(icon * 0.5f))
            }
        }
        val words = @Composable {
            Text(
                if (allowed) "Nothing playing" else "Now playing",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold),
            )
            Text(
                if (allowed) "Tap to open your music" else "Tap to allow notification access",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = widgetText(13.dp.caption(), look.dim),
            )
        }
        if (besides) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            note()
            Column(Modifier.padding(start = 14.dp)) { words() }
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            note()
            Column { words() }
        }
    }
}

@Composable
private fun Player(state: PlayerState, actions: PlayerActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val low = h < 130.dp
        when {
            w < 130.dp && low -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { PlayButton(state, actions, 52.dp) }
            // Two cells by one: only what matters, and no skipping.
            w < 240.dp && low -> Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Titles(state, 15.dp, Modifier.weight(1f).padding(end = 8.dp), lines = 2)
                PlayButton(state, actions, 52.dp)
            }
            // Upright: the cover fills the card and fades to dark under the words.
            w < 240.dp -> Box(Modifier.fillMaxSize()) {
                Cover(
                    state,
                    if (state.cover == null) Modifier.fillMaxWidth().height(h * 0.4f)
                    else Modifier.fillMaxSize().drawWithContent {
                        drawContent()
                        drawRect(CoverFade)
                    },
                )
                val skip = minOf(48.dp, (w - 24.dp - 52.dp) / 2)
                Column(Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    Titles(state, 17.dp)
                    Progress(state, Modifier.padding(top = 8.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SkipButton(Icons.Rounded.SkipPrevious, "Previous", skip, state.canSkipBack, actions.back)
                        PlayButton(state, actions, 52.dp)
                        SkipButton(Icons.Rounded.SkipNext, "Next", skip, state.canSkipNext, actions.next)
                    }
                }
            }
            else -> Row(Modifier.fillMaxSize()) {
                val side = minOf(h, w * 0.44f)
                val skip = minOf(48.dp, (w - side - 32.dp - 64.dp) / 2)
                Cover(state, Modifier.fillMaxHeight().width(side))
                Column(Modifier.weight(1f).fillMaxHeight().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Titles(state, 20.dp, lines = 2)
                    Column {
                        Progress(state)
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            SkipButton(Icons.Rounded.SkipPrevious, "Previous", skip, state.canSkipBack, actions.back)
                            PlayButton(state, actions, 64.dp)
                            SkipButton(Icons.Rounded.SkipNext, "Next", skip, state.canSkipNext, actions.next)
                        }
                    }
                }
            }
        }
    }
}

/** Dark enough from where the words start that white reads on a white cover. */
private val CoverFade = Brush.verticalGradient(
    0f to Color.Transparent,
    0.22f to Color.Black.copy(alpha = 0.12f),
    0.42f to Color.Black.copy(alpha = 0.68f),
    1f to Color.Black.copy(alpha = 0.84f),
)

@Composable
private fun Cover(state: PlayerState, modifier: Modifier) {
    val look = widgetLook()
    val cover = state.cover
    if (cover != null) {
        Image(cover.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.clipToBounds())
    } else {
        // No cover: a note on a full accent tone.
        BoxWithConstraints(modifier.background(look.container), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = look.bright, modifier = Modifier.size(minOf(maxWidth, maxHeight) * 0.42f))
        }
    }
}

@Composable
private fun Titles(state: PlayerState, size: Dp, modifier: Modifier = Modifier, lines: Int = 1) {
    val look = widgetLook()
    Column(modifier) {
        Text(state.title, maxLines = lines, overflow = TextOverflow.Ellipsis, style = widgetText(size.caption(), look.bright, FontWeight.Bold))
        if (state.artist.isNotBlank()) {
            Text(state.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(minOf(size * 0.84f, 15.dp).caption(), look.dim))
        }
    }
}

/** How far through it is: a wave while it plays that lies flat when paused; nothing for radio and live streams. */
@Composable
private fun Progress(state: PlayerState, modifier: Modifier = Modifier) {
    val progress = state.progress ?: return
    val look = widgetLook()
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val pen = 4.dp.toPx()
        val y = size.height / 2
        val left = pen / 2
        val run = size.width - pen
        val end = left + run * progress.floatValue.coerceIn(0f, 1f)
        // Kept apart from the played part, whose round end would otherwise melt into it.
        val rest = end + pen * 2
        if (rest < left + run) drawLine(look.faint, Offset(rest, y), Offset(left + run, y), pen, StrokeCap.Round)
        if (!state.playing) {
            drawLine(look.strong, Offset(left, y), Offset(end, y), pen, StrokeCap.Round)
        } else {
            val wave = Path()
            val length = 18.dp.toPx()
            val height = 3.dp.toPx()
            var x = left
            wave.moveTo(x, y)
            while (x < end) {
                x = minOf(x + 2.dp.toPx(), end)
                wave.lineTo(x, y + height * sin((x - left) / length * 2 * PI).toFloat())
            }
            drawPath(wave, look.strong, style = Stroke(pen, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** The one big button: round to play, squarer to pause, as in Material's own player. */
@Composable
private fun PlayButton(state: PlayerState, actions: PlayerActions, side: Dp) {
    val look = widgetLook()
    RoundButton(
        if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        if (state.playing) "Pause" else "Play",
        side, look.strong, look.onStrong,
        shape = if (state.playing) RoundedCornerShape(32) else CircleShape,
        onClick = actions.playPause,
    )
}

@Composable
private fun SkipButton(icon: ImageVector, label: String, side: Dp, enabled: Boolean, onClick: () -> Unit) =
    RoundButton(icon, label, side, Color.Transparent, widgetLook().bright, enabled = enabled, onClick = onClick)

@Composable
private fun RoundButton(
    icon: ImageVector,
    label: String,
    side: Dp,
    fill: Color,
    tint: Color,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(side)
            .clip(shape)
            .background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = rememberTap(onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) tint else tint.copy(alpha = 0.35f), modifier = Modifier.size(side * 0.56f))
    }
}
