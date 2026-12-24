package dev.kirie.launcher.ui.drawer

import dev.kirie.launcher.search.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultEntriesTest {
    private val wifi = SearchResult.SettingsPage("Wi‑Fi", "wifi")
    private val display = SearchResult.SettingsPage("Display", "display")
    private val article = SearchResult.Wiki("Kyoto", "City in Japan", "en", "Kyoto")

    private fun entries(
        quick: List<SearchResult> = emptyList(),
        wiki: List<SearchResult.Wiki> = emptyList(),
        stillLooking: Boolean = false,
        elsewhere: Boolean = false,
        webSearch: Boolean = false,
    ) = resultEntries("kyoto", emptyList(), quick, SlowResults(), wiki, emptyMap(), stillLooking, elsewhere, webSearch)

    @Test
    fun slowResultsOnlyGoBelow() {
        val before = entries(quick = listOf(wifi, display)).map { it.key }
        val after = entries(quick = listOf(wifi, display), wiki = listOf(article)).map { it.key }
        assertEquals(before, after.take(before.size))
        assertTrue(after.size > before.size)
    }

    @Test
    fun tilesKnowTheirPlaceInTheGroup() {
        val tiles = entries(quick = listOf(wifi, display)).filterIsInstance<Entry.Result>()
        assertEquals(listOf(true, false), tiles.map { it.first })
        assertEquals(listOf(false, true), tiles.map { it.last })
    }

    @Test
    fun nothingFoundWaitsForEverySource() {
        assertFalse(entries(stillLooking = true).any { it is Entry.Message })
        assertTrue(entries().any { it is Entry.Message })
        assertFalse(entries(wiki = listOf(article)).any { it is Entry.Message })
    }

    @Test
    fun storeAndWebShareOneGroup() {
        val both = entries(elsewhere = true, webSearch = true)
        assertFalse(both.filterIsInstance<Entry.Store>().single().last)
        assertFalse(both.filterIsInstance<Entry.Web>().single().first)
        assertTrue(entries(webSearch = true).filterIsInstance<Entry.Web>().single().first)
    }
}
