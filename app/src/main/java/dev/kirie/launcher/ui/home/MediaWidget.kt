package dev.kirie.launcher.ui.home

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.media.CoverColour
import dev.kirie.launcher.media.NowPlaying
import dev.kirie.launcher.media.NowPlayingWatcher
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private val Sans = FontFamily.SansSerif

/**
 * What's playing: cover, title, artist, a thin progress line and the buttons, on a card tinted
 * from the cover. Tap opens the player. Works with every app that shows media controls in the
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
    val base = widgetLook()
    val cover = now?.art
    val tint by produceState<Int?>(null, cover) {
        value = if (cover == null) null else withContext(Dispatchers.Default) { CoverColour.of(cover) }
    }
    val look = remember(tint, base) { tint?.let { tonalLook(Color(it), base.dark) } ?: base }

    WidgetFrame(item, drag, draggable, "Now playing", menuActions, onLongPress, onClick = {
        val playing = now
        when {
            !allowed -> SystemActions.openNotificationAccess(context)
            playing != null -> openPlayer(context, playing)
            else -> SystemActions.startIntent(
                context,
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC),
                "No music app found",
            )
        }
    }) {
        Glass(look = look) {
            val playing = now
            if (playing == null) NothingPlaying(allowed) else Player(playing)
        }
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
    context.packageManager.getLaunchIntentForPackage(playing.packageName)?.let { SystemActions.startIntent(context, it) }
}

@Composable
private fun NothingPlaying(allowed: Boolean) {
    val look = widgetLook()
    Row(
        Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).background(look.soft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = look.strong, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(
                if (allowed) "Nothing playing" else "Now playing",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = look.bright),
            )
            Text(
                if (allowed) "Tap to open your music" else "Tap to allow notification access",
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 16.sp, color = look.dim),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun Player(playing: NowPlaying) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp)) {
        val narrow = maxWidth < 220.dp
        // One row of cells: buttons beside the text. Taller: buttons under it.
        val short = maxHeight < 118.dp
        when {
            narrow && !short -> Column(Modifier.fillMaxSize().padding(4.dp)) {
                Cover(playing, minOf(this@BoxWithConstraints.maxHeight * 0.36f, 88.dp))
                Spacer(Modifier.weight(1f))
                Titles(playing)
                Progress(playing, Modifier.padding(top = 8.dp))
                Buttons(playing, Modifier.fillMaxWidth().padding(top = 6.dp), back = true, spread = true)
            }
            narrow -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Titles(playing, Modifier.weight(1f).padding(start = 6.dp))
                Buttons(playing, back = false)
            }
            else -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                // One row tall the card is a pill: a round cover follows its end, a square one pokes at it.
                Cover(playing, minOf(this@BoxWithConstraints.maxHeight, this@BoxWithConstraints.maxWidth * 0.36f), if (short) CircleShape else RoundedCornerShape(20.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp), verticalArrangement = Arrangement.Center) {
                    Titles(playing)
                    Progress(playing, Modifier.padding(top = 10.dp))
                    if (!short) Buttons(playing, Modifier.fillMaxWidth().padding(top = 8.dp), back = true, spread = true)
                }
                if (short) Buttons(playing, Modifier.padding(start = 6.dp), back = this@BoxWithConstraints.maxWidth > 320.dp)
            }
        }
    }
}

@Composable
private fun Cover(playing: NowPlaying, side: Dp, shape: Shape = RoundedCornerShape(20.dp)) {
    val look = widgetLook()
    val art = remember(playing.art) { playing.art?.asImageBitmap() }
    Box(
        Modifier.size(side).clip(shape).background(look.soft),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = look.strong, modifier = Modifier.size(side * 0.42f))
    }
}

@Composable
private fun Titles(playing: NowPlaying, modifier: Modifier = Modifier) {
    val look = widgetLook()
    Column(modifier) {
        Text(
            playing.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = look.bright),
        )
        if (playing.artist.isNotBlank()) {
            Text(
                playing.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Sans, fontSize = 12.5.sp, color = look.dim),
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

/** A thin line showing how far through it is; nothing for radio and live streams. */
@Composable
private fun Progress(playing: NowPlaying, modifier: Modifier = Modifier) {
    val look = widgetLook()
    // Only read while drawing, so a playing song redraws one line each second and nothing more.
    var fraction by remember(playing) { mutableFloatStateOf(playing.fraction()) }
    if (playing.fraction() < 0f) return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playing, lifecycle) {
        if (!playing.playing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                fraction = playing.fraction()
                delay(1_000)
            }
        }
    }
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val y = size.height / 2
        val r = size.height / 2
        val end = r + (size.width - 2 * r) * fraction.coerceIn(0f, 1f)
        drawLine(look.faint, Offset(r, y), Offset(size.width - r, y), size.height, StrokeCap.Round)
        drawLine(look.strong, Offset(r, y), Offset(end, y), size.height, StrokeCap.Round)
    }
}

@Composable
private fun Buttons(playing: NowPlaying, modifier: Modifier = Modifier, back: Boolean, spread: Boolean = false) {
    val look = widgetLook()
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (spread) Arrangement.SpaceEvenly else Arrangement.spacedBy(2.dp),
    ) {
        if (back) RoundButton(Icons.Rounded.SkipPrevious, "Previous", 40.dp, Color.Transparent, look.bright, playing.canSkipBack) { playing.previous() }
        RoundButton(if (playing.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing.playing) "Pause" else "Play", 48.dp, look.strong, look.onStrong) { playing.playPause() }
        RoundButton(Icons.Rounded.SkipNext, "Next", 40.dp, Color.Transparent, look.bright, playing.canSkipNext) { playing.next() }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, side: Dp, fill: Color, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(side)
            .clip(CircleShape)
            .background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) tint else tint.copy(alpha = 0.35f), modifier = Modifier.size(side * 0.58f))
    }
}
