package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.delay

/**
 * Mindful pause: before an app the person chose opens, a circle that breathes, a ring that runs
 * out and how often they opened the app today. "Open" wakes up when the ring is gone; "Not now"
 * is always there.
 */
@Composable
fun MindfulPause(
    app: AppInfo,
    opensToday: Int,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    seconds: Int = PAUSE_SECONDS,
    /** Opens a day the person allowed; 0 for no limit. */
    dailyLimit: Int = 0,
) {
    val colors = KirieTheme.colors
    val overLimit = dailyLimit > 0 && opensToday >= dailyLimit
    // Past the limit the pause is three times as long (at least 15 s): still possible, never instant.
    val wait = if (overLimit) maxOf(seconds * 3, 15) else seconds
    var left by rememberSaveable(app.key) { mutableIntStateOf(wait) }
    LaunchedEffect(app.key) {
        while (left > 0) {
            delay(1000)
            left--
        }
    }
    Dialog(onDismissRequest = onCancel) {
        DismissOnHome(onCancel)
        KirieSheet {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
            ) {
                BreathingIcon(app, left, wait)
                Text(
                    if (overLimit) "That's your limit" else "Take a breath",
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp, color = colors.ink),
                    modifier = Modifier.padding(top = 20.dp),
                )
                Text(
                    when {
                        overLimit -> "You opened ${app.label} $opensToday ${if (opensToday == 1) "time" else "times"} today. Your limit is $dailyLimit."
                        opensToday == 0 -> "You haven't opened ${app.label} yet today."
                        opensToday == 1 -> "You opened ${app.label} once today."
                        else -> "You opened ${app.label} $opensToday times today."
                    },
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFamily = Brand, fontSize = 16.sp, lineHeight = 22.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 6.dp),
                )
                // More dots than this don't fit on one line, and nobody counts them.
                if (dailyLimit in 1..10) LimitDots(opensToday, dailyLimit, Modifier.padding(top = 16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp),
                ) {
                    KirieButton(if (left > 0) "Open in $left" else "Open", onOpen, Modifier.weight(1f), enabled = left == 0)
                    KirieButton("Not now", onCancel, Modifier.weight(1f), tone = ButtonTone.FILLED)
                }
            }
        }
    }
}

/** The app's icon in a circle that slowly grows and shrinks, inside a ring that shows the time left. */
@Composable
private fun BreathingIcon(app: AppInfo, left: Int, wait: Int) {
    val colors = KirieTheme.colors
    val breath = rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0.74f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    // One long run, picking up from [left] after a rotation.
    val ring = remember { Animatable(left.toFloat() / wait) }
    LaunchedEffect(Unit) { ring.animateTo(0f, tween(left * 1000, easing = LinearEasing)) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(144.dp)
            .drawBehind {
                val width = 5.dp.toPx()
                val sweep = 360f * ring.value
                if (sweep > 0f) {
                    drawArc(
                        colors.accent, startAngle = -90f, sweepAngle = sweep, useCenter = false,
                        topLeft = Offset(width / 2, width / 2), size = Size(size.width - width, size.height - width),
                        style = Stroke(width, cap = StrokeCap.Round),
                    )
                }
            }
            .padding(14.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = breath.value; scaleY = breath.value }
                .background(colors.accentSoft, CircleShape),
        )
        Image(app.icon, contentDescription = null, modifier = Modifier.size(56.dp))
    }
}

/** One dot per allowed open today: filled for each used, the extra ones past the limit in the accent. */
@Composable
private fun LimitDots(used: Int, limit: Int, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val shown = maxOf(limit, minOf(used, limit + 3))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        repeat(shown) { i ->
            val color = when {
                i >= limit -> colors.accent
                i < used -> colors.ink
                else -> colors.well
            }
            Box(Modifier.size(10.dp).background(color, CircleShape))
        }
    }
}

const val PAUSE_SECONDS = 5
