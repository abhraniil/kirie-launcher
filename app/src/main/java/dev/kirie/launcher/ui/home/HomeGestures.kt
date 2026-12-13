package dev.kirie.launcher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Gesture
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Swipes, pinches and two-finger swipes on the home screen.
 *
 * It listens after the icons, widgets and pager have had the touch (the main pass), so a
 * one-finger swipe that a child used (dragging an icon, flipping pages) is ignored. Once a
 * second finger is down, it consumes the touch so the pager doesn't flip pages under a pinch.
 */
fun Modifier.homeGestures(onGesture: (Gesture) -> Unit): Modifier = pointerInput(Unit) {
    val threshold = 64.dp.toPx()
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val track = GestureTrack()
        do {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val span = spanOf(pressed)
                val centroidY = pressed.map { it.position.y }.average().toFloat()
                if (track.fingers < 2) {
                    track.startSpan = span
                    track.startCentroidY = centroidY
                }
                track.fingers = maxOf(track.fingers, pressed.size)
                track.span = span
                track.centroidY = centroidY
                event.changes.forEach { it.consume() }
            } else if (track.fingers == 1) {
                event.changes.forEach { change ->
                    if (change.isConsumed) track.childUsed = true
                    val d: Offset = change.positionChange()
                    track.dx += d.x
                    track.dy += d.y
                }
            }
        } while (event.changes.any { it.pressed })
        classify(track, threshold)?.let(onGesture)
    }
}

/** What happened during one touch, from first finger down to last finger up. */
internal class GestureTrack {
    var fingers = 1
    var childUsed = false
    var dx = 0f
    var dy = 0f
    var startSpan = 0f
    var span = 0f
    var startCentroidY = 0f
    var centroidY = 0f
}

/** Turns a finished touch into a gesture, or null if it wasn't one. Pure, so it is unit-tested. */
internal fun classify(t: GestureTrack, threshold: Float): Gesture? {
    if (t.fingers == 1) {
        if (t.childUsed || abs(t.dy) < threshold || abs(t.dy) < abs(t.dx)) return null
        return if (t.dy < 0) Gesture.SWIPE_UP else Gesture.SWIPE_DOWN
    }
    if (t.fingers != 2 || t.startSpan <= 0f) return null
    val ratio = t.span / t.startSpan
    val moved = t.centroidY - t.startCentroidY
    return when {
        ratio < 0.7f -> Gesture.PINCH_IN
        ratio > 1.4f -> Gesture.PINCH_OUT
        moved < -threshold -> Gesture.TWO_FINGER_UP
        moved > threshold -> Gesture.TWO_FINGER_DOWN
        else -> null
    }
}

private fun spanOf(pressed: List<PointerInputChange>): Float {
    val a = pressed[0].position
    val b = pressed[1].position
    return hypot(a.x - b.x, a.y - b.y)
}
