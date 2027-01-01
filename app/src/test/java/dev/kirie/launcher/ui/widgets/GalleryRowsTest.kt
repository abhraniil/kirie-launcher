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
        assertEquals(KirieWidget.entries.toSet(), Gallery.toSet())
        assertEquals(KirieWidget.entries.size, Gallery.size)
    }
}
