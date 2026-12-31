package dev.kirie.launcher.ui.widgets

import dev.kirie.launcher.data.KirieWidget
import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryRowsTest {
    @Test
    fun smallOnesPairUpAcrossAWideOne() {
        assertEquals(
            listOf(listOf(KirieWidget.MONTH), listOf(KirieWidget.WEATHER, KirieWidget.NOTE), listOf(KirieWidget.CLOCK), listOf(KirieWidget.TORCH)),
            galleryRows(listOf(KirieWidget.WEATHER, KirieWidget.MONTH, KirieWidget.NOTE, KirieWidget.CLOCK, KirieWidget.TORCH)),
        )
        assertEquals(emptyList<List<KirieWidget>>(), galleryRows(emptyList()))
    }

    @Test
    fun theGalleryHasEveryWidgetOnce() {
        // App cards only come with a starter look: they need apps chosen for them.
        val offered = KirieWidget.entries - KirieWidget.APP_PANEL
        assertEquals(offered.toSet(), Gallery.toSet())
        assertEquals(offered.size, Gallery.size)
    }
}
