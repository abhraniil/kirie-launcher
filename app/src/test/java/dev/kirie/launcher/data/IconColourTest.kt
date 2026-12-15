package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconColourTest {
    private fun solid(argb: Int, n: Int = 16) = IntArray(n) { argb }

    @Test
    fun huesFollowTheWheel() {
        val red = IconColour.keyOf(solid(0xFFE53935.toInt()))
        val green = IconColour.keyOf(solid(0xFF43A047.toInt()))
        val blue = IconColour.keyOf(solid(0xFF1E88E5.toInt()))
        assertTrue(red < green && green < blue)
        assertTrue(blue < IconColour.GREY_START)
    }

    @Test
    fun redsEitherSideOfZeroStayRed() {
        // Half slightly pink-red (~350°), half slightly orange-red (~10°).
        val mixed = IntArray(16) { if (it % 2 == 0) 0xFFFF0033.toInt() else 0xFFFF3300.toInt() }
        val key = IconColour.keyOf(mixed)
        assertTrue("got $key", key < 15f || key > 345f)
    }

    @Test
    fun greysGoLastByLightness() {
        val black = IconColour.keyOf(solid(0xFF111111.toInt()))
        val white = IconColour.keyOf(solid(0xFFF5F5F5.toInt()))
        assertTrue(black >= IconColour.GREY_START)
        assertTrue(black < white)
    }

    @Test
    fun transparentPixelsAreIgnored() {
        val icon = IntArray(16) { if (it < 12) 0x00000000 else 0xFF1E88E5.toInt() }
        assertEquals(IconColour.keyOf(solid(0xFF1E88E5.toInt())), IconColour.keyOf(icon), 0.5f)
    }
}
