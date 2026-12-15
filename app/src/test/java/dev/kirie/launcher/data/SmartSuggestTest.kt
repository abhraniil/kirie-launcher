package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SmartSuggestTest {
    private fun hours(vararg pairs: Pair<Int, Int>) = MutableList(24) { 0 }.also { h -> pairs.forEach { (at, n) -> h[at] = n } }

    @Test
    fun bumpAndParseRoundTrip() {
        val once = SmartSuggest.bump(null, 8)
        val twice = SmartSuggest.bump(once, 8)
        assertEquals(2, SmartSuggest.parse(twice)[8])
        assertEquals(24, SmartSuggest.parse("garbage").size)
    }

    @Test
    fun morningAppWinsInTheMorning() {
        val hourly = mapOf("news" to hours(8 to 10), "game" to hours(21 to 10))
        val counts = mapOf("news" to 10, "game" to 10)
        val morning = SmartSuggest.rank(listOf("game", "news"), { it }, hourly, counts, emptyMap(), hour = 8, nowMs = 0, count = 2)
        val night = SmartSuggest.rank(listOf("game", "news"), { it }, hourly, counts, emptyMap(), hour = 21, nowMs = 0, count = 2)
        assertEquals(listOf("news", "game"), morning)
        assertEquals(listOf("game", "news"), night)
    }

    @Test
    fun wrapsRoundMidnight() {
        val late = SmartSuggest.score(hours(23 to 4), hour = 0, launches = 4, lastUsedMs = 0, nowMs = 0)
        val noon = SmartSuggest.score(hours(12 to 4), hour = 0, launches = 4, lastUsedMs = 0, nowMs = 0)
        assert(late > noon)
    }

    @Test
    fun withoutHoursFallsBackToMostUsed() {
        val counts = mapOf("a" to 3, "b" to 9, "c" to 0)
        val ranked = SmartSuggest.rank(listOf("a", "b", "c"), { it }, emptyMap(), counts, emptyMap(), hour = 10, nowMs = 0, count = 5)
        assertEquals(listOf("b", "a"), ranked)
    }
}
