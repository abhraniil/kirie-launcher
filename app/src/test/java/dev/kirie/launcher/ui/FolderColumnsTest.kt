package dev.kirie.launcher.ui

import dev.kirie.launcher.ui.home.folderColumns
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderColumnsTest {
    @Test
    fun columnsGrowWithTheFolder() {
        assertEquals(2, folderColumns(1))
        assertEquals(2, folderColumns(4))
        assertEquals(3, folderColumns(5))
        assertEquals(3, folderColumns(9))
        assertEquals(4, folderColumns(10))
        assertEquals(4, folderColumns(40))
    }
}
