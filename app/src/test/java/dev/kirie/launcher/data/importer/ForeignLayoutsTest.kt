package dev.kirie.launcher.data.importer

import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForeignLayoutsTest {
    private val matcher = AppMatcher(
        listOf(
            "com.whatsapp/com.whatsapp.Main#0",
            "com.android.chrome/com.google.android.apps.chrome.Main#0",
            "com.spotify.music/com.spotify.music.MainActivity#0",
            "com.spotify.music/com.spotify.music.MainActivity#10",
            "org.telegram.messenger/org.telegram.ui.LaunchActivity#0",
        ),
        mainSerial = 0,
    )

    @Test fun matcherLoosensStepByStep() {
        assertEquals("com.whatsapp/com.whatsapp.Main#0", matcher.match("com.whatsapp", "com.whatsapp.Main"))
        // Relative class names, as some backups write them.
        assertEquals("com.whatsapp/com.whatsapp.Main#0", matcher.match("com.whatsapp", ".Main"))
        // An activity renamed in an update: fall back to the app.
        assertEquals("org.telegram.messenger/org.telegram.ui.LaunchActivity#0", matcher.match("org.telegram.messenger", "org.telegram.Old"))
        // The work profile copy, when asked for; the personal one when that profile isn't here.
        assertEquals("com.spotify.music/com.spotify.music.MainActivity#10", matcher.match("com.spotify.music", "com.spotify.music.MainActivity", 10))
        assertEquals("com.spotify.music/com.spotify.music.MainActivity#0", matcher.match("com.spotify.music", "com.spotify.music.MainActivity", 99))
        assertNull(matcher.match("com.not.installed", null))
        assertEquals("com.whatsapp/com.whatsapp.Main#0", matcher.matchKey("com.whatsapp/.Main#7"))
    }

    @Test fun convertsPagesFoldersDockAndWidgets() {
        val foreign = ForeignLayout(
            source = "Nova Launcher",
            items = listOf(
                ForeignItem.App("com.whatsapp", "com.whatsapp.Main", Slot.Home(0, 0, 0)),
                ForeignItem.App("com.not.installed", null, Slot.Home(0, 1, 0)),
                ForeignItem.Folder(
                    "Music",
                    listOf(
                        ForeignItem.App("com.spotify.music", null, Slot.Home(1, 0, 0)),
                        ForeignItem.App("org.telegram.messenger", null, Slot.Home(1, 0, 0)),
                    ),
                    Slot.Home(1, 2, 3),
                ),
                // A folder left with one app here turns into that app.
                ForeignItem.Folder("Solo", listOf(ForeignItem.App("com.whatsapp", null, Slot.Home(1, 0, 0)), ForeignItem.App("gone", null, Slot.Home(1, 0, 0))), Slot.Home(1, 0, 0)),
                ForeignItem.Widget("com.spotify.music/.Widget", Slot.Home(0, 0, 2), 4, 2),
                ForeignItem.Widget("com.gone/.Widget", Slot.Home(0, 0, 4), 4, 1),
                ForeignItem.App("com.android.chrome", null, Slot.Dock(0)),
                ForeignItem.Shortcut("com.whatsapp", "chat-ana", "Ana", Slot.Home(0, 3, 0)),
            ),
            columns = 5,
            rows = 6,
            dockSlots = 5,
        )
        val r = ForeignLayouts.convert(foreign, matcher, widgetInstalled = { it.startsWith("com.spotify") }, 4, 5, 4)
        assertEquals(5, r.columns)
        assertEquals(6, r.rows)
        assertEquals(5, r.dockSlots)
        assertEquals(1, r.folders)
        assertEquals(1, r.widgets)
        assertEquals(1, r.shortcuts)
        // com.not.installed and the "gone" app in the Solo folder.
        assertEquals(2, r.missing)
        assertEquals(2, r.layout.usedPageCount)

        val items = r.layout.items
        val folder = items.filterIsInstance<HomeItem.Folder>().single()
        assertEquals("Music", folder.name)
        assertEquals(Slot.Home(1, 2, 3), folder.slot)
        assertEquals(2, folder.appKeys.size)
        val solo = items.filterIsInstance<HomeItem.App>().first { it.slot == Slot.Home(1, 0, 0) }
        assertEquals("com.whatsapp/com.whatsapp.Main#0", solo.appKey)
        val widget = items.filterIsInstance<HomeItem.Widget>().single()
        assertTrue(widget.isPending)
        assertEquals(Slot.Home(0, 0, 2), widget.slot)
        assertEquals(4 to 2, widget.spanX to widget.spanY)
        assertEquals(Slot.Dock(0), items.single { it is HomeItem.App && it.appKey.startsWith("com.android.chrome") }.slot)
    }

    @Test fun gridFallsBackToWhatTheItemsUseAndStaysInKiriesRange() {
        val foreign = ForeignLayout(
            "Lawnchair",
            listOf(
                ForeignItem.App("com.whatsapp", null, Slot.Home(0, 4, 5)),
                ForeignItem.Widget("com.spotify.music/.Big", Slot.Home(0, 0, 0), 12, 3),
            ),
        )
        val r = ForeignLayouts.convert(foreign, matcher, { true }, 4, 5, 4)
        assertEquals(7, r.columns) // 12 columns wanted; Kirie tops out at 7.
        assertEquals(6, r.rows)
        assertEquals(4, r.dockSlots) // No dock in the backup: keep Kirie's.
        // A sparse backup with no grid of its own keeps Kirie's bigger grid.
        val sparse = ForeignLayouts.convert(ForeignLayout("Lawnchair", listOf(ForeignItem.App("com.whatsapp", null, Slot.Home(0, 0, 0)))), matcher, { true }, 5, 6, 4)
        assertEquals(5 to 6, sparse.columns to sparse.rows)
        // Same for the dock: three docked apps don't shrink a five-spot dock.
        val docked = ForeignLayout("Lawnchair", (0..2).map { ForeignItem.App("com.whatsapp", null, Slot.Dock(it)) })
        assertEquals(5, ForeignLayouts.convert(docked, matcher, { true }, 4, 5, 5).dockSlots)
        val widget = r.layout.items.filterIsInstance<HomeItem.Widget>().single()
        assertEquals(7, widget.spanX)
    }

    @Test fun collisionsMoveToTheNextFreeSpot() {
        val a = HomeItem.App("a/.A#0", Slot.Home(0, 0, 0))
        val b = HomeItem.App("b/.B#0", Slot.Home(0, 0, 0))
        val c = HomeItem.App("c/.C#0", Slot.Home(0, 9, 9)) // Off the grid.
        val d = HomeItem.App("d/.D#0", Slot.Dock(8)) // Past the dock's end.
        val layout = ForeignLayouts.place(listOf(a, b, c, d), columns = 4, rows = 5, dockSlots = 4)
        val slots = layout.items.associate { (it as HomeItem.App).appKey to it.slot }
        assertEquals(Slot.Home(0, 0, 0), slots["a/.A#0"])
        assertEquals(Slot.Home(0, 1, 0), slots["b/.B#0"])
        assertEquals(Slot.Home(0, 2, 0), slots["c/.C#0"])
        assertEquals(Slot.Dock(0), slots["d/.D#0"])
        assertEquals(layout.items.size, layout.items.map { it.slot }.toSet().size)
    }

    @Test fun roundingOnePastTheEdgeIsPulledBackIn() {
        // Nova's (4.4, 5.6) on a 5 × 6 grid rounds to (4, 6): one row too far.
        val calendar = HomeItem.App("cal/.C#0", Slot.Home(0, 4, 6))
        val layout = ForeignLayouts.place(listOf(calendar), columns = 5, rows = 6, dockSlots = 5)
        assertEquals(Slot.Home(0, 4, 5), layout.items.single().slot)
    }

    @Test fun pageIdsBecomeOrderedPages() {
        assertEquals(mapOf(0L to 0, 3L to 1, 7L to 2), ForeignLayouts.pageIndex(listOf(7L, 0L, 3L, 3L)))
    }

    @Test fun readsNovaSettings() {
        val xml = """
            <map>
              <string name="desktop_grid">6x5</string>
              <int name="dock_grid_cols" value="5" />
              <string name="theme_icon_pack">GO:Whicons:com.whicons.iconpack</string>
            </map>
        """.trimIndent()
        val c = NovaConfig.parse(xml)
        assertEquals(5, c.columns)
        assertEquals(6, c.rows)
        assertEquals(5, c.dockColumns)
        assertEquals("com.whicons.iconpack", c.iconPack)
    }

    @Test fun summaryNamesWhatWasFound() {
        val foreign = ForeignLayout("Nova Launcher", listOf(ForeignItem.App("com.whatsapp", null, Slot.Home(0, 0, 0)), ForeignItem.App("gone", null, Slot.Home(0, 1, 0))), 5, 5, 5)
        val text = ImportSummary.describe(ForeignLayouts.convert(foreign, matcher, { true }, 4, 5, 4))
        assertTrue(text, text.startsWith("Found 1 page and 1 app. Kirie's grid becomes 5 × 5 with 5 dock spots. 1 app isn't installed"))
    }
}
