package dev.kirie.launcher.ui.home

import dev.kirie.launcher.data.Gesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeGesturesTest {
    private val t = 100f

    private fun one(dx: Float, dy: Float, childUsed: Boolean = false) = GestureTrack().apply {
        this.dx = dx; this.dy = dy; this.childUsed = childUsed
    }

    private fun two(startSpan: Float, span: Float, startY: Float = 500f, endY: Float = 500f) = GestureTrack().apply {
        fingers = 2; this.startSpan = startSpan; this.span = span; startCentroidY = startY; centroidY = endY
    }

    @Test fun oneFingerSwipes() {
        assertEquals(Gesture.SWIPE_UP, classify(one(10f, -200f), t))
        assertEquals(Gesture.SWIPE_DOWN, classify(one(-10f, 200f), t))
    }

    @Test fun shortOrSidewaysOrUsedSwipesAreIgnored() {
        assertNull(classify(one(0f, -50f), t))
        assertNull(classify(one(300f, -150f), t))
        assertNull(classify(one(0f, -300f, childUsed = true), t))
    }

    @Test fun pinches() {
        assertEquals(Gesture.PINCH_IN, classify(two(400f, 200f), t))
        assertEquals(Gesture.PINCH_OUT, classify(two(200f, 400f), t))
    }

    @Test fun twoFingerSwipes() {
        assertEquals(Gesture.TWO_FINGER_UP, classify(two(300f, 310f, 800f, 500f), t))
        assertEquals(Gesture.TWO_FINGER_DOWN, classify(two(300f, 290f, 300f, 600f), t))
        assertNull(classify(two(300f, 300f, 300f, 340f), t))
    }

    @Test fun threeFingersDoNothing() {
        assertNull(classify(two(300f, 100f).apply { fingers = 3 }, t))
    }
}
