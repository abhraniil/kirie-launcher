package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LayoutOpsTest {
    private val a = "pkg.a/.Main#0"
    private val b = "pkg.b/.Main#0"
    private val c = "pkg.c/.Main#0"
    private val live = setOf(a, b, c)

    private fun layout(vararg items: HomeItem) = HomeLayout(items.toList(), initialized = true)

    @Test
    fun moveToEmptyCell() {
        val start = layout(HomeItem(a, Slot.Home(0, 0, 0)))
        val result = LayoutOps.drop(start, a, Slot.Home(0, 0, 0), Slot.Home(1, 2, 3), 4, 5, live)
        assertEquals(listOf(HomeItem(a, Slot.Home(1, 2, 3))), result.items)
    }

    @Test
    fun moveOntoOccupiedCellSwaps() {
        val start = layout(HomeItem(a, Slot.Home(0, 0, 0)), HomeItem(b, Slot.Dock(2)))
        val result = LayoutOps.drop(start, a, Slot.Home(0, 0, 0), Slot.Dock(2), 4, 5, live)
        assertEquals(
            setOf(HomeItem(a, Slot.Dock(2)), HomeItem(b, Slot.Home(0, 0, 0))),
            result.items.toSet(),
        )
    }

    @Test
    fun dropOnSameSlotIsNoOp() {
        val start = layout(HomeItem(a, Slot.Home(0, 1, 1)))
        assertSame(start, LayoutOps.drop(start, a, Slot.Home(0, 1, 1), Slot.Home(0, 1, 1), 4, 5, live))
    }

    @Test
    fun addFromDrawerOntoOccupiedCellUsesNextFreeCell() {
        val start = layout(HomeItem(a, Slot.Home(0, 0, 0)))
        val result = LayoutOps.drop(start, b, null, Slot.Home(0, 0, 0), 4, 5, live)
        assertEquals(HomeItem(b, Slot.Home(0, 1, 0)), result.items.last())
    }

    @Test
    fun addFromDrawerOntoOccupiedDockIsRefused() {
        val start = layout(HomeItem(a, Slot.Dock(0)))
        assertSame(start, LayoutOps.drop(start, b, null, Slot.Dock(0), 4, 5, live))
    }

    @Test
    fun staleIconOnTargetIsReplaced() {
        val gone = "pkg.gone/.Main#0"
        val start = layout(HomeItem(gone, Slot.Home(0, 0, 0)))
        val result = LayoutOps.drop(start, a, null, Slot.Home(0, 0, 0), 4, 5, live)
        assertEquals(listOf(HomeItem(a, Slot.Home(0, 0, 0))), result.items)
    }

    @Test
    fun firstFreeSlotSpillsToNextPage() {
        val full = layout(
            HomeItem(a, Slot.Home(0, 0, 0)),
            HomeItem(b, Slot.Home(0, 1, 0)),
        )
        assertEquals(Slot.Home(1, 0, 0), LayoutOps.firstFreeHomeSlot(full, 2, 1, live))
    }

    @Test
    fun removePackageOnlyMatchesSameUser() {
        val work = "pkg.a/.Main#10"
        val start = layout(HomeItem(a, Slot.Home(0, 0, 0)), HomeItem(work, Slot.Home(0, 1, 0)))
        val result = LayoutOps.removePackage(start, "pkg.a", 0)
        assertEquals(listOf(HomeItem(work, Slot.Home(0, 1, 0))), result.items)
    }

    @Test
    fun shrinkingGridMovesIconsBackInside() {
        val start = layout(
            HomeItem(a, Slot.Home(0, 0, 0)),
            HomeItem(b, Slot.Home(0, 5, 0)),
            HomeItem(c, Slot.Dock(6)),
        )
        val result = LayoutOps.fitToGrid(start, 4, 5, 5, live)
        assertEquals(
            setOf(
                HomeItem(a, Slot.Home(0, 0, 0)),
                HomeItem(b, Slot.Home(0, 1, 0)),
                HomeItem(c, Slot.Home(0, 2, 0)),
            ),
            result.items.toSet(),
        )
    }
}
