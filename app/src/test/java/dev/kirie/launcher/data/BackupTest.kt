package dev.kirie.launcher.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun roundTripKeepsEverythingButWidgets() {
        val settings = JSONObject().put("grid_columns", JSONObject().put("i", 5))
        val overrides = mapOf("pkg.a/.Main#0" to AppOverride(label = "Mail"))
        val text = Backup.build(settings, layout, overrides).toString()
        val back = Backup.parse(text)!!
        assertEquals(5, back.settings.getJSONObject("grid_columns").getInt("i"))
        assertEquals(overrides, back.overrides)
        assertEquals(listOf("a", "c"), back.layout.items.map { it.id })
        assertTrue(back.layout.items.none { it is HomeItem.Widget })
    }

    @Test fun rejectsOtherFiles() {
        assertNull(Backup.parse("not json"))
        assertNull(Backup.parse("{}"))
        assertNull(Backup.parse("""{"kirie_backup": 99, "settings": {}}"""))
    }
}
