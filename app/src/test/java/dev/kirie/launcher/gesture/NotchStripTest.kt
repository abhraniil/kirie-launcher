package dev.kirie.launcher.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotchStripTest {
    private val density = 3f // 1 dp = 3 px

    private fun strip(hasCutout: Boolean, top: CutoutRect?, width: Int = 1080, height: Int = 2400, statusBar: Int = 90) =
        NotchStrip.compute(width, height, statusBar, density, hasCutout, top)

    @Test
    fun coversTheNotchWithPaddingAndStatusBarHeight() {
        // A 300 px wide notch centred at 540, 80 px tall.
        val b = strip(true, CutoutRect(390, 0, 690, 80))!!
        // 300 + 2 * 12dp(36 px) = 372 px wide, centred on 540.
        assertEquals(StripBounds(left = 354, top = 0, width = 372, height = 90), b)
    }

    @Test
    fun tinyPunchHoleGetsTheMinimumWidth() {
        val b = strip(true, CutoutRect(510, 20, 570, 80))!!
        assertEquals(216, b.width) // 72 dp
        assertEquals(540, b.left + b.width / 2)
    }

    @Test
    fun cornerPunchHoleStaysOnScreen() {
        val b = strip(true, CutoutRect(20, 20, 80, 80))!!
        assertEquals(0, b.left)
    }

    @Test
    fun tallNotchSetsTheHeight() {
        assertEquals(130, strip(true, CutoutRect(390, 0, 690, 130))!!.height)
    }

    @Test
    fun noNotchUsesTopCentreOfStatusBar() {
        val b = strip(false, null)!!
        assertEquals(StripBounds(left = 360, top = 0, width = 360, height = 90), b)
    }

    @Test
    fun hiddenInLandscape() {
        assertNull(strip(true, CutoutRect(0, 390, 80, 690), width = 2400, height = 1080))
        assertNull(strip(false, null, width = 2400, height = 1080))
    }

    @Test
    fun hiddenWhenTheCutoutIsNotOnTop() {
        assertNull(strip(true, null))
    }
}
