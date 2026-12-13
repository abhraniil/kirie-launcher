package dev.kirie.launcher.gesture

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Turns raw touches on the notch strip into gestures. Pure logic, so it can be tested without a device.
 *
 * - Two quick taps close together: [Gesture.DOUBLE_TAP] (take a screenshot).
 * - A finger dragged down from the strip: [Gesture.PULL_DOWN] (open the notification shade, because
 *   the strip sits over the status bar and would otherwise block a pull from that spot).
 * - Anything else (a single tap, a sideways drag): nothing.
 */
class NotchTapTracker(
    private val doubleTapTimeoutMs: Long,
    /** How far a finger may wander and still count as a tap, in pixels. */
    private val touchSlop: Float,
    /** How far down a finger must travel to count as a pull, in pixels. */
    private val pullDistance: Float,
) {
    enum class Gesture { NONE, DOUBLE_TAP, PULL_DOWN }

    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var pulled = false
    private var lastTapUpAt = NO_TAP
    private var lastTapX = 0f
    private var lastTapY = 0f

    fun down(x: Float, y: Float) {
        downX = x
        downY = y
        moved = false
        pulled = false
    }

    fun move(x: Float, y: Float): Gesture {
        if (pulled) return Gesture.NONE
        if (hypot(x - downX, y - downY) > touchSlop) moved = true
        val dy = y - downY
        if (dy > pullDistance && dy > abs(x - downX)) {
            pulled = true
            lastTapUpAt = NO_TAP
            return Gesture.PULL_DOWN
        }
        return Gesture.NONE
    }

    fun up(x: Float, y: Float, timeMs: Long): Gesture {
        if (pulled || moved || hypot(x - downX, y - downY) > touchSlop) {
            lastTapUpAt = NO_TAP
            return Gesture.NONE
        }
        val isSecond = lastTapUpAt != NO_TAP &&
            timeMs - lastTapUpAt <= doubleTapTimeoutMs &&
            hypot(x - lastTapX, y - lastTapY) <= touchSlop * 4
        return if (isSecond) {
            lastTapUpAt = NO_TAP
            Gesture.DOUBLE_TAP
        } else {
            lastTapUpAt = timeMs
            lastTapX = x
            lastTapY = y
            Gesture.NONE
        }
    }

    fun cancel() {
        lastTapUpAt = NO_TAP
    }

    private companion object {
        const val NO_TAP = Long.MIN_VALUE
    }
}
