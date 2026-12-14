package dev.kirie.launcher.ui.home

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * The home pages, with optional endless looping.
 *
 * Looping is done the usual way for a carousel: the pager gets a very long run of "virtual"
 * pages and each one shows real page `(virtual - offset) mod count`, so swiping right past the
 * last page simply slides on to the first, with no jump back across the others. Everything
 * outside the pager works in real pages ([current], [animateTo]).
 */
@Stable
class HomePages internal constructor(
    val pager: PagerState,
    private val realCount: State<Int>,
) {
    /** True while the pager is in its long looping run. */
    var looping by mutableStateOf(false)
        internal set

    // The real page count and offset the virtual pages are mapped with. They change together,
    // in one step, when the real page count changes, so the page on screen never jumps.
    internal var mapCount by mutableIntStateOf(realCount.value)
    internal var offset by mutableIntStateOf(0)

    /** How many real pages there are. */
    val count: Int get() = if (looping) mapCount else realCount.value

    /** The real page shown at the pager's [virtual] index. */
    fun real(virtual: Int): Int = if (looping) (virtual - offset).mod(mapCount) else virtual

    /** The real page on screen. */
    val current: Int get() = real(pager.currentPage)

    /** The pager index for real page [page] on the current lap, so moves take the short way. */
    fun virtualFor(page: Int): Int {
        if (!looping) return page
        val delta = (page - current).mod(mapCount)
        // Go back instead of forward when that's shorter.
        val step = if (delta > mapCount / 2) delta - mapCount else delta
        return pager.currentPage + step
    }

    suspend fun animateTo(page: Int) = pager.animateScrollToPage(virtualFor(page))

    /** One page left (-1) or right (+1), wrapping round when looping. Returns false at an end. */
    suspend fun step(direction: Int): Boolean {
        val target = pager.currentPage + direction
        if (!looping && target !in 0 until pager.pageCount) return false
        pager.animateScrollToPage(target)
        return true
    }

    /**
     * Pages kept composed either side of the one on screen. While looping, few enough that no
     * real page (with a widget's single view) is ever composed twice, prefetch included.
     */
    val keepComposed: Int get() = if (looping) ((mapCount - 2) / 2).coerceAtLeast(0) else realCount.value

    companion object {
        internal const val VIRTUAL_PAGES = 100_000
    }
}

/**
 * Remembers the home pages for [pageCount] real pages. They loop when [loop] is on and there
 * is more than one page.
 */
@Composable
fun rememberHomePages(pageCount: Int, loop: Boolean): HomePages {
    val countState = rememberUpdatedState(pageCount)
    val holder = remember { arrayOfNulls<HomePages>(1) }
    val pager = rememberPagerState { holder[0]?.let { if (it.looping) HomePages.VIRTUAL_PAGES else countState.value } ?: countState.value }
    val pages = remember(pager) { HomePages(pager, countState).also { holder[0] = it } }
    val wantLoop = loop && pageCount > 1
    LaunchedEffect(wantLoop, pageCount) {
        when {
            wantLoop && !pages.looping -> {
                // Start in the middle of the long run, on the same real page.
                val page = pager.currentPage.coerceIn(0, pageCount - 1)
                pages.mapCount = pageCount
                pages.offset = 0
                pages.looping = true
                pager.requestScrollToPage(page + (HomePages.VIRTUAL_PAGES / 2 / pageCount) * pageCount)
            }
            !wantLoop && pages.looping -> {
                val page = pages.current.coerceAtMost(pageCount - 1)
                pages.looping = false
                pager.requestScrollToPage(page)
            }
            pages.looping && pages.mapCount != pageCount -> {
                // Pages were added or removed: keep the same real page on screen.
                val page = pages.current.coerceAtMost(pageCount - 1)
                pages.offset = pager.currentPage - page
                pages.mapCount = pageCount
            }
        }
    }
    return pages
}
