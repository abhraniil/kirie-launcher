package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.NotchAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotchActionsTest {
    private val nothing = List(3) { NotchAction.NONE }

    @Test
    fun `while notch taps are off every one does nothing, whatever is stored`() {
        assertEquals(nothing, LauncherSettings(notchTaps = false).notchActions())
    }

    @Test
    fun `the first action turns notch taps on, without the stored ones coming along`() {
        val next = LauncherSettings(notchTaps = false).withNotchAction(1, NotchAction.LOCK_SCREEN)
        assertTrue(next.notchTaps)
        assertEquals(listOf(NotchAction.NONE, NotchAction.LOCK_SCREEN, NotchAction.NONE), next.notchActions())
    }

    @Test
    fun `other taps keep their actions, and the last one set to nothing turns notch taps off`() {
        val start = LauncherSettings(notchTaps = true, notchSingleTap = NotchAction.TORCH, notchDoubleTap = NotchAction.SCREENSHOT, notchTripleTap = NotchAction.NONE)
        val one = start.withNotchAction(0, NotchAction.NONE)
        assertTrue(one.notchTaps)
        assertEquals(listOf(NotchAction.NONE, NotchAction.SCREENSHOT, NotchAction.NONE), one.notchActions())
        val none = one.withNotchAction(1, NotchAction.NONE)
        assertFalse(none.notchTaps)
        assertEquals(nothing, none.notchActions())
    }
}
