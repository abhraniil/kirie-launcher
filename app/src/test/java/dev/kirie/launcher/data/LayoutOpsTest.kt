package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutOpsTest {
    private val a = "pkg.a/.Main#0"
    private val b = "pkg.b/.Main#0"
    private val c = "pkg.c/.Main#0"
    private val live = setOf(a, b, c)

    private fun layout(vararg items: HomeItem) = HomeLayout(items.toList(), initialized = true)
    private fun app(key: String, slot: Slot) = HomeItem.App(key, slot, id = key)

    /** Items as (kind, slot) pairs, ignoring generated ids. */
    private fun HomeLayout.shape(): Set<Pair<String, Slot>> = items.map {
        when (it) {
            is HomeItem.App -> it.appKey
            is HomeItem.Folder -> "folder:" + it.appKeys.joinToString(",")
            is HomeItem.Widget -> "widget:${it.appWidgetId}:${it.spanX}x${it.spanY}"
            is HomeItem.Builtin -> "builtin:${it.spanX}x${it.spanY}"
            is HomeItem.Shortcut -> "shortcut:" + it.shortcutId
        } to it.slot
    }.toSet()

    @Test
    fun moveToEmptyCell() {
        val start = layout(app(a, Slot.Home(0, 0, 0)))
        val result = LayoutOps.move(start, a, Slot.Home(1, 2, 3), 4, 5, live)
        assertEquals(setOf(a to Slot.Home(1, 2, 3)), result.shape())
    }

    @Test
    fun addToFolderAppendsOnce() {
        val folder = HomeItem.Folder("", listOf(a, b), Slot.Home(0, 1, 1))
        val start = layout(folder)
        val result = LayoutOps.addToFolder(start, folder.id, c)
        assertEquals(setOf("folder:$a,$b,$c" to Slot.Home(0, 1, 1)), result.shape())
        assertSame(result, LayoutOps.addToFolder(result, folder.id, c))
    }

    @Test
    fun moveAppOntoAppMakesFolder() {
        val start = layout(app(a, Slot.Home(0, 0, 0)), app(b, Slot.Dock(2)))
        val result = LayoutOps.move(start, a, Slot.Dock(2), 4, 5, live)
        assertEquals(setOf("folder:$b,$a" to Slot.Dock(2)), result.shape())
    }

    @Test
    fun moveAppOntoFolderJoinsIt() {
        val folder = HomeItem.Folder("Games", listOf(b, c), Slot.Home(0, 1, 0), id = "f")
        val start = layout(app(a, Slot.Home(0, 0, 0)), folder)
        val result = LayoutOps.move(start, a, Slot.Home(0, 1, 0), 4, 5, live)
        assertEquals(setOf("folder:$b,$c,$a" to Slot.Home(0, 1, 0)), result.shape())
        assertEquals("Games", (result.byId("f") as HomeItem.Folder).name)
    }

    @Test
    fun moveFolderOntoAppSwaps() {
        val folder = HomeItem.Folder("", listOf(b, c), Slot.Home(0, 1, 0), id = "f")
        val start = layout(app(a, Slot.Home(0, 0, 0)), folder)
        val result = LayoutOps.move(start, "f", Slot.Home(0, 0, 0), 4, 5, live)
        assertEquals(setOf(a to Slot.Home(0, 1, 0), "folder:$b,$c" to Slot.Home(0, 0, 0)), result.shape())
    }

    @Test
    fun moveOnSameSlotIsNoOp() {
        val start = layout(app(a, Slot.Home(0, 1, 1)))
        assertSame(start, LayoutOps.move(start, a, Slot.Home(0, 1, 1), 4, 5, live))
    }

    @Test
    fun addFromDrawerOntoAppMakesFolder() {
        val start = layout(app(a, Slot.Home(0, 0, 0)))
        val result = LayoutOps.add(start, HomeItem.App(b, Slot.Home(0, 0, 0)), Slot.Home(0, 0, 0), 4, 5, live)
        assertEquals(setOf("folder:$a,$b" to Slot.Home(0, 0, 0)), result.shape())
    }

    @Test
    fun addSameAppOntoItselfChangesNothing() {
        val start = layout(app(a, Slot.Home(0, 0, 0)))
        val result = LayoutOps.add(start, HomeItem.App(a, Slot.Home(0, 0, 0)), Slot.Home(0, 0, 0), 4, 5, live)
        assertEquals(start.shape(), result.shape())
    }

    @Test
    fun addWidgetOntoOccupiedAreaUsesNextFreeBlock() {
        val start = layout(app(a, Slot.Home(0, 0, 0)))
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 2, spanY = 2)
        val result = LayoutOps.add(start, widget, Slot.Home(0, 0, 0), 4, 5, live)
        assertTrue(("widget:7:2x2" to Slot.Home(0, 1, 0)) in result.shape())
    }

    @Test
    fun widgetIsRefusedInDock() {
        val start = layout()
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 2, spanY = 2)
        assertSame(start, LayoutOps.add(start, widget, Slot.Dock(0), 4, 5, live))
    }

    @Test
    fun widgetNearEdgeIsPulledInsideGrid() {
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 3, 4), spanX = 2, spanY = 2)
        val result = LayoutOps.add(layout(), widget, Slot.Home(0, 3, 4), 4, 5, live)
        assertEquals(setOf("widget:7:2x2" to Slot.Home(0, 2, 3)), result.shape())
    }

    @Test
    fun appCannotLandOnWidgetCell() {
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 2, spanY = 2, id = "w")
        val start = layout(widget, app(a, Slot.Home(0, 3, 3)))
        assertSame(start, LayoutOps.move(start, a, Slot.Home(0, 1, 1), 4, 5, live))
    }

    @Test
    fun widgetMovesOnlyWhereItFits() {
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 2, spanY = 2, id = "w")
        val start = layout(widget, app(a, Slot.Home(0, 3, 3)))
        // Overlaps the app at (3,3): refused.
        assertSame(start, LayoutOps.move(start, "w", Slot.Home(0, 2, 2), 4, 5, live))
        // Overlapping its own old cells is fine.
        val moved = LayoutOps.move(start, "w", Slot.Home(0, 1, 1), 4, 5, live)
        assertTrue(("widget:7:2x2" to Slot.Home(0, 1, 1)) in moved.shape())
    }

    @Test
    fun resizeWidgetOnlyIntoFreeCells() {
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 2, spanY = 1, id = "w")
        val start = layout(widget, app(a, Slot.Home(0, 0, 1)))
        assertSame(start, LayoutOps.resize(start, "w", 2, 2, 4, 5, live))
        val wider = LayoutOps.resize(start, "w", 4, 1, 4, 5, live)
        assertTrue(("widget:7:4x1" to Slot.Home(0, 0, 0)) in wider.shape())
    }

    @Test
    fun resizeToFromLeftHandleShiftsCorner() {
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 2, 0), spanX = 2, spanY = 1, id = "w")
        val start = layout(widget, app(a, Slot.Home(0, 0, 1)))
        val grown = LayoutOps.resizeTo(start, "w", 0, 0, 4, 1, 4, 5, live)
        assertTrue(("widget:7:4x1" to Slot.Home(0, 0, 0)) in grown.shape())
        // Growing down over the app at (0, 1) is refused; off the grid too.
        assertSame(start, LayoutOps.resizeTo(start, "w", 0, 0, 4, 2, 4, 5, live))
        assertSame(start, LayoutOps.resizeTo(start, "w", 3, 0, 2, 1, 4, 5, live))
    }

    @Test
    fun appDroppedOnWidgetGoesToNextFreeCell() {
        val start = layout(HomeItem.Builtin(KirieWidget.CLOCK, Slot.Home(0, 0, 0), 4, 2))
        val result = LayoutOps.add(start, HomeItem.App(a, Slot.Home(0, 0, 0)), Slot.Home(0, 1, 1), 4, 5, live)
        assertTrue((a to Slot.Home(0, 0, 2)) in result.shape())
    }

    @Test
    fun staleIconOnTargetIsReplaced() {
        val gone = "pkg.gone/.Main#0"
        val start = layout(app(gone, Slot.Home(0, 0, 0)))
        val result = LayoutOps.add(start, HomeItem.App(a, Slot.Home(0, 0, 0)), Slot.Home(0, 0, 0), 4, 5, live)
        assertEquals(setOf(a to Slot.Home(0, 0, 0)), result.shape())
    }

    @Test
    fun firstFreeSlotSpillsToNextPage() {
        val full = layout(app(a, Slot.Home(0, 0, 0)), app(b, Slot.Home(0, 1, 0)))
        assertEquals(Slot.Home(1, 0, 0), LayoutOps.firstFreeHomeSlot(full, 2, 1, live))
    }

    @Test
    fun removingFromFolderLeavesOneAppAsIcon() {
        val folder = HomeItem.Folder("", listOf(a, b), Slot.Home(0, 1, 0), id = "f")
        val result = LayoutOps.removeFromFolder(layout(folder), "f", a)
        assertEquals(setOf(b to Slot.Home(0, 1, 0)), result.shape())
    }

    @Test
    fun removePackageOnlyMatchesSameUserAndCleansFolders() {
        val work = "pkg.a/.Main#10"
        val folder = HomeItem.Folder("", listOf(a, b, c), Slot.Home(0, 2, 0), id = "f")
        val start = layout(app(a, Slot.Home(0, 0, 0)), app(work, Slot.Home(0, 1, 0)), folder)
        val result = LayoutOps.removePackage(start, "pkg.a", 0)
        assertEquals(setOf(work to Slot.Home(0, 1, 0), "folder:$b,$c" to Slot.Home(0, 2, 0)), result.shape())
    }

    @Test
    fun shrinkingGridMovesItemsBackInsideAndShrinksWidgets() {
        val start = layout(
            app(a, Slot.Home(0, 0, 0)),
            app(b, Slot.Home(0, 5, 0)),
            app(c, Slot.Dock(6)),
            HomeItem.Widget(7, "p/.W", Slot.Home(1, 0, 0), spanX = 5, spanY = 1),
        )
        val result = LayoutOps.fitToGrid(start, 4, 5, 5, live)
        assertEquals(
            setOf(
                a to Slot.Home(0, 0, 0),
                b to Slot.Home(0, 1, 0),
                c to Slot.Home(0, 2, 0),
                "widget:7:4x1" to Slot.Home(1, 0, 0),
            ),
            result.shape(),
        )
    }

    @Test
    fun codecRoundTripsEveryKindAndReadsVersion1() {
        val original = layout(
            app(a, Slot.Home(0, 0, 0)),
            HomeItem.Folder("Games", listOf(b, c), Slot.Dock(1), id = "f"),
            HomeItem.Widget(7, "p/.W", Slot.Home(1, 0, 0), 2, 3, id = "w"),
            HomeItem.Builtin(KirieWidget.CLOCK, Slot.Home(0, 0, 1), 4, 2, id = "k"),
            HomeItem.Shortcut("pkg.a", "compose", 0, "New message", Slot.Home(0, 3, 4), id = "s"),
        )
        assertEquals(original, LayoutCodec.decode(LayoutCodec.encode(original)))

        val v1 = """{"version":1,"initialized":true,"items":[{"app":"$a","c":"home","p":0,"x":1,"y":2}]}"""
        assertEquals(setOf(a to Slot.Home(0, 1, 2)), LayoutCodec.decode(v1).shape())
    }

    @Test
    fun restorePutsItemBackInItsCell() {
        val item = app(a, Slot.Home(0, 2, 1))
        val removed = LayoutOps.remove(layout(item, app(b, Slot.Home(0, 0, 0))), item)
        val result = LayoutOps.restore(removed, item, 4, 5, live)
        assertEquals(setOf(a to Slot.Home(0, 2, 1), b to Slot.Home(0, 0, 0)), result.shape())
    }

    @Test
    fun restoreFindsAnotherCellWhenTaken() {
        val item = app(a, Slot.Home(0, 0, 0))
        val taken = layout(app(b, Slot.Home(0, 0, 0)))
        val result = LayoutOps.restore(taken, item, 4, 5, live)
        assertEquals(setOf(b to Slot.Home(0, 0, 0), a to Slot.Home(0, 1, 0)), result.shape())
    }

    @Test
    fun restoreTwiceDoesNothing() {
        val item = app(a, Slot.Home(0, 0, 0))
        val start = layout(item)
        assertSame(start, LayoutOps.restore(start, item, 4, 5, live))
    }

    @Test
    fun addedEmptyPageIsSavedAndRestored() {
        val start = layout(app(a, Slot.Home(0, 0, 0)))
        val added = LayoutOps.addPage(start)
        assertEquals(2, added.usedPageCount)
        val restored = LayoutCodec.decode(LayoutCodec.encode(added))
        assertEquals(2, restored.usedPageCount)
        assertEquals(3, LayoutOps.addPage(restored).usedPageCount)
    }

    @Test
    fun removingEmptyPageShiftsLaterPagesAndForgetsIt() {
        val start = LayoutOps.addPage(LayoutOps.addPage(layout(app(a, Slot.Home(0, 0, 0)))))
        val withItem = start.copy(items = start.items + app(b, Slot.Home(2, 1, 1)))
        assertEquals(3, withItem.usedPageCount)
        val result = LayoutOps.removePage(withItem, 1)
        assertEquals(2, result.usedPageCount)
        assertEquals(setOf(a to Slot.Home(0, 0, 0), b to Slot.Home(1, 1, 1)), result.shape())
        // A page with an item is never removed.
        assertSame(result, LayoutOps.removePage(result, 1))
    }

    @Test
    fun oldLayoutsWithoutPageCountStillLoad() {
        val json = """{"version":2,"initialized":true,"items":[{"id":"x","t":"app","app":"$a","c":"home","p":3,"x":0,"y":0}]}"""
        val decoded = LayoutCodec.decode(json)
        assertEquals(1, decoded.pages)
        assertEquals(4, decoded.usedPageCount)
    }

    @Test
    fun swapPagesMovesEverythingAndKeepsCells() {
        val start = layout(
            app(a, Slot.Home(0, 1, 2)),
            app(b, Slot.Home(1, 3, 0)),
            app(c, Slot.Dock(0)),
        )
        val result = LayoutOps.swapPages(start, 0, 1)
        assertEquals(
            setOf(a to Slot.Home(1, 1, 2), b to Slot.Home(0, 3, 0), c to Slot.Dock(0)),
            result.shape(),
        )
    }

    @Test
    fun swapWithEmptyPageLeavesGap() {
        val start = layout(app(a, Slot.Home(1, 0, 0)))
        val result = LayoutOps.swapPages(start, 1, 2)
        assertEquals(setOf(a to Slot.Home(2, 0, 0)), result.shape())
    }
}
