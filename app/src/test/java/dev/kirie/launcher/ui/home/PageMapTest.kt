package dev.kirie.launcher.ui.home

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageMapTest {
    @Test
    fun plainPagesAreTheirOwnIndex() {
        val map = PageMap(3, loop = false, base = 0)
        assertEquals(3, map.pagerCount)
        assertEquals(2, map.real(2))
        assertEquals(1, map.indexFor(1, from = 2))
    }

    @Test
    fun loopingWrapsBothWays() {
        val start = PageMap.middle(3)
        val map = PageMap(3, loop = true, base = 0)
        assertEquals(0, map.real(start))
        assertEquals(1, map.real(start + 1))
        assertEquals(2, map.real(start + 2))
        assertEquals(0, map.real(start + 3))
        assertEquals(2, map.real(start - 1))
    }

    @Test
    fun indexForTakesTheShortWay() {
        val start = PageMap.middle(4)
        val map = PageMap(4, loop = true, base = 0)
        // From page 3, page 0 is one step right, not three steps left.
        assertEquals(start + 4, map.indexFor(0, from = start + 3))
        assertEquals(start - 1, map.indexFor(3, from = start))
    }

    @Test
    fun movingBaseKeepsThePageOnScreen() {
        val index = PageMap.middle(3) + 2
        val old = PageMap(3, loop = true, base = 0)
        val current = old.real(index)
        val grown = PageMap(4, loop = true, base = index - current)
        assertEquals(current, grown.real(index))
    }

    @Test
    fun everyPageIsDrawnExactlyOnce() {
        for (count in 2..6) for (left in listOf(true, false)) {
            val map = PageMap(count, loop = true, base = 0)
            val anchor = PageMap.middle(count) + 1
            val hosted = (anchor - count..anchor + count).filter { map.hosts(it, anchor, left) }
            assertEquals(count, hosted.size)
            assertEquals((0 until count).toSet(), hosted.map { map.real(it) }.toSet())
            assertTrue(anchor in hosted)
        }
    }

    @Test
    fun twoPagesPutTheOtherOnTheSwipeSide() {
        val map = PageMap(2, loop = true, base = 0)
        val anchor = PageMap.middle(2)
        assertTrue(map.hosts(anchor - 1, anchor, leftSide = true))
        assertTrue(map.hosts(anchor + 1, anchor, leftSide = false))
    }

    @Test
    fun savedMapShowsTheSamePageAfterARestore() {
        val map = PageMap(4, loop = true, base = 3)
        val index = PageMap.middle(4) + 5
        val saved = with(PageMap.Saver) { SaverScope { true }.save(map) }!!
        val restored = PageMap.Saver.restore(saved)!!
        assertEquals(map, restored)
        assertEquals(map.real(index), restored.real(index))
    }
}
