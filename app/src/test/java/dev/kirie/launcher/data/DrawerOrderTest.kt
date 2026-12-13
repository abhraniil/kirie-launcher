package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerOrderTest {
    private data class App(val key: String, val installedAt: Long)

    // Already A to Z, as the repository delivers them.
    private val apps = listOf(App("a", 30), App("b", 10), App("c", 20), App("d", 20))

    private fun order(sort: DrawerSort, counts: Map<String, Int> = emptyMap()) =
        orderForDrawer(apps, sort, { it.key }, { it.installedAt }, counts).map { it.key }

    @Test
    fun aToZKeepsTheGivenOrder() {
        assertEquals(listOf("a", "b", "c", "d"), order(DrawerSort.A_TO_Z, mapOf("d" to 9)))
    }

    @Test
    fun mostUsedPutsFrequentAppsFirstAndKeepsTiesAlphabetical() {
        assertEquals(listOf("c", "b", "d", "a"), order(DrawerSort.MOST_USED, mapOf("c" to 5, "b" to 2, "d" to 2)))
    }

    @Test
    fun mostUsedWithNoHistoryIsAlphabetical() {
        assertEquals(listOf("a", "b", "c", "d"), order(DrawerSort.MOST_USED))
    }

    @Test
    fun newestFirstWithTiesAlphabetical() {
        assertEquals(listOf("a", "c", "d", "b"), order(DrawerSort.NEWEST))
    }

    @Test
    fun recentPutsLastOpenedFirstAndKeepsTheRestAlphabetical() {
        val result = orderForDrawer(apps, DrawerSort.RECENT, { it.key }, { it.installedAt }, emptyMap(), mapOf("c" to 200L, "a" to 100L))
        assertEquals(listOf("c", "a", "b", "d"), result.map { it.key })
    }
}
