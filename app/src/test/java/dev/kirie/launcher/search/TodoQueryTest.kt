package dev.kirie.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoQueryTest {
    @Test
    fun readsWhatToDo() {
        assertEquals("Buy milk", TodoQuery.read("todo buy milk"))
        assertEquals("Call Ana", TodoQuery.read("To-do: call Ana "))
        assertEquals("Pay rent", TodoQuery.read("add to do pay rent"))
        assertEquals("Bread", TodoQuery.read("add bread to my list"))
        assertEquals("Eggs", TodoQuery.read("Add eggs to the shopping list"))
    }

    @Test
    fun leavesOtherSearchesAlone() {
        listOf("todo", "todoist", "tasks", "taskbar", "add", "mail to list", "").forEach { assertNull(it, TodoQuery.read(it)) }
    }
}
