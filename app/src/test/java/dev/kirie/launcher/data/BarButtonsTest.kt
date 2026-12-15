package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BarButtonsTest {
    @Test
    fun roundTripKeepsOrderAndState() {
        val buttons = listOf(
            HomeBarButton(HomeBarExtra.DRAWER, true),
            HomeBarButton(HomeBarExtra.VOICE, false),
            HomeBarButton(HomeBarExtra.LENS, true),
            HomeBarButton(HomeBarExtra.DATE, false),
            HomeBarButton(HomeBarExtra.PLAY_STORE, true),
            HomeBarButton(HomeBarExtra.WEATHER, true),
        )
        assertEquals(buttons, LauncherSettings.decodeBarButtons(LauncherSettings.encodeBarButtons(buttons)))
    }

    @Test
    fun emptyGivesDefaults() {
        assertEquals(LauncherSettings.DEFAULT_BAR_BUTTONS, LauncherSettings.decodeBarButtons(null))
        assertEquals(LauncherSettings.DEFAULT_BAR_BUTTONS, LauncherSettings.decodeBarButtons(""))
    }

    @Test
    fun unknownDroppedAndMissingAddedOff() {
        val decoded = LauncherSettings.decodeBarButtons("RADAR:1,LENS:1,VOICE:1,LENS:0")
        assertEquals(HomeBarExtra.entries.size, decoded.size)
        assertEquals(HomeBarButton(HomeBarExtra.LENS, true), decoded[0])
        assertEquals(HomeBarButton(HomeBarExtra.VOICE, true), decoded[1])
        assertEquals(false, decoded.drop(2).any { it.on })
    }
}
