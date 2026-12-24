package dev.kirie.launcher.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerMotionTest {
    private val fling = 500f

    @Test fun aSlowPullOpensFromAThirdOn() {
        assertFalse(settlesOpen(progress = 0.2f, from = 0f, upward = 0f, fling = fling))
        assertTrue(settlesOpen(progress = 0.4f, from = 0f, upward = 0f, fling = fling))
    }

    @Test fun anOpenDrawerClosesOnceItIsAThirdDown() {
        assertTrue(settlesOpen(progress = 0.8f, from = 1f, upward = 0f, fling = fling))
        assertFalse(settlesOpen(progress = 0.6f, from = 1f, upward = 0f, fling = fling))
    }

    @Test fun aFlickDecidesWhereverTheDrawerIs() {
        assertTrue(settlesOpen(progress = 0.05f, from = 0f, upward = 900f, fling = fling))
        assertFalse(settlesOpen(progress = 0.9f, from = 0f, upward = -900f, fling = fling))
    }
}
