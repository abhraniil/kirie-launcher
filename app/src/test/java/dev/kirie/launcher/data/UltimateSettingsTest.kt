package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class UltimateSettingsTest {
    @Test fun ultimateIconLooksAreNotDrawnWithoutIt() {
        val paid = LauncherSettings(iconPack = "com.example.pack", iconShape = IconShape.HEXAGON, iconLook = IconLook.GLASS)
        val free = paid.withoutUltimate()
        assertEquals("", free.iconPack)
        assertEquals(IconShape.SYSTEM, free.iconShape)
        assertEquals(IconLook.COLOUR, free.iconLook)
    }

    @Test fun freeIconLooksAndShapesStayAsTheyAre() {
        listOf(IconLook.COLOUR, IconLook.MONO, IconLook.WHITE, IconLook.BLACK).forEach { look ->
            assertEquals(look, LauncherSettings(iconLook = look).withoutUltimate().iconLook)
        }
        IconShape.entries.takeWhile { it != IconShape.HEXAGON }.forEach { shape ->
            assertEquals(shape, LauncherSettings(iconShape = shape).withoutUltimate().iconShape)
        }
    }

    @Test fun theFreeThemesKeepTheirLook() {
        ThemePreset.ALL.filter { it.isFree }.forEach { preset ->
            val themed = preset.apply(LauncherSettings())
            assertEquals(preset.id, themed.iconLook, themed.withoutUltimate().iconLook)
            assertEquals(preset.id, themed.iconShape, themed.withoutUltimate().iconShape)
        }
    }
}
