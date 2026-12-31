package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterLooksTest {
    private val apps = (1..30).map { ReadyApp("a$it", "pkg.a$it", uses = 30 - it) }

    private fun HomeLayout.page(n: Int) = items.filter { (it.slot as? Slot.Home)?.page == n }

    @Test
    fun everyLookFitsAGridOfAnySizeWithoutOverlap() {
        for (look in StarterLook.entries) for (columns in 3..7) for (rows in 3..8) {
            val page = look.build(apps, emptySet(), columns, rows)
            val cells = page.items.flatMap { it.cells() }
            assertEquals("$look $columns x $rows overlaps", cells.size, cells.toSet().size)
            assertTrue("$look $columns x $rows runs off", cells.all { it is Slot.Home && it.x in 0 until columns && it.y in 0 until rows })
        }
    }

    @Test
    fun onTheUsualGridEveryPieceIsPlacedAndAppsAreNotRepeated() {
        for (look in StarterLook.entries) {
            val page = look.build(apps, emptySet(), 4, 5)
            assertEquals(look.name, look.pieces.size, page.items.size)
            val used = page.items.filterIsInstance<HomeItem.App>().map { it.appKey } + page.contents.values.flatMap { AppPanel.decode(it).apps }
            assertEquals(look.name, used.size, used.toSet().size)
        }
    }

    @Test
    fun knownAppsGoOnTheirCardAndDockedOnesAreLeftForLast() {
        val social = ReadyApp("wa", "com.whatsapp")
        val phone = ReadyApp("ph", "com.google.android.dialer", uses = 99)
        val page = StarterLook.CITRUS.build(apps + social + phone, setOf("ph"), 4, 5)
        val cards = page.contents.values.map(AppPanel::decode)
        assertEquals("wa", cards.first { it.name == "Social" }.apps.first())
        assertTrue(cards.none { "ph" in it.apps })
    }

    @Test
    fun aLookGoesInFrontAndComesOffLeavingEverythingWhereItWas() {
        val mine = HomeLayout(listOf(HomeItem.App("x", Slot.Home(0, 1, 1), id = "x"), HomeItem.App("y", Slot.Home(1, 0, 0), id = "y")), true, 2)
        val page = StarterLook.DUSK.build(apps, emptySet(), 4, 5)
        val with = StarterPages.addFirst(mine, page.items)
        assertEquals(3, with.usedPageCount)
        assertEquals(page.items.size, with.page(0).size)
        assertEquals(listOf("x"), with.page(1).map { it.id })
        assertEquals(mine, StarterPages.takeBack(with, page.items.mapTo(HashSet()) { it.id }))
    }

    @Test
    fun aPageWithSomethingOfYourOwnStaysWhenTheLookComesOff() {
        val page = StarterLook.TRAIL.build(apps, emptySet(), 4, 5)
        val with = StarterPages.addFirst(HomeLayout(initialized = true), page.items)
        val own = HomeItem.App("x", Slot.Home(0, 0, 4), id = "x")
        val after = StarterPages.takeBack(with.copy(items = with.items + own), page.items.mapTo(HashSet()) { it.id })
        assertEquals(listOf(own), after.items)
        assertEquals(2, after.usedPageCount)
    }

    @Test
    fun nothingIsAddedPastTheLastPage() {
        val full = HomeLayout(initialized = true, pages = LayoutCodec.MAX_PAGES)
        assertSame(full, StarterPages.addFirst(full, StarterLook.DUSK.build(apps, emptySet(), 4, 5).items))
    }

    @Test
    fun whatWasThereBeforeComesBackAfterARestart() {
        val mine = LauncherSettings(homeSearchBar = true, iconLook = IconLook.DARK, homePage = 2)
        val memory = StarterMemory(StarterLook.PINE, setOf("a", "b"), StarterMemory.Before.of(mine, rotation = true))
        val read = StarterMemory.decode(memory.encode())
        assertEquals(memory, read)
        for (look in StarterLook.entries) assertEquals(look.name, mine, read!!.before.restore(look.apply(mine).copy(homePage = 0)))
        assertNull(StarterMemory.decode("nonsense"))
    }
}
