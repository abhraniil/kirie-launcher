package dev.kirie.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchElsewhereTest {
    @Test
    fun offersEveryPlace() {
        assertEquals(SearchElsewhere.entries, SearchElsewhere.offers("kyoto", storeRow = false))
    }

    @Test
    fun leavesOutWhatIsAlreadyOffered() {
        assertEquals(listOf(SearchElsewhere.MAPS, SearchElsewhere.YOUTUBE), SearchElsewhere.offers("kyoto", storeRow = true))
        // "map Kyoto" already has "Show Kyoto on the map".
        assertEquals(listOf(SearchElsewhere.STORE, SearchElsewhere.YOUTUBE), SearchElsewhere.offers("map kyoto", storeRow = false))
    }

    @Test
    fun oneLetterIsNotWorthIt() {
        assertEquals(emptyList<SearchElsewhere>(), SearchElsewhere.offers(" k ", storeRow = false))
    }
}
