package dev.kirie.launcher.gesture

import dev.kirie.launcher.gesture.NotchTapTracker.Gesture
import org.junit.Assert.assertEquals
import org.junit.Test

class NotchTapTrackerTest {
    private val tracker = NotchTapTracker(doubleTapTimeoutMs = 300, touchSlop = 10f, pullDistance = 60f)

    private fun tap(x: Float, time: Long): Gesture {
        tracker.down(x, 20f)
        return tracker.up(x, 20f, time)
    }

    @Test
    fun twoQuickTapsTakeAScreenshot() {
        assertEquals(Gesture.NONE, tap(100f, 1000))
        assertEquals(Gesture.DOUBLE_TAP, tap(104f, 1200))
    }

    @Test
    fun singleTapDoesNothing() {
        assertEquals(Gesture.NONE, tap(100f, 1000))
    }

    @Test
    fun slowTapsAreNotADoubleTap() {
        tap(100f, 1000)
        assertEquals(Gesture.NONE, tap(100f, 1400))
    }

    @Test
    fun thirdTapStartsOver() {
        tap(100f, 1000)
        assertEquals(Gesture.DOUBLE_TAP, tap(100f, 1100))
        assertEquals(Gesture.NONE, tap(100f, 1200))
    }

    @Test
    fun pullingDownOpensNotificationsOnce() {
        tracker.down(100f, 10f)
        assertEquals(Gesture.NONE, tracker.move(100f, 40f))
        assertEquals(Gesture.PULL_DOWN, tracker.move(102f, 90f))
        assertEquals(Gesture.NONE, tracker.move(102f, 200f))
        assertEquals(Gesture.NONE, tracker.up(102f, 200f, 1000))
    }

    @Test
    fun aDragIsNotATap() {
        tap(100f, 1000)
        tracker.down(100f, 20f)
        tracker.move(160f, 20f)
        assertEquals(Gesture.NONE, tracker.up(160f, 20f, 1100))
    }

    @Test
    fun aPullCancelsAPendingFirstTap() {
        tap(100f, 1000)
        tracker.down(100f, 10f)
        tracker.move(100f, 100f)
        tracker.up(100f, 100f, 1100)
        assertEquals(Gesture.NONE, tap(100f, 1200))
    }
}
