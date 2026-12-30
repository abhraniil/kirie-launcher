package dev.kirie.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperSampleSizeTest {
    /** Twice the long side of a 2400 px screen. */
    private val limit = 4800

    @Test
    fun `a photo that already fits is not shrunk`() {
        assertEquals(1, WallpaperSetter.sampleSize(4000, 3000, limit))
    }

    @Test
    fun `a 50 MP photo is halved, so it can be drawn`() {
        assertEquals(2, WallpaperSetter.sampleSize(8160, 6120, limit))
        assertEquals(2, WallpaperSetter.sampleSize(6120, 8160, limit))
    }

    @Test
    fun `a huge square photo stays under the memory cap`() {
        assertEquals(2, WallpaperSetter.sampleSize(5000, 5000, 6000))
    }
}
