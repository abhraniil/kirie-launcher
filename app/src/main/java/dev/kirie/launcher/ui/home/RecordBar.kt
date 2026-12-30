package dev.kirie.launcher.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.KirieMotion
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val SoftBlack = Color(0xFF1C1C1F)
private val Vinyl = Color(0xFF141416)
private val Groove = Color(0xFF2E2F35)
private val Coral = Color(0xFFFF8A70)

/** How the record is turning: its angle, how close to full speed it is (0 to 1), and seconds spent turning. */
private class Spin(val angle: FloatState, val level: FloatState, val time: FloatState)

/**
 * A turntable that winds up when the music starts and runs down when it stops. It only asks for
 * frames while it moves and can be seen, and stays still with animations off in Android's settings.
 */
@Composable
private fun rememberSpin(playing: Boolean): Spin {
    val angle = remember { mutableFloatStateOf(0f) }
    val level = remember { mutableFloatStateOf(0f) }
    val time = remember { mutableFloatStateOf(0f) }
    WhileSeen(playing) {
        if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) {
            level.floatValue = 0f
            return@WhileSeen
        }
        val target = if (playing) 1f else 0f
        var last = withInfiniteAnimationFrameNanos { it }
        while (playing || level.floatValue > 0f) {
            val now = withInfiniteAnimationFrameNanos { it }
            val step = ((now - last) / 1e9f).coerceIn(0f, 0.1f)
            last = now
            val next = level.floatValue + (target - level.floatValue) * minOf(1f, step * 3f)
            level.floatValue = if (!playing && next < 0.02f) 0f else next
            angle.floatValue = (angle.floatValue + step * DEGREES_A_SECOND * level.floatValue) % 360f
            time.floatValue += step
        }
    }
    return remember { Spin(angle, level, time) }
}

private const val DEGREES_A_SECOND = 45f

/**
 * The one-row player: the cover as a record that turns while the music plays, progress running
 * round it, and a dark bar with the song, shuffle, previous, play or pause, and next. Shuffle is
 * there only when the player offers it.
 */
@Composable
internal fun RecordBar(state: PlayerState, actions: PlayerActions) {
    val base = widgetLook()
    val cover = state.cover
    val accent = remember(cover) { cover?.tint?.let { tonalLook(Color(it), dark = true).strong } ?: Coral }
    val look = remember(base, accent) {
        base.copy(fill = SolidColor(SoftBlack), bright = Color.White, dim = Color.White.copy(alpha = 0.72f), faint = Color.White.copy(alpha = 0.2f), strong = accent, dark = true)
    }
    val spin = rememberSpin(state.playing)
    CompositionLocalProvider(LocalWidgetLook provides look) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.CenterStart) {
            val disc = minOf(maxHeight, maxWidth * 0.28f, 112.dp)
            val bar = if (maxHeight > 80.dp) minOf(maxHeight, disc) - 6.dp else maxHeight
            val end = minOf(bar / 2, 40.dp)
            val shape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = end, bottomEnd = end)
            Column(
                Modifier
                    .padding(start = disc / 2)
                    .fillMaxWidth()
                    .height(bar)
                    .shadow(6.dp, shape)
                    .background(SoftBlack, shape)
                    .padding(start = disc / 2 + 10.dp, end = 14.dp, top = 6.dp, bottom = 2.dp),
            ) {
                Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(15.dp.caption(), look.bright, FontWeight.Bold))
                if (bar >= 76.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Bars(spin, accent)
                        if (state.artist.isNotBlank()) {
                            Text(state.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(12.5.dp.caption(), look.dim))
                        }
                    }
                }
                Keys(state, actions, Modifier.weight(1f).fillMaxWidth())
            }
            Record(state, spin, accent, disc)
        }
    }
}

@Composable
private fun Record(state: PlayerState, spin: Spin, accent: Color, side: Dp) {
    val cover = state.cover
    Box(Modifier.size(side).shadow(6.dp, CircleShape).background(Vinyl, CircleShape), contentAlignment = Alignment.Center) {
        // Everything that turns is in one layer, so turning it redraws nothing.
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.angle.floatValue }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                for (i in 0..3) drawCircle(Groove, r * (0.66f + i * 0.07f), style = Stroke(1.dp.toPx()))
            }
            val label = Modifier.size(side * 0.62f).clip(CircleShape)
            if (cover != null) {
                Image(cover.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = label)
            } else {
                Box(label.background(accent), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Vinyl, modifier = Modifier.size(side * 0.34f).padding(bottom = 6.dp))
                }
            }
            Box(Modifier.size(side * 0.08f).background(Vinyl, CircleShape))
        }
        // Progress round the edge; a plain rim for radio and live streams.
        Canvas(Modifier.fillMaxSize()) {
            val pen = 3.dp.toPx()
            val inset = Offset(pen / 2, pen / 2)
            val box = Size(size.width - pen, size.height - pen)
            drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, useCenter = false, topLeft = inset, size = box, style = Stroke(pen))
            val done = state.progress?.floatValue ?: return@Canvas
            drawArc(accent, -90f, 360f * done.coerceIn(0f, 1f), useCenter = false, topLeft = inset, size = box, style = Stroke(pen, cap = StrokeCap.Round))
        }
    }
}

/** Three little level bars beside the artist: they dance while it plays and settle when it stops. */
@Composable
private fun Bars(spin: Spin, color: Color) {
    Canvas(Modifier.padding(end = 6.dp).width(11.dp).height(11.dp)) {
        val bar = size.width / 5
        for (i in 0..2) {
            val wave = abs(sin(spin.time.floatValue * (5.3f + i * 1.7f) + i * 1.3f))
            val tall = size.height * (0.25f + 0.75f * wave * spin.level.floatValue)
            drawRoundRect(color, Offset(i * bar * 2, size.height - tall), Size(bar, tall), CornerRadius(bar / 2))
        }
    }
}

@Composable
private fun Keys(state: PlayerState, actions: PlayerActions, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val shuffle = actions.shuffle
        val side = minOf(48.dp, maxHeight, maxWidth / if (shuffle == null) 3 else 4)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (shuffle != null) ShuffleKey(side, state.shuffleOn, shuffle)
            Key(Icons.Rounded.SkipPrevious, "Previous", side, state.canSkipBack, actions.back)
            val play = rememberTap(actions.playPause)
            val label = if (state.playing) "Pause" else "Play"
            Box(
                Modifier.size(side).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = play),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(minOf(side, 42.dp)).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Crossfade(state.playing, animationSpec = KirieMotion.effects(), label = "play") { playing ->
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(minOf(side, 42.dp) * 0.62f), SoftBlack)
                    }
                }
            }
            Key(Icons.Rounded.SkipNext, "Next", side, state.canSkipNext, actions.next)
        }
    }
}

/** Lit in the accent while the player says shuffle is on; it turns once on a tap, for players that don't say. */
@Composable
private fun ShuffleKey(side: Dp, on: Boolean, onShuffle: () -> Unit) {
    val turn = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val tint = if (on) widgetLook().strong else Color.White
    Key(Icons.Rounded.Shuffle, if (on) "Shuffle on" else "Shuffle", side, enabled = true, modifier = Modifier.graphicsLayer { rotationX = turn.value }, tint = tint) {
        onShuffle()
        scope.launch {
            turn.snapTo(0f)
            turn.animateTo(360f, KirieMotion.spatial())
        }
    }
}

@Composable
private fun Key(icon: ImageVector, label: String, side: Dp, enabled: Boolean, onClick: () -> Unit) =
    Key(icon, label, side, enabled, Modifier, Color.White, onClick)

@Composable
private fun Key(icon: ImageVector, label: String, side: Dp, enabled: Boolean, modifier: Modifier, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(side).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = rememberTap(onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, modifier.size(minOf(side * 0.56f, 26.dp)), if (enabled) tint else tint.copy(alpha = 0.35f))
    }
}
