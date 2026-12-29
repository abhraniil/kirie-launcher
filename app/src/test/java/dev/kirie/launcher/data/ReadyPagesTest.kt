package dev.kirie.launcher.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadyPagesTest {
    private fun app(pkg: String, category: Int = -1, work: Boolean = false, uses: Int = 0) = ReadyApp("$pkg#${if (work) 10 else 0}", pkg, category, work, uses)
    private fun all(page: ReadyPage) = page.packages.map { app(it) }
    private fun games(count: Int) = (1..count).map { app("game$it", ApplicationInfo.CATEGORY_GAME, uses = it) }
    private fun List<HomeItem>.keys() = filterIsInstance<HomeItem.App>().map { it.appKey }

    @Test
    fun everyPageFitsEveryGrid() {
        for (page in ReadyPage.entries) for (columns in LauncherSettings.COLUMNS_RANGE) for (rows in LauncherSettings.ROWS_RANGE) {
            for (apps in listOf(emptyList(), all(page).take(1), all(page) + games(20))) {
                val cells = ReadyPages.build(page, apps, columns, rows).flatMap { it.cells() }.map { it as Slot.Home }
                val what = "$page on $columns x $rows with ${apps.size} apps"
                assertEquals("$what overlaps", cells.size, cells.toSet().size)
                assertTrue("$what sticks out", cells.all { it.page == 0 && it.x in 0 until columns && it.y in 0 until rows })
                assertTrue("$what has nothing on it", cells.isNotEmpty())
            }
        }
    }

    @Test
    fun officeOnAPhone() {
        val items = ReadyPages.build(ReadyPage.OFFICE, all(ReadyPage.OFFICE), 4, 5)
        assertEquals(
            listOf(KirieWidget.AGENDA to Slot.Home(0, 0, 0), KirieWidget.TODO to Slot.Home(0, 0, 2)),
            items.filterIsInstance<HomeItem.Builtin>().map { it.kind to it.slot },
        )
        assertEquals(ReadyPage.OFFICE.packages.take(8).map { "$it#0" }, items.keys())
        assertEquals(Slot.Home(0, 2, 2), items.filterIsInstance<HomeItem.App>().first().slot)
    }

    @Test
    fun outlooksCalendarTakesThePlaceOfKiries() {
        val items = ReadyPages.build(ReadyPage.OFFICE, all(ReadyPage.OFFICE), 4, 5, calendar = "outlook/.Agenda")
        val widget = items.filterIsInstance<HomeItem.Widget>().single()
        assertTrue(widget.isPending)
        assertEquals(4 to 2, widget.spanX to widget.spanY)
        assertTrue(items.none { it is HomeItem.Builtin && it.kind == KirieWidget.AGENDA })
    }

    @Test
    fun officePrefersTheWorkCopy() {
        val outlook = ReadyPages.OUTLOOK
        val both = listOf(app(outlook), app(outlook, work = true))
        assertEquals(listOf("$outlook#10"), ReadyPages.appsFor(ReadyPage.OFFICE, both, 8).map { it.key })
        assertEquals(listOf("com.duolingo#0"), ReadyPages.appsFor(ReadyPage.STUDY, listOf(app("com.duolingo", work = true), app("com.duolingo")), 8).map { it.key })
    }

    @Test
    fun gamingPutsTheMostPlayedGamesFirst() {
        val some = listOf(app("com.discord"), app("com.google.android.youtube"))
        assertEquals(
            listOf("game9", "game8", "game7", "game6", "game5", "game4", "com.discord", "com.google.android.youtube"),
            ReadyPages.appsFor(ReadyPage.GAMING, games(9) + some, 8).map { it.packageName },
        )
        // Few games leave their room to the rest.
        val known = all(ReadyPage.GAMING)
        assertEquals(8, ReadyPages.appsFor(ReadyPage.GAMING, games(1) + known, 8).size)
    }

    @Test
    fun theLastWidgetFollowsTheApps() {
        val few = ReadyPages.build(ReadyPage.GAMING, games(3), 4, 5)
        assertEquals(Slot.Home(0, 0, 3), few.last().slot)
        val full = ReadyPages.build(ReadyPage.GAMING, games(20), 4, 5)
        assertEquals(Slot.Home(0, 0, 4), full.last().slot)
    }

    @Test
    fun namedWidgetsStartWithTheirNames() {
        val items = ReadyPages.build(ReadyPage.FITNESS, all(ReadyPage.FITNESS), 4, 5)
        val contents = ReadyPages.contents(ReadyPage.FITNESS, items)
        fun of(kind: KirieWidget) = contents[items.first { it is HomeItem.Builtin && it.kind == kind }.id]
        assertEquals("Exercise", Habit.decode(of(KirieWidget.HABIT)).name)
        assertEquals("Water" to true, Counter.decode(of(KirieWidget.COUNTER)).let { it.name to it.daily })
        val study = ReadyPages.build(ReadyPage.STUDY, emptyList(), 4, 5)
        assertEquals("Exam", Countdown.decode(ReadyPages.contents(ReadyPage.STUDY, study).values.single()).title)
    }

    @Test
    fun addedAsTheLastPageAndTakenBack() {
        val before = HomeLayout(listOf(HomeItem.App("a", Slot.Home(1, 0, 0))), initialized = true, pages = 3)
        val items = ReadyPages.build(ReadyPage.TRAVEL, all(ReadyPage.TRAVEL), 4, 5)
        val after = ReadyPages.add(before, items)
        assertEquals(4, after.usedPageCount)
        assertTrue(after.items.drop(1).all { (it.slot as Slot.Home).page == 3 })
        assertEquals(before, ReadyPages.takeBack(after, items.mapTo(HashSet()) { it.id }))
        // Something of the person's own keeps the page.
        val own = after.copy(items = after.items + HomeItem.App("b", Slot.Home(3, 3, 4)))
        assertEquals(4, ReadyPages.takeBack(own, items.mapTo(HashSet()) { it.id }).usedPageCount)
        val full = before.copy(pages = LayoutCodec.MAX_PAGES)
        assertSame(full, ReadyPages.add(full, items))
    }
}
