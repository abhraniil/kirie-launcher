package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SortingFoldersTest {
    private val apps = listOf(
        SortingFolders.App("b", "Beta", 1),
        SortingFolders.App("a", "Alpha", 1),
        SortingFolders.App("c", "Calc", 2),
    )

    private fun layout(auto: Int, vararg keys: String) =
        HomeLayout(listOf(HomeItem.Folder("x", keys.toList(), Slot.Home(0, 0, 0), auto = auto)))

    private fun keys(l: HomeLayout) = (l.items.single() as HomeItem.Folder).appKeys

    @Test fun fillsByNameAndKeepsEveryAppItHeld() {
        assertEquals(listOf("a", "b"), keys(SortingFolders.sort(layout(1), apps)))
        // "c" is of another kind: it stays all the same.
        assertEquals(listOf("b", "c", "a"), keys(SortingFolders.sort(layout(1, "b", "c"), apps)))
    }

    @Test fun plainFoldersAndEmptyKindsAreLeftAlone() {
        val plain = layout(-1, "c")
        assertSame(plain, SortingFolders.sort(plain, apps))
        val none = layout(9, "c")
        assertSame(none, SortingFolders.sort(none, apps))
    }

    @Test fun aBigFolderAndItsKindSurviveSaving() {
        val folder = HomeItem.Folder("x", listOf("a", "b"), Slot.Home(0, 1, 1), big = true, auto = 1)
        val read = LayoutCodec.decode(LayoutCodec.encode(HomeLayout(listOf(folder)))).items.single()
        assertEquals(folder, read)
        assertEquals(2, read.spanX)
    }

    @Test fun anAppTakenOutIsNotPutBack() {
        val sorted = SortingFolders.sort(layout(1), apps)
        val folder = sorted.items.single() as HomeItem.Folder
        // The person drags "a" out of the folder.
        val takenOut = HomeLayout(listOf(folder.copy(appKeys = folder.appKeys - "a")))
        assertEquals(listOf("b"), keys(SortingFolders.sort(takenOut, apps)))
        // A newly installed app of the kind still comes in.
        assertEquals(listOf("b", "d"), keys(SortingFolders.sort(takenOut, apps + SortingFolders.App("d", "Delta", 1))))
    }
}
