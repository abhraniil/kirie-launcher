package dev.kirie.launcher.gesture

import dev.kirie.launcher.gesture.NotchTapTracker.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class NotchTapTrackerTest {
    private val tracker = NotchTapTracker(multiTapTimeoutMs = 300, touchSlop = 10f, pullDistance = 60f)

    private fun tap(x: Float, time: Long, hold: Long = 50): Result {
        tracker.down(x, 20f, time)
        return tracker.up(x, 20f, time + hold)
    }

    @Test
    fun singleTapFiresAtOnceWhenNothingLongerIsSet() {
        tracker.maxTaps = 1
        assertEquals(Result.Taps(1), tap(100f, 1000))
    }

    @Test
    fun singleTapWaitsWhenDoubleIsSet() {
        tracker.maxTaps = 2
        assertEquals(Result.Wait, tap(100f, 1000))
        assertEquals(Result.Taps(1), tracker.timeout())
        assertEquals(Result.None, tracker.timeout())
    }

    @Test
    fun twoQuickTapsMakeADoubleTap() {
        tracker.maxTaps = 2
        assertEquals(Result.Wait, tap(100f, 1000))
        assertEquals(Result.Taps(2), tap(104f, 1200))
    }

    @Test
    fun threeQuickTapsMakeATripleTap() {
        tracker.maxTaps = 3
        assertEquals(Result.Wait, tap(100f, 1000))
        assertEquals(Result.Wait, tap(100f, 1200))
        assertEquals(Result.Taps(3), tap(100f, 1400))
    }

    @Test
    fun doubleTapWaitsForAThirdWhenTripleIsSet() {
        tracker.maxTaps = 3
        tap(100f, 1000)
        assertEquals(Result.Wait, tap(100f, 1200))
        assertEquals(Result.Taps(2), tracker.timeout())
    }

    @Test
    fun slowTapsStartOver() {
        tracker.maxTaps = 2
        tap(100f, 1000)
        // The caller would have fired timeout() here; even if it didn't, a late tap starts afresh.
        assertEquals(Result.Wait, tap(100f, 1500))
    }

    @Test
    fun nothingSetMeansNothingFires() {
        tracker.maxTaps = 0
        assertEquals(Result.None, tap(100f, 1000))
        assertEquals(Result.None, tracker.timeout())
    }

    @Test
    fun aLongPressIsNotATap() {
        tracker.maxTaps = 1
        assertEquals(Result.None, tap(100f, 1000, hold = 900))
    }

    @Test
    fun pullingDownOpensNotificationsOnce() {
        tracker.maxTaps = 3
        tracker.down(100f, 10f, 0)
        assertEquals(Result.None, tracker.move(100f, 40f))
        assertEquals(Result.PullDown, tracker.move(102f, 90f))
        assertEquals(Result.None, tracker.move(102f, 200f))
        assertEquals(Result.None, tracker.up(102f, 200f, 100))
    }

    @Test
    fun aDragIsNotATap() {
        tracker.maxTaps = 2
        tap(100f, 1000)
        tracker.down(100f, 20f, 1100)
        tracker.move(160f, 20f)
        assertEquals(Result.None, tracker.up(160f, 20f, 1150))
        assertEquals(Result.None, tracker.timeout())
    }

    @Test
    fun aPullDropsAWaitingTap() {
        tracker.maxTaps = 2
        tap(100f, 1000)
        tracker.down(100f, 10f, 1100)
        assertEquals(Result.PullDown, tracker.move(100f, 100f))
        tracker.up(100f, 100f, 1150)
        assertEquals(Result.None, tracker.timeout())
    }

    @Test
    fun extraQuickTapsAfterTheLongestSetTapAreIgnored() {
        tracker.maxTaps = 2
        tap(100f, 1000)
        assertEquals(Result.Taps(2), tap(100f, 1200))
        assertEquals(Result.None, tap(100f, 1400))
        assertEquals(Result.None, tracker.timeout())
    }

    @Test
    fun aTapAfterAPauseStartsAfresh() {
        tracker.maxTaps = 2
        tap(100f, 1000)
        tap(100f, 1200)
        assertEquals(Result.Wait, tap(100f, 1700))
    }

    @Test
    fun singleOnlyIgnoresAnAccidentalQuickSecondTap() {
        tracker.maxTaps = 1
        assertEquals(Result.Taps(1), tap(100f, 1000))
        // A double tap with only single set must not toggle the torch on and straight off again.
        assertEquals(Result.None, tap(100f, 1200))
        assertEquals(Result.Taps(1), tap(100f, 1700))
    }
}
