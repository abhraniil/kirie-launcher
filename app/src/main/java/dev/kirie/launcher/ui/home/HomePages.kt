package dev.kirie.launcher.ui.home

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue

/**
 * Maps the home pager's page indices to the real home pages.
 *
 * Without looping the two are the same. With looping the pager gets a very long run of
 * indices and each one shows real page `(index - base) mod count`, so swiping keeps going
 * round the pages in both directions with no end and no jump. [base] is moved whenever the
 * page count changes, so the page on screen stays the same real page.
 */
@Immutable
data class PageMap(
    val count: Int,
    val loop: Boolean,
    val base: Int,
    /** Edit mode: one more pager page after the last, the "+" that adds a page (never looping). */
    val plusPage: Boolean = false,
) {
    /** How many pages the pager itself has. */
    val pagerCount: Int get() = if (loop) VIRTUAL_PAGES else count + if (plusPage) 1 else 0

    /** True for the pager index of the "+" page. */
    fun isPlus(index: Int): Boolean = plusPage && !loop && index == count

    /** The real home page shown at pager index [index]. */
    fun real(index: Int): Int = if (loop) Math.floorMod(index - base, count) else index.coerceIn(0, count - 1)

    /** The pager index showing real page [page] that is closest to pager index [from]. */
    fun indexFor(page: Int, from: Int): Int {
        if (!loop) return page
        var step = Math.floorMod(page - real(from), count)
        if (step > count / 2) step -= count
        return from + step
    }

    /**
     * Who owns pager index [index] while the window is centred on [anchor]: each real page is
     * drawn once only (a widget's view can't sit on two pages), in a run of [count] indices
     * round the anchor. With an even count the leftover page goes to [leftSide] or the right.
     */
    fun hosts(index: Int, anchor: Int, leftSide: Boolean): Boolean {
        if (!loop) return true
        val (lo, hi) = window(leftSide)
        return index - anchor in lo..hi
    }

    /** The pager indices, relative to the anchor, that currently show a page. */
    fun window(leftSide: Boolean): Pair<Int, Int> {
        if (!loop) return Int.MIN_VALUE / 2 to Int.MAX_VALUE / 2
        return if (leftSide) {
            val lo = -(count / 2)
            lo to lo + count - 1
        } else {
            val hi = count / 2
            hi - count + 1 to hi
        }
    }

    companion object {
        /** Keeps the map next to the pager's own saved index when the activity is recreated. */
        val Saver: Saver<PageMap, Any> = listSaver(
            save = { listOf(it.count, if (it.loop) 1 else 0, it.base, if (it.plusPage) 1 else 0) },
            restore = { (count, loop, base, plus) -> PageMap(count, loop == 1, base, plus == 1) },
        )

        /** Far more pages than anyone will swipe through, but safe from overflow. */
        const val VIRTUAL_PAGES = 2_000_000

        /** A pager index near the middle that shows real page 0 when base is 0. */
        fun middle(count: Int): Int = VIRTUAL_PAGES / 2 - Math.floorMod(VIRTUAL_PAGES / 2, count)
    }
}

/**
 * Where the loop window is centred (the settled page) and which side gets the spare page.
 * Frozen while an item is dragged, so the page it came from is never redrawn mid-drag.
 */
@Stable
class LoopWindow(anchor: Int) {
    var anchor by mutableIntStateOf(anchor)
    var leftSide by mutableStateOf(false)
}
