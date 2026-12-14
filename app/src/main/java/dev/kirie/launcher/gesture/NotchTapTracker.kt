package dev.kirie.launcher.gesture

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Turns raw touches on the notch strip into gestures. Pure logic, so it can be tested without a device.
 *
 * - One, two or three quick taps: [Result.Taps] with the count. A tap only waits for a follow-up
 *   tap when a longer sequence has an action ([maxTaps]); otherwise it fires at once. While it
 *   waits, [up] returns [Result.Wait] and the caller must call [timeout] after [multiTapTimeoutMs]
 *   unless another touch starts first. Quick extra taps after a sequence fires at [maxTaps] are
 *   ignored, so a triple tap with nothing set for three taps doesn't add a stray single tap.
 * - A finger dragged down from the strip: [Result.PullDown] (open the notification shade, because
 *   the strip sits over the status bar and would otherwise block a pull from that spot). A pull
 *   also drops any taps waiting for a follow-up.
 * - Anything else (a sideways drag, a long press): nothing.
 */
class NotchTapTracker(
    /** Longest gap between one tap's lift and the next tap's touch, in ms. */
    private val multiTapTimeoutMs: Long,
    /** How far a finger may wander and still count as a tap, in pixels. */
    private val touchSlop: Float,
    /** How far down a finger must travel to count as a pull, in pixels. */
    private val pullDistance: Float,
    /** A press held longer than this is not a tap, in ms. */
    private val longPressMs: Long = 500,
) {
    sealed interface Result {
        data object None : Result
        /** A tap landed and may be followed by another: call [timeout] after the multi-tap timeout. */
        data object Wait : Result
        data object PullDown : Result
        data class Taps(val count: Int) : Result
    }

    /** The longest tap sequence that does something (0 to 3). Taps beyond it fire straight away. */
    var maxTaps: Int = 0

    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var moved = false
    private var pulled = false
    private var pending = 0
    private var lastUpAt = 0L
    /**
     * A sequence just fired at [maxTaps]; quick taps right after it belong to it (a triple tap
     * when only double is set), so they are ignored instead of starting a new single tap.
     */
    private var absorbing = false

    fun down(x: Float, y: Float, timeMs: Long) {
        downX = x
        downY = y
        downAt = timeMs
        moved = false
        pulled = false
        // Too slow to continue the sequence: start a new one.
        if (timeMs - lastUpAt > multiTapTimeoutMs) {
            pending = 0
            absorbing = false
        }
    }

    fun move(x: Float, y: Float): Result {
        if (pulled) return Result.None
        if (hypot(x - downX, y - downY) > touchSlop) moved = true
        val dy = y - downY
        if (dy > pullDistance && dy > abs(x - downX)) {
            pulled = true
            pending = 0
            absorbing = false
            return Result.PullDown
        }
        return Result.None
    }

    fun up(x: Float, y: Float, timeMs: Long): Result {
        val isTap = !pulled && !moved && hypot(x - downX, y - downY) <= touchSlop && timeMs - downAt <= longPressMs
        if (!isTap) {
            pending = 0
            absorbing = false
            return Result.None
        }
        if (maxTaps <= 0) return Result.None
        if (absorbing) {
            lastUpAt = timeMs
            return Result.None
        }
        pending++
        if (pending >= maxTaps) {
            val count = pending
            pending = 0
            absorbing = true
            lastUpAt = timeMs
            return Result.Taps(count)
        }
        lastUpAt = timeMs
        return Result.Wait
    }

    /** No further tap came in time: what the taps so far add up to. */
    fun timeout(): Result {
        val count = pending
        pending = 0
        return if (count > 0) Result.Taps(count) else Result.None
    }

    fun cancel() {
        pending = 0
        absorbing = false
    }
}
