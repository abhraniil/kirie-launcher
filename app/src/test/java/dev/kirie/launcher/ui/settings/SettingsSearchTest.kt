package dev.kirie.launcher.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    @Test fun `an empty query shows everything`() {
        assertTrue(settingMatches("", "Dock"))
        assertTrue(settingMatches("  ", "Dock"))
    }

    @Test fun `words can come from the section and the row`() {
        assertTrue(settingMatches("dock back", "Dock", "Background"))
        assertTrue(settingMatches("background dock", "Dock", "Background"))
        assertFalse(settingMatches("dock shadow", "Dock", "Background"))
    }

    @Test fun `case, hyphens and spelling don't matter`() {
        assertTrue(settingMatches("WIFI", "Only on Wi-Fi"))
        assertTrue(settingMatches("wi-fi", "Wi\u2011Fi, Bluetooth"))
        assertTrue(settingMatches("a-z", "A\u2013Z scrubber"))
        assertTrue(settingMatches("color", "Accent colour"))
        assertTrue(settingMatches("colo", "Accent colour"))
    }
}
