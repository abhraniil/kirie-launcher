package dev.kirie.launcher.ui.home

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.composed
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Gesture
import kotlin.math.abs
import kotlin.math.hypot

/** Something a finger can take hold of and pull up or down: the app drawer. */
interface FingerDriven {
    fun grab()

    /** The finger moved [dy] px; negative is up. */
    fun moveBy(dy: Float)

    /** The finger let go at [velocity] px per second (negative is up), 0 when the touch was cancelled. */
    fun letGo(velocity: Float)
}

/** What a swipe up on the home screen pulls along with the finger, while [allowed]. */
class SwipeUpTarget(val target: FingerDriven, val allowed: () -> Boolean)

/**
 * Swipes, pinches and two-finger swipes on the home screen.
 *
 * It listens after the icons, widgets and pager have had the touch (the main pass), so a
 * one-finger swipe that a child used (dragging an icon, flipping pages) is ignored. Once a
 * second finger is down, it consumes the touch so the pager doesn't flip pages under a pinch.
 *
 * With [swipeUp], a swipe up is not reported at its end but handed over as it happens.
 */
fun Modifier.homeGestures(swipeUp: SwipeUpTarget? = null, onGesture: (Gesture) -> Unit): Modifier = pointerInput(swipeUp) {
    val threshold = 64.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val velocity = VelocityTracker()
        velocity.addPointerInputChange(down)
        val track = GestureTrack()
        var goingUp = false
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
                    if (change.id == down.id) velocity.addPointerInputChange(change)
                }
                if (swipeUp != null) {
                    // Claimed one event after the slop is passed: a list inside an app widget
                    // asks for the touch only after this pass, and then its scrolling wins.
                    if (goingUp && !track.childUsed && pressed.isNotEmpty() && swipeUp.allowed()) {
                        event.changes.forEach { it.consume() }
                        follow(down.id, swipeUp.target, velocity, PointerEventPass.Main)
                        return@awaitEachGesture
                    }
                    goingUp = track.dy < -viewConfiguration.touchSlop && abs(track.dy) > abs(track.dx)
                }
            }
        } while (event.changes.any { it.pressed })
        classify(track, threshold)?.let(onGesture)
    }
}

/**
 * Lets the finger catch [target] while it is still [moving], before anything drawn on it sees
 * the touch. Taps and sideways swipes pass through.
 */
fun Modifier.catchable(target: FingerDriven, moving: () -> Boolean): Modifier = pointerInput(target) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!moving()) return@awaitEachGesture
        val velocity = VelocityTracker()
        velocity.addPointerInputChange(down)
        var travelled = Offset.Zero
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) return@awaitEachGesture
            velocity.addPointerInputChange(change)
            travelled += change.positionChangeIgnoreConsumed()
            if (abs(travelled.x) > viewConfiguration.touchSlop) return@awaitEachGesture
            if (abs(travelled.y) > viewConfiguration.touchSlop) {
                change.consume()
                follow(down.id, target, velocity, PointerEventPass.Initial)
                return@awaitEachGesture
            }
        }
    }
}

/** Moves [target] with finger [id] until it lifts. */
private suspend fun AwaitPointerEventScope.follow(id: PointerId, target: FingerDriven, velocity: VelocityTracker, pass: PointerEventPass) {
    var released = false
    target.grab()
    try {
        while (!released) {
            val event = awaitPointerEvent(pass)
            val change = event.changes.firstOrNull { it.id == id }
            // A touch the system takes away (its own Home swipe) ends as an already consumed lift.
            val cancelled = change == null || (!change.pressed && change.isConsumed)
            if (change != null) velocity.addPointerInputChange(change)
            if (change == null || !change.pressed) {
                released = true
                // When frames drop, the last stretch of a swipe arrives only with the lift.
                if (change != null && !cancelled) target.moveBy(change.positionChangeIgnoreConsumed().y)
                target.letGo(if (cancelled) 0f else velocity.calculateVelocity().y)
            } else {
                target.moveBy(change.positionChangeIgnoreConsumed().y)
            }
            event.changes.forEach { it.consume() }
        }
    } finally {
        if (!released) target.letGo(0f)
    }
}

/**
 * A swipe up or down that starts here runs [up] or [down] instead of the home screen's own swipe.
 * It takes the touch once it clearly goes a way that has something to run, so taps, long presses,
 * drags and page flips work as before.
 */
internal fun Modifier.swipeActions(up: (() -> Unit)?, down: (() -> Unit)? = null): Modifier = if (up == null && down == null) this else composed {
    val runUp by rememberUpdatedState(up)
    val runDown by rememberUpdatedState(down)
    val haptics = LocalHapticFeedback.current
    pointerInput(Unit) {
        val far = 24.dp.toPx()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            var moved = Offset.Zero
            var taken = false
            while (true) {
                val event = awaitPointerEvent()
                // A second finger makes it a pinch or a two-finger swipe.
                if (event.changes.size > 1 && !taken) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == first.id } ?: return@awaitEachGesture
                // An icon being dragged, or the system took the touch away.
                if (change.isConsumed) return@awaitEachGesture
                moved += change.positionChange()
                if (!taken && moved.getDistance() > viewConfiguration.touchSlop) {
                    if (abs(moved.y) < abs(moved.x) || (if (moved.y < 0f) runUp else runDown) == null) return@awaitEachGesture
                    taken = true
                }
                if (taken) change.consume()
                if (!change.pressed) {
                    val action = if (moved.y < -far) runUp else if (moved.y > far) runDown else null
                    if (taken && action != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        action()
                    }
                    return@awaitEachGesture
                }
            }
        }
    }
}

/** How far in from a side a swipe has to start to count as coming from that edge. */
private val EDGE = 28.dp

/** Android lets an app keep at most this much of an edge from its own back gesture. */
private val KEPT = 200.dp

/**
 * Swipes inward from the left or right edge (Ultimate). Put on the home screen around its pages: it
 * looks first, so such a swipe turns no page. Only the sides that have something to run are watched,
 * and only in a band in the middle, which the phone's back gesture leaves to Kirie.
 */
internal fun Modifier.edgeSwipes(left: (() -> Unit)?, right: (() -> Unit)?): Modifier = if (left == null && right == null) this else composed {
    val runLeft by rememberUpdatedState(left)
    val runRight by rememberUpdatedState(right)
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edge = with(density) { EDGE.toPx() }
    val band = with(density) { KEPT.toPx() }
    val sides = Modifier
        .then(if (left != null) Modifier.systemGestureExclusion { Rect(0f, (it.size.height - band) / 2, edge, (it.size.height + band) / 2) } else Modifier)
        .then(
            if (right != null) Modifier.systemGestureExclusion { Rect(it.size.width - edge, (it.size.height - band) / 2, it.size.width.toFloat(), (it.size.height + band) / 2) }
            else Modifier,
        )
    sides.pointerInput(Unit) {
        val far = 48.dp.toPx()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val fromLeft = first.position.x <= edge
            if (!fromLeft && first.position.x < size.width - edge) return@awaitEachGesture
            if (abs(first.position.y - size.height / 2f) > band / 2) return@awaitEachGesture
            if ((if (fromLeft) runLeft else runRight) == null) return@awaitEachGesture
            var moved = Offset.Zero
            var taken = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size > 1 && !taken) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == first.id } ?: return@awaitEachGesture
                moved += change.positionChange()
                val inward = if (fromLeft) moved.x else -moved.x
                if (!taken && moved.getDistance() > viewConfiguration.touchSlop) {
                    if (inward <= abs(moved.y)) return@awaitEachGesture
                    taken = true
                }
                if (taken) change.consume()
                if (!change.pressed) {
                    if (taken && inward > far) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        (if (fromLeft) runLeft else runRight)?.invoke()
                    }
                    return@awaitEachGesture
                }
            }
        }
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
