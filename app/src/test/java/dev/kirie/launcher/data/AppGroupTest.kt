package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppGroupTest {
    @Test
    fun roundTrips() {
        val groups = listOf(
            AppGroup("a1", "Work stuff", listOf("pkg.a/.Main#0", "pkg.b/.Main#10")),
            AppGroup("b2", "Empty", emptyList()),
        )
        assertEquals(groups, AppGroup.decode(AppGroup.encode(groups)))
    }

    @Test
    fun namesCannotBreakTheFormat() {
        val decoded = AppGroup.decode(AppGroup.encode(listOf(AppGroup("x", "Tab\tname\nhere", listOf("k")))))
        assertEquals(listOf(AppGroup("x", "Tab name here", listOf("k"))), decoded)
    }

    @Test
    fun badLinesAreDropped() {
        assertEquals(emptyList<AppGroup>(), AppGroup.decode(null))
        assertEquals(listOf(AppGroup("ok", "Ok", emptyList())), AppGroup.decode("junk\n\tnoid\nok\tOk\t"))
    }

    @Test
    fun moveAppLeavesOtherGroups() {
        val groups = listOf(AppGroup("a", "A", listOf("x", "y")), AppGroup("b", "B", listOf("z")))
        val moved = groups.moveApp("x", "b")
        assertEquals(listOf("y"), moved[0].apps)
        assertEquals(listOf("z", "x"), moved[1].apps)
    }
}
