package dev.kirie.launcher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal data class BatteryState(val level: Int, val charging: Boolean, val full: Boolean, val chargeLeftMillis: Long) {
    val low: Boolean get() = level in 0..15 && !charging
    val share: Float get() = level.coerceIn(0, 100) / 100f
    val percent: String get() = if (level < 0) "–" else "$level%"
}

/**
 * Level (0–100, or -1 before the first reading), charging state, and on Android 9+ the
 * system's estimate of how long until full (-1 when it has none).
 */
@Composable
internal fun rememberBattery(): BatteryState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(BatteryState(-1, false, false, -1L)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(BatteryManager::class.java)
        fun read(intent: Intent?) {
            intent ?: return
            val l = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            val full = status == BatteryManager.BATTERY_STATUS_FULL
            val left = if (charging && !full && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { manager?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
            } else -1L
            state = BatteryState(if (l >= 0 && scale > 0) l * 100 / scale else state.level, charging, full, left)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        // ACTION_BATTERY_CHANGED is sticky: registering returns the current state right away.
        read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/** What the battery widgets say beside the percentage. */
internal fun batteryCaption(charging: Boolean, full: Boolean, chargeLeftMillis: Long): String = when {
    full -> "Full"
    !charging -> "Battery"
    chargeLeftMillis <= 0 -> "Charging"
    else -> {
        val minutes = ((chargeLeftMillis + 59_999) / 60_000).toInt()
        if (minutes < 60) "Full in ${minutes}m" else "Full in ${minutes / 60}h ${minutes % 60}m"
    }
}

private fun BatteryState.caption() = if (low) "Low battery" else batteryCaption(charging, full, chargeLeftMillis)

/** The pill is the battery: it fills from the left as far as the phone is charged. */
@Composable
internal fun BatteryPill(battery: BatteryState) {
    val look = widgetLook()
    val fill = if (battery.low) look.warning.copy(alpha = 0.3f) else look.container
    BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind { drawRect(fill, size = Size(size.width * battery.share, size.height)) },
    ) {
        val h = maxHeight
        val room = maxWidth > 120.dp
        Row(Modifier.fillMaxSize().padding(start = h * 0.32f, end = h * 0.3f), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(battery.percent, maxLines = 1, softWrap = false, style = widgetText((h * 0.42f).coerceAtMost(32.dp).numeral(), look.bright, FontWeight.Bold, line = 1.05f))
                Text(battery.caption(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText((h * 0.17f).coerceIn(12.dp, 14.dp).numeral(), look.bright))
            }
            if (room) Icon(
                if (battery.charging) Icons.Rounded.Bolt else Icons.Rounded.BatteryFull,
                contentDescription = null,
                tint = if (battery.low) look.warning else look.bright,
                modifier = Modifier.size((h * 0.36f).coerceAtMost(28.dp)),
            )
        }
    }
}

/** A thick ring, wavy as far as the phone is charged, round a big percentage. Wide cards put the words beside it. */
@Composable
internal fun BatteryRing(battery: BatteryState) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        if (maxWidth < side * 1.35f) {
            Ring(battery, Modifier.size(side).padding(side * 0.08f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RingIcon(battery, side)
                    Text(battery.percent, maxLines = 1, softWrap = false, style = widgetText((side * 0.23f).numeral(), look.bright, FontWeight.Bold, line = 1.05f))
                    Text(
                        battery.caption(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = widgetText((side * 0.075f).coerceIn(12.dp, 15.dp).numeral(), look.dim),
                        modifier = Modifier.padding(horizontal = side * 0.16f),
                    )
                }
            }
        } else {
            Row(Modifier.fillMaxSize().padding(side * 0.09f), verticalAlignment = Alignment.CenterVertically) {
                Ring(battery, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) { RingIcon(battery, side * 1.6f) }
                Column(Modifier.padding(start = side * 0.12f)) {
                    Text(battery.percent, maxLines = 1, softWrap = false, style = widgetText((side * 0.32f).coerceAtMost(72.dp).numeral(), look.bright, FontWeight.Bold, line = 1.05f))
                    Text(battery.caption(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(15.dp.caption(), look.dim))
                }
            }
        }
    }
}

@Composable
private fun RingIcon(battery: BatteryState, side: Dp) {
    val look = widgetLook()
    Icon(
        if (battery.charging) Icons.Rounded.Bolt else Icons.Rounded.BatteryFull,
        contentDescription = null,
        tint = if (battery.low) look.warning else look.strong,
        modifier = Modifier.size(side * 0.13f),
    )
}

@Composable
private fun Ring(battery: BatteryState, modifier: Modifier, content: @Composable () -> Unit) {
    val look = widgetLook()
    val ink: Color = if (battery.low) look.warning else look.strong
    Box(
        modifier.drawWithCache {
            val stroke = size.minDimension * 0.085f
            val wave = stroke * 0.34f
            val r = size.minDimension / 2 - stroke / 2 - wave
            val center = Offset(size.width / 2, size.height / 2)
            val sweep = 360f * battery.share
            // Round ends reach past the arc; the gap keeps the two parts from touching.
            val gap = Math.toDegrees((stroke * 1.7f / r).toDouble()).toFloat()
            val level = if (sweep > 0f) wavyArc(center, r, 0f, if (sweep >= 360f) 360f else maxOf(sweep - gap / 2, 1f), wave) else null
            val rest = if (sweep + gap < 360f - gap / 2) wavyArc(center, r, sweep + gap / 2, 360f - sweep - gap, 0f) else null
            val pen = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                rest?.let { drawPath(it, look.faint, style = pen) }
                level?.let { drawPath(it, ink, style = pen) }
            }
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** An arc from [from] degrees (0 is the top) round [sweep] degrees, with waves [height] high along it. */
private fun wavyArc(c: Offset, r: Float, from: Float, sweep: Float, height: Float): Path {
    val path = Path()
    val steps = (sweep / 1.5f).toInt().coerceAtLeast(2)
    for (i in 0..steps) {
        val degrees = from + sweep * i / steps
        val a = Math.toRadians(degrees.toDouble())
        val rr = r + height * sin(a * WAVES)
        val x = c.x + (rr * sin(a)).toFloat()
        val y = c.y - (rr * cos(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    return path
}

/** Waves in a full ring. */
private const val WAVES = 18
