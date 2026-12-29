package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePresetsTest {
    private val mine = LauncherSettings(gridColumns = 6, hiddenApps = setOf("a/b#0"), iconPack = "pack.x", accent = Accent.MATCHA, iconShape = IconShape.SQUARE)

    @Test
    fun presetsChangeOnlyTheLook() {
        ThemePreset.ALL.forEach { preset ->
            val after = preset.apply(mine)
            assertEquals(preset.id, ThemePreset.lookOf(mine, after), mine)
            assertTrue(preset.id, preset.matches(after))
        }
    }

    @Test
    fun presetsAreDistinctAndValid() {
        assertEquals(ThemePreset.ALL.size, ThemePreset.ALL.map { it.id }.toSet().size)
        val looks = ThemePreset.ALL.map { ThemePreset.lookOf(it.apply(LauncherSettings()), LauncherSettings()) }
        assertEquals(looks.size, looks.toSet().size)
        looks.forEach {
            assertTrue(it.homeBarOpacity in LauncherSettings.BAR_OPACITY_RANGE)
            assertTrue(it.drawerOpacity in LauncherSettings.DRAWER_OPACITY_RANGE)
        }
    }

    @Test
    fun undoRestoresTheOldLook() {
        val midnight = ThemePreset.ALL.first { it.id == "midnight" }
        val after = midnight.apply(mine)
        assertFalse(midnight.matches(mine))
        assertEquals(mine, ThemePreset.lookOf(mine, after))
    }

    @Test
    fun presetsKeepAutoLabels() {
        val auto = LauncherSettings(labelColor = LabelColor.AUTO)
        ThemePreset.ALL.forEach { preset ->
            val after = preset.apply(auto)
            assertEquals(preset.id, LabelColor.AUTO, after.labelColor)
            assertTrue(preset.id, preset.matches(after))
        }
    }

    @Test
    fun aFreshInstallHasTheStandardLook() {
        assertEquals(LauncherSettings(), ThemePreset.standard(LauncherSettings()))
        assertEquals("Standard", ThemePreset.nameOf(LauncherSettings()))
        assertEquals(0, ThemePreset.ALL.count { it.matches(LauncherSettings()) })
    }

    @Test
    fun theStandardLookComesBackFromEveryTheme() {
        ThemePreset.ALL.forEach { preset ->
            val back = ThemePreset.standard(preset.apply(mine))
            assertEquals(preset.id, "Standard", ThemePreset.nameOf(back))
            assertEquals(preset.id, IconLook.COLOUR, back.iconLook)
            assertEquals(preset.id, mine.hiddenApps, back.hiddenApps)
            assertEquals(preset.id, mine.iconPack, back.iconPack)
        }
        assertEquals("Your own", ThemePreset.nameOf(mine))
    }
}
