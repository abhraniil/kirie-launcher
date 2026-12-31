package dev.kirie.launcher.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val layout = HomeLayout(
        items = listOf(
            HomeItem.App("pkg.a/.Main#0", Slot.Home(0, 0, 0), id = "a"),
            HomeItem.Widget(42, "pkg.w/.Provider", Slot.Home(0, 0, 1), 2, 2, id = "w"),
            HomeItem.Builtin(KirieWidget.CLOCK, Slot.Home(1, 0, 0), 4, 2, id = "c"),
        ),
        initialized = true,
    )

    @Test fun roundTripKeepsWidgetsAsPlaceholders() {
        val settings = JSONObject().put("grid_columns", JSONObject().put("i", 5))
        val overrides = mapOf("pkg.a/.Main#0" to AppOverride(label = "Mail"))
        val text = Backup.build(settings, layout, overrides).toString()
        val back = Backup.parse(text)!!
        assertEquals(5, back.settings.getJSONObject("grid_columns").getInt("i"))
        assertEquals(overrides, back.overrides)
        assertEquals(listOf("a", "w", "c"), back.layout.items.map { it.id })
        val widget = back.layout.items.filterIsInstance<HomeItem.Widget>().single()
        // The widget id belonged to the old install; what the widget is, where and how big, stay.
        assertTrue(widget.isPending)
        assertEquals("pkg.w/.Provider", widget.provider)
        assertEquals(Slot.Home(0, 0, 1), widget.slot)
        assertEquals(2 to 2, widget.spanX to widget.spanY)
    }

    @Test fun keepsNotesAndWidgetsInsideStacks() {
        val stacked = layout.copy(items = listOf(LayoutOps.stack(layout, "w", HomeItem.Builtin(KirieWidget.NOTE, Slot.Home(0, 0, 0), 2, 2, id = "n"))!!.items.first { it is HomeItem.Stack }))
        val back = Backup.parse(Backup.build(JSONObject(), stacked, emptyMap(), mapOf("n" to "Buy milk")).toString())!!
        assertEquals(mapOf("n" to "Buy milk"), back.notes)
        assertTrue(back.layout.appWidgets.single().isPending)
        assertEquals(listOf("n", "w"), (back.layout.items.single() as HomeItem.Stack).widgets.map { it.id })
    }

    @Test fun readsVersionOneBackups() {
        val v1 = """{"kirie_backup": 1, "settings": {}, "layout": {"items": [{"t": "app", "app": "pkg.a/.Main#0", "c": "dock", "i": 0}]}}"""
        val back = Backup.parse(v1)!!
        assertEquals(listOf(Slot.Dock(0)), back.layout.items.map { it.slot })
    }

    @Test fun rejectsOtherFiles() {
        assertNull(Backup.parse("not json"))
        assertNull(Backup.parse("{}"))
    }

    @Test fun saysWhenABackupIsFromANewerKirie() {
        val problem = assertThrows(BackupProblem::class.java) { Backup.parse("""{"kirie_backup": 99, "settings": {}}""") }
        assertTrue("newer Kirie" in problem.message)
    }

    @Test fun rejectsABackupWithoutAHomeScreen() {
        assertNull(Backup.parse("""{"kirie_backup": 2, "settings": {}}"""))
    }

    @Test fun dropsItemsOnPagesNoHomeScreenHas() {
        val bad = layout.copy(
            items = layout.items + listOf(
                HomeItem.App("pkg.b/.Main#0", Slot.Home(2_000_000_000, 0, 0), id = "far"),
                HomeItem.App("pkg.c/.Main#0", Slot.Home(-1, 0, 0), id = "before"),
            ),
        )
        val back = Backup.parse(Backup.build(JSONObject(), bad, emptyMap()).toString())!!
        assertEquals(listOf("a", "w", "c"), back.layout.items.map { it.id })
    }

    @Test fun knowsWhenAShortcutHasASecondTile() {
        val one = HomeItem.Shortcut("pkg.s", "chat", 0L, "Chat", Slot.Home(0, 0, 0), id = "one")
        val two = one.copy(slot = Slot.Home(0, 1, 0), id = "two")
        assertTrue(HomeLayout(listOf(one, two)).stillHasShortcut(one))
        assertFalse(HomeLayout(listOf(one, two.copy(userSerial = 10L))).stillHasShortcut(one))
        assertFalse(HomeLayout(listOf(one)).stillHasShortcut(one))
    }
}
