package dev.kirie.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchRankTest {
    private fun ranked(query: String, vararg labels: String) =
        labels.filter { SearchRank.of(it, query) != null }.sortedBy { SearchRank.of(it, query) }

    @Test
    fun startOfTheNameComesFirst() {
        // "Mouse" and "Browser" only contain "se", so they come last, in the order given.
        assertEquals(
            listOf("Settings", "Kirie Settings", "Mouse", "Browser"),
            ranked("se", "Mouse", "Kirie Settings", "Browser", "Settings"),
        )
    }

    @Test
    fun exactNameBeatsALongerOne() {
        assertEquals(listOf("Maps", "Maps Go"), ranked("maps", "Maps Go", "Maps"))
    }

    @Test
    fun accentsAndCaseAreIgnored() {
        assertEquals(SearchRank.PREFIX, SearchRank.of("Café Finder", "CAFE"))
    }

    @Test
    fun initialsMatch() {
        assertEquals(SearchRank.INITIALS, SearchRank.of("Google Maps", "gm"))
        assertEquals(SearchRank.INITIALS, SearchRank.of("YouTube", "yt"))
        assertNull(SearchRank.of("Google Maps", "mg"))
    }

    @Test
    fun wordStartIsFoundPastAnEarlierHit() {
        // The first "se" is inside "Mouse", the second starts a word.
        assertEquals(SearchRank.WORD_START, SearchRank.of("Mouse Settings", "se"))
    }

    @Test
    fun settingsPagesPutTheNamedPageFirst() {
        assertEquals("Cast", SearchProviders.settingsMatching("ca").first())
        assertEquals("Wi‑Fi", SearchProviders.settingsMatching("wifi").first())
        assertEquals("Display", SearchProviders.settingsMatching("brightness").first())
    }
}
