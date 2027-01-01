package dev.kirie.launcher.data

import org.json.JSONArray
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

    @Test fun rejectsItemsOnPagesNoHomeScreenHas() {
        val bad = layout.copy(
            items = layout.items + listOf(
                HomeItem.App("pkg.b/.Main#0", Slot.Home(2_000_000_000, 0, 0), id = "far"),
                HomeItem.App("pkg.c/.Main#0", Slot.Home(-1, 0, 0), id = "before"),
            ),
        )
        assertThrows(BackupProblem::class.java) { Backup.parse(Backup.build(JSONObject(), bad, emptyMap()).toString()) }
    }

    @Test fun acceptsAnExplicitlyEmptyScreenButRejectsAMissingItemsArray() {
        val backup = Backup.build(JSONObject(), HomeLayout(), emptyMap())
        assertTrue(Backup.parse(backup.toString())!!.layout.items.isEmpty())
        backup.getJSONObject("layout").remove("items")
        assertThrows(BackupProblem::class.java) { Backup.parse(backup.toString()) }
    }

    @Test fun rejectsDuplicateIdsAndOverlappingSlots() {
        val original = layout.items.first() as HomeItem.App
        listOf(original.copy(slot = Slot.Home(0, 1, 0)), original.copy(id = "different")).forEach { copy ->
            val backup = Backup.build(JSONObject(), layout.copy(items = layout.items + copy), emptyMap())
            assertThrows(BackupProblem::class.java) { Backup.parse(backup.toString()) }
        }
    }

    @Test fun leavesOutWidgetsFromANewerKirie() {
        fun builtin(id: String, kind: String, x: Int) = JSONObject()
            .put("t", "builtin").put("id", id).put("kind", kind).put("sx", 1).put("sy", 1)
            .put("c", "home").put("p", 0).put("x", x).put("y", 0)
        fun stack(id: String, x: Int, vararg kinds: String) = JSONObject()
            .put("t", "stack").put("id", id).put("sx", 1).put("sy", 1)
            .put("c", "home").put("p", 0).put("x", x).put("y", 0)
            .put("widgets", JSONArray(kinds.mapIndexed { i, kind -> builtin("$id-$i", kind, x) }))
        val note = KirieWidget.NOTE.name
        val backup = Backup.build(JSONObject(), HomeLayout(), emptyMap())
        backup.getJSONObject("layout").put(
            "items",
            JSONArray(
                listOf(
                    builtin("known", note, 0),
                    builtin("new", "FROM_THE_FUTURE", 1),
                    stack("mixed", 2, note, "FROM_THE_FUTURE"),
                    stack("allNew", 3, "FROM_THE_FUTURE", "ALSO_NEW"),
                ),
            ),
        )
        // The stack with one known widget left turns into that widget.
        assertEquals(listOf("known", "mixed-0"), Backup.parse(backup.toString())!!.layout.items.map { it.id })
    }

    @Test fun widgetPhotoNamesAreIndependentOfPathSyntax() {
        val name = WidgetPhotos.photoName("an identifier with punctuation / and spaces")
        assertTrue(name.matches(Regex("[0-9a-f]{64}[.]jpg")))
        assertFalse(name == WidgetPhotos.photoName("another photo"))
    }

    @Test fun placementStopsAtTheLastHomePage() {
        val live = setOf("pkg.a/.Main#0")
        val full = HomeLayout(List(LayoutCodec.MAX_PAGES) { page ->
            HomeItem.App(live.single(), Slot.Home(page, 0, 0))
        })
        assertNull(LayoutOps.firstFreeHomeSlot(full, 1, 1, live))
    }

    @Test fun knowsWhenAShortcutHasASecondTile() {
        val one = HomeItem.Shortcut("pkg.s", "chat", 0L, "Chat", Slot.Home(0, 0, 0), id = "one")
        val two = one.copy(slot = Slot.Home(0, 1, 0), id = "two")
        assertTrue(HomeLayout(listOf(one, two)).stillHasShortcut(one))
        assertFalse(HomeLayout(listOf(one, two.copy(userSerial = 10L))).stillHasShortcut(one))
        assertFalse(HomeLayout(listOf(one)).stillHasShortcut(one))
    }

    @Test fun overlappingItemsRestoreWithoutTheLaterOne() {
        // An icon of a disabled app stays in the layout unseen, and a new one can land on its cell.
        val overlapping = layout.copy(items = layout.items + HomeItem.App("pkg.b/.Main#0", Slot.Home(0, 0, 0), id = "b"))
        val back = Backup.parse(Backup.build(JSONObject(), overlapping, emptyMap()).toString())!!
        assertEquals(listOf("a", "w", "c"), back.layout.items.map { it.id })
    }
}
