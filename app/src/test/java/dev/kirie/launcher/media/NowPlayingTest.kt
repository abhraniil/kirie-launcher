package dev.kirie.launcher.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingTest {
    @Test fun positionMovesOnOnlyWhilePlaying() {
        assertEquals(15_000L, NowPlaying.position(10_000, reportedAt = 1_000, speed = 1f, playing = true, now = 6_000))
        assertEquals(20_000L, NowPlaying.position(10_000, reportedAt = 1_000, speed = 2f, playing = true, now = 6_000))
        assertEquals(10_000L, NowPlaying.position(10_000, reportedAt = 1_000, speed = 1f, playing = false, now = 6_000))
    }

    @Test fun coverColourIsTheStrongestHueNotTheAverage() {
        val red = 0xFFE03020.toInt()
        val blue = 0xFF2030E0.toInt()
        val c = CoverColour.dominant(IntArray(100) { if (it < 60) red else blue })!!
        assertTrue((c shr 16 and 0xFF) > 180)
        assertTrue((c and 0xFF) < 80)
    }

    @Test fun greyCoversHaveNoColour() {
        assertNull(CoverColour.dominant(IntArray(64) { 0xFF808080.toInt() }))
    }

    @Test fun shuffleIsFoundByItsIdOrItsName() {
        assertTrue(NowPlaying.isShuffle("com.example.ACTION_TOGGLE_SHUFFLE", null))
        assertTrue(NowPlaying.isShuffle("action_3", "Shuffle on"))
        assertFalse(NowPlaying.isShuffle("com.example.THUMBS_UP", "Like"))
    }

    @Test fun shuffleIsLitOnlyWhenThePlayerSaysItIsOn() {
        assertTrue(NowPlaying.isShuffleOn("Shuffle on"))
        assertFalse(NowPlaying.isShuffleOn("Shuffle off"))
        assertFalse(NowPlaying.isShuffleOn("Shuffle"))
        assertFalse(NowPlaying.isShuffleOn(null))
    }
}
