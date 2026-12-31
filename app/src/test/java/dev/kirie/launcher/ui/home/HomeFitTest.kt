package dev.kirie.launcher.ui.home

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFitTest {
    private val settings = LauncherSettings()

    @Test
    fun `an ordinary phone shows the settings as they are`() {
        assertEquals(settings, settings.fittedTo(DpSize(412.dp, 915.dp)))
        assertEquals(settings.edgePadding.dp.dp, homeSidePadding(settings, DpSize(412.dp, 915.dp)))
    }

    @Test
    fun `icons never touch on a small phone`() {
        val shown = settings.fittedTo(DpSize(320.dp, 568.dp))
        val dockPlace = (320 - settings.edgePadding.dp * 2 - 8) / settings.dockSlots.toFloat()
        assertTrue(shown.iconSizeDp < settings.iconSizeDp)
        assertTrue(dockPlace - shown.iconSizeDp >= 9f)
    }

    @Test
    fun `a tablet gets larger icons, more drawer columns and a centred page`() {
        val shown = settings.fittedTo(DpSize(800.dp, 1280.dp))
        assertTrue(shown.iconSizeDp > settings.iconSizeDp)
        assertEquals(7, shown.drawerColumns)
        assertEquals(344.dp, homeSidePadding(settings, DpSize(1280.dp, 800.dp)))
    }

    @Test
    fun `more columns than a tablet needs are kept`() {
        assertEquals(8, settings.copy(drawerColumns = 8).fittedTo(DpSize(673.dp, 841.dp)).drawerColumns)
    }

    @Test
    fun `the drawer has its own size once it is chosen`() {
        val window = DpSize(393.dp, 873.dp)
        assertEquals(null, settings.fittedTo(window).drawerIconSizeDp)
        val shown = settings.copy(iconSizeDp = 44, drawerIconSizeDp = 72).fittedTo(window)
        assertEquals(44, shown.iconSizeDp)
        assertEquals(72, shown.drawerIconSizeDp)
    }

    @Test
    fun `sizes that would look the same are not offered`() {
        val window = DpSize(393.dp, 873.dp)
        assertEquals(60, largestHomeIcon(settings, window))
        assertEquals(72, largestDrawerIcon(settings, window))
        assertEquals(72, largestHomeIcon(settings.copy(dockSlots = 4), window))
        assertEquals(48, largestDrawerIcon(settings.copy(drawerColumns = 6), window))
    }

    @Test
    fun `an icon leaves room for its name`() {
        assertEquals(56.dp, iconForHeight(56.dp, 120.dp, 16.dp))
        assertEquals(50.dp, iconForHeight(56.dp, 78.dp, 16.dp))
        assertEquals(24.dp, iconForHeight(56.dp, 52.dp, 16.dp))
        assertEquals(22.dp, iconForHeight(56.dp, 30.dp, 16.dp))
    }
}
