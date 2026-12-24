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
    fun oneTypoIsForgiven() {
        assertEquals(SearchRank.TYPO, SearchRank.of("Spotify", "spotfy")) // missing
        assertEquals(SearchRank.TYPO, SearchRank.of("Instagram", "insttag")) // extra
        assertEquals(SearchRank.TYPO, SearchRank.of("WhatsApp", "whstsapp")) // wrong
        assertEquals(SearchRank.TYPO, SearchRank.of("Chrome", "chrmoe")) // swapped
        assertEquals(SearchRank.TYPO, SearchRank.of("Google Calendar", "calandar")) // in a later word
        assertEquals(SearchRank.TYPO, SearchRank.of("Google Maps", "google mapz")) // across words
        assertEquals(SearchRank.TYPO, SearchRank.of("Maps", "mapss"))
    }

    @Test
    fun typosNeedFourLettersAndTheRightStart() {
        assertNull(SearchRank.of("Maps", "mpa"))
        assertNull(SearchRank.of("Gail", "mail"))
        assertNull(SearchRank.of("Spotify", "sptfy"))
        // Sharing the first three letters isn't enough.
        assertNull(SearchRank.of("Newton", "news"))
        assertNull(SearchRank.of("New tab", "news"))
    }

    @Test
    fun guessesOnlyCountWhenNothingMatches() {
        fun names(query: String, vararg labels: String) = SearchRank.rank(labels.toList(), query) { it }.map { it.first }
        assertEquals(listOf("Gmail"), names("mail", "Main", "Gmail"))
        assertEquals(listOf("Main"), names("mail", "Main", "Clock"))
        assertEquals(listOf("Maps", "Maps Go"), names("maps", "Maps Go", "Maps"))
    }

    @Test
    fun settingsPagesPutTheNamedPageFirst() {
        assertEquals("Cast", SearchProviders.settingsMatching("ca").first())
        assertEquals("Wi‑Fi", SearchProviders.settingsMatching("wifi").first())
        assertEquals("Display", SearchProviders.settingsMatching("brightness").first())
    }
}
