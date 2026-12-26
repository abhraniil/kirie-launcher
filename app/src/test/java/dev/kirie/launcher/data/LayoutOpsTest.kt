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
            is HomeItem.Stack -> "stack:" + it.widgets.joinToString(",") { w -> w.id }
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
    fun widgetMovesAndOverlapsItsOldPlace() {
        val widget = HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 2, spanY = 2, id = "w")
        val start = layout(widget, app(a, Slot.Home(0, 3, 3)))
        // The app at (3,3) is in the way: it steps down to the nearest free cell.
        val pushed = LayoutOps.move(start, "w", Slot.Home(0, 2, 2), 4, 5, live)
        assertEquals(setOf("widget:7:2x2" to Slot.Home(0, 2, 2), a to Slot.Home(0, 3, 4)), pushed.shape())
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
        // Growing down over the app at (0, 1) moves the app below; off the grid is refused.
        val over = LayoutOps.resizeTo(start, "w", 0, 0, 4, 2, 4, 5, live)
        assertEquals(setOf("widget:7:4x2" to Slot.Home(0, 0, 0), a to Slot.Home(0, 0, 2)), over.shape())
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
    fun appsChangePlacesInAFolder() {
        val start = layout(HomeItem.Folder("Games", listOf(a, b, c), Slot.Dock(1), id = "f"))
        fun order(l: HomeLayout) = (l.byId("f") as HomeItem.Folder).appKeys
        assertEquals(listOf(b, c, a), order(LayoutOps.moveInFolder(start, "f", a, c)))
        assertEquals(listOf(c, a, b), order(LayoutOps.moveInFolder(start, "f", c, a)))
        assertEquals(start, LayoutOps.moveInFolder(start, "f", a, "gone"))
    }

    @Test
    fun findsTheFreeCellNearestToAWidget() {
        val start = layout(HomeItem.Widget(7, "p/.W", Slot.Home(0, 0, 0), spanX = 4, spanY = 2), app(a, Slot.Home(0, 1, 2)))
        assertEquals(Slot.Home(0, 0, 2), LayoutOps.nearestFreeCell(start, Slot.Home(0, 0, 1), 4, 5, live))
        assertEquals(Slot.Home(0, 2, 2), LayoutOps.nearestFreeCell(start, Slot.Home(0, 2, 0), 4, 5, live))
        assertEquals(null, LayoutOps.nearestFreeCell(start, Slot.Home(0, 0, 0), 4, 2, live))
    }

    @Test
    fun aSmallerGridKeepsIconsOnTheirPage() {
        val start = layout(app(a, Slot.Home(0, 0, 0)), app(b, Slot.Home(2, 5, 1)))
        val result = LayoutOps.fitToGrid(start, 4, 5, 5, live)
        assertEquals(setOf(a to Slot.Home(0, 0, 0), b to Slot.Home(2, 0, 0)), result.shape())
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

    private fun widget(id: String, x: Int, y: Int, sx: Int = 2, sy: Int = 2, wid: Int = 7) =
        HomeItem.Widget(wid, "p/.W", Slot.Home(0, x, y), sx, sy, id = id)

    @Test
    fun widgetPushesIconsToTheNearestFreeCells() {
        val start = layout(widget("w", 0, 0), app(a, Slot.Home(0, 0, 2)), app(b, Slot.Home(0, 1, 3)))
        val result = LayoutOps.move(start, "w", Slot.Home(0, 0, 2), 4, 5, live)
        assertEquals(Slot.Home(0, 0, 2), result.byId("w")!!.slot)
        // Both stay on the page, clear of the widget and of each other.
        val cells = result.items.flatMap { it.cells() }
        assertEquals(cells.size, cells.toSet().size)
        assertEquals(Slot.Home(0, 0, 1), result.byId(a)!!.slot)
        assertTrue((result.byId(b)!!.slot as Slot.Home).page == 0)
    }

    @Test
    fun widgetIsRefusedWhenNothingCanMakeRoom() {
        // A 2 x 2 grid: the widget needs the whole page and the icon has nowhere to go.
        val start = layout(widget("w", 0, 0).copy(slot = Slot.Home(1, 0, 0)), app(a, Slot.Home(0, 0, 0)))
        assertSame(start, LayoutOps.move(start, "w", Slot.Home(0, 0, 0), 2, 2, live))
    }

    @Test
    fun resizingPushesIconsAside() {
        val start = layout(widget("w", 0, 0), app(a, Slot.Home(0, 2, 0)))
        val result = LayoutOps.resizeTo(start, "w", 0, 0, 3, 2, 4, 5, live)
        assertEquals(3, result.byId("w")!!.spanX)
        assertEquals(Slot.Home(0, 3, 0), result.byId(a)!!.slot)
    }

    @Test
    fun sameSizeWidgetsStackAndComeApart() {
        val start = layout(widget("w1", 0, 0, wid = 1), widget("w2", 2, 0, wid = 2))
        val stacked = LayoutOps.move(start, "w1", Slot.Home(0, 2, 0), 4, 5, live)
        assertEquals(setOf("stack:w1,w2" to Slot.Home(0, 2, 0)), stacked.shape())
        assertEquals(listOf(1, 2), stacked.appWidgets.map { it.appWidgetId })

        // Dragging a widget inside the stack moves all of it.
        val moved = LayoutOps.move(stacked, "w2", Slot.Home(1, 0, 0), 4, 5, live)
        val stack = moved.items.single() as HomeItem.Stack
        assertEquals(Slot.Home(1, 0, 0), stack.slot)
        assertTrue(stack.widgets.all { it.slot == stack.slot })

        val apart = LayoutOps.unstack(moved, "w1", 4, 5, live)
        assertEquals(setOf("widget:2:2x2" to Slot.Home(1, 0, 0), "widget:1:2x2" to Slot.Home(1, 2, 0)), apart.shape())
    }

    @Test
    fun stackTargetNeedsTheSamePlaceAndSize() {
        val start = layout(widget("w1", 0, 0, wid = 1), widget("w2", 2, 0, wid = 2), app(a, Slot.Home(0, 0, 3)))
        assertEquals("w2", LayoutOps.stackTarget(start, "w1", Slot.Home(0, 2, 0), 4, 5, live)?.id)
        // Pulled inside the grid first, as the drop is.
        assertEquals("w2", LayoutOps.stackTarget(start, "w1", Slot.Home(0, 3, 0), 4, 5, live)?.id)
        assertEquals(null, LayoutOps.stackTarget(start, "w1", Slot.Home(0, 1, 0), 4, 5, live))
        assertEquals(null, LayoutOps.stackTarget(start, "w1", Slot.Home(0, 0, 3), 4, 5, live))
        assertEquals(null, LayoutOps.stackTarget(start, a, Slot.Home(0, 2, 0), 4, 5, live))
    }

    @Test
    fun aSmallerWidgetStacksOnlyWhenItLiesOnTheBiggerOne() {
        val start = layout(
            HomeItem.Builtin(KirieWidget.NOTE, Slot.Home(0, 0, 3), 1, 1, id = "small"),
            HomeItem.Builtin(KirieWidget.MONTH, Slot.Home(0, 0, 0), 3, 2, id = "big"),
        )
        assertEquals("big", LayoutOps.stackTarget(start, "small", Slot.Home(0, 2, 1), 4, 5, live)?.id)
        assertEquals(null, LayoutOps.stackTarget(start, "small", Slot.Home(0, 3, 1), 4, 5, live))
        // The bigger one is not squeezed into the smaller one.
        assertEquals(null, LayoutOps.stackTarget(start, "big", Slot.Home(0, 0, 3), 4, 5, live))
        val stacked = LayoutOps.move(start, "small", Slot.Home(0, 1, 1), 4, 5, live).items.single() as HomeItem.Stack
        assertEquals(3 to 2, stacked.spanX to stacked.spanY)
        assertEquals(Slot.Home(0, 0, 0), stacked.slot)
    }

    @Test
    fun widgetAddedToAStackTakesItsSize() {
        val start = layout(widget("w", 0, 0, sx = 4, sy = 2))
        val result = LayoutOps.stack(start, "w", HomeItem.Builtin(KirieWidget.NOTE, Slot.Home(0, 0, 0), 1, 1, id = "n"))!!
        val stack = result.items.single() as HomeItem.Stack
        assertEquals(listOf("n", "w"), stack.widgets.map { it.id })
        assertTrue(stack.widgets.all { it.spanX == 4 && it.spanY == 2 })
        assertEquals(null, LayoutOps.stack(layout(app(a, Slot.Home(0, 0, 0))), a, widget("w", 0, 0)))
    }

    @Test
    fun stackSurvivesSavingAndLoading() {
        val start = LayoutOps.stack(layout(widget("w", 0, 0)), "w", widget("x", 0, 0, wid = 9))!!
        val stack = (start.items.single() as HomeItem.Stack).copy(rotates = true)
        val saved = start.copy(items = listOf(stack))
        assertEquals(saved, LayoutCodec.decode(LayoutCodec.encode(saved)))
    }

    @Test
    fun tidyFillsGapsRoundWidgets() {
        val start = layout(widget("w", 0, 2, sx = 2, sy = 1), app(a, Slot.Home(0, 3, 1)), app(b, Slot.Home(0, 3, 2)), app(c, Slot.Home(0, 1, 4)), app("gone", Slot.Home(0, 0, 1)))
        val tidy = LayoutOps.tidyPage(start, 0, 4, 5, live)
        // From the topmost icon's row on, past the app that is missing for now.
        assertEquals(listOf(Slot.Home(0, 1, 1), Slot.Home(0, 2, 1), Slot.Home(0, 3, 1)), listOf(a, b, c).map { tidy.byId(it)!!.slot })
        assertEquals(Slot.Home(0, 0, 2), tidy.byId("w")!!.slot)
        assertSame(tidy, LayoutOps.tidyPage(tidy, 0, 4, 5, live))
        assertSame(start, LayoutOps.tidyPage(start, 1, 4, 5, live))
    }

    @Test
    fun tidyKeepsReadingOrder() {
        val start = layout(app(a, Slot.Home(0, 0, 1)), app(b, Slot.Home(0, 1, 1)), app(c, Slot.Home(0, 1, 0)))
        assertEquals(Slot.Home(0, 0, 0), LayoutOps.tidyPage(start, 0, 2, 2, live).byId(c)!!.slot)
        assertEquals(Slot.Home(0, 1, 0), LayoutOps.tidyPage(start, 0, 2, 2, live).byId(a)!!.slot)
        assertEquals(Slot.Home(0, 0, 1), LayoutOps.tidyPage(start, 0, 2, 2, live).byId(b)!!.slot)
    }
}
