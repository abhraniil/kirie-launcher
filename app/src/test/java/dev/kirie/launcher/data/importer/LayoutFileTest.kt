package dev.kirie.launcher.data.importer

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import dev.kirie.launcher.data.Backup
import dev.kirie.launcher.data.BackupFile
import dev.kirie.launcher.data.BackupProblem
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.Slot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Backups as real files, read the way a picked one is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LayoutFileTest {
    @get:Rule val folder = TemporaryFolder()
    private val context get() = RuntimeEnvironment.getApplication()

    private fun read(file: File) = LayoutFile.read(context, Uri.fromFile(file))
    private fun other(file: File) = (read(file) as LayoutFile.Other).layout
    private fun problem(file: File) = assertThrows(BackupProblem::class.java) { read(file) }.message

    @Test fun interruptedRestoreLeavesTheOldHomeAndCanBeRetried() = kotlinx.coroutines.runBlocking {
        val repository = dev.kirie.launcher.data.LayoutRepository(context)
        val original = dev.kirie.launcher.data.HomeLayout(initialized = true, pages = 2)
        val replacement = original.copy(pages = 3)
        repository.replace({ original })
        repository.stageRestore("saved plan")
        try {
            repository.replace({ throw java.io.IOException("commit failed") }, completesRestore = true)
            org.junit.Assert.fail("Expected a failed replacement")
        } catch (_: java.io.IOException) {
            org.junit.Assert.assertEquals(original, repository.current())
            org.junit.Assert.assertEquals("saved plan", repository.pendingRestore())
        }
        org.junit.Assert.assertEquals(original, repository.replace({ replacement }, completesRestore = true))
        org.junit.Assert.assertEquals(replacement, repository.current())
        org.junit.Assert.assertNull(repository.pendingRestore())
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): File = folder.newFile().also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, bytes) -> zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() }
        }
    }

    private fun SQLiteDatabase.fill(icons: Int = 1, iconBytes: Int = 10) {
        execSQL("CREATE TABLE favorites (_id INTEGER PRIMARY KEY, title TEXT, intent TEXT, container INTEGER, screen INTEGER, cellX REAL, cellY REAL, spanX REAL, spanY REAL, itemType INTEGER, appWidgetProvider TEXT, icon BLOB)")
        repeat(icons) { i ->
            execSQL(
                "INSERT INTO favorites VALUES (?, 'App', '#Intent;component=com.app$i/.Main;end', -100, 0, ?, 0, 1, 1, 0, NULL, ?)",
                arrayOf<Any>(i + 1, i, ByteArray(iconBytes)),
            )
        }
    }

    private fun database(icons: Int = 1, iconBytes: Int = 10): ByteArray {
        val file = File(folder.newFolder(), "x.db")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { it.fill(icons, iconBytes) }
        return file.readBytes()
    }

    private val novaXml = """<map><string name="desktop_grid">6x5</string></map>""".toByteArray()

    @Test fun `a Nova backup is read with its grid`() {
        val layout = other(zip("nova.xml" to novaXml, "nova.db" to database(icons = 2)))
        assertEquals("Nova Launcher", layout.source)
        assertEquals(5 to 6, layout.columns to layout.rows)
        assertEquals(listOf("com.app0", "com.app1"), layout.items.map { (it as ForeignItem.App).packageName })
    }

    /** Made up, in the shape of the file Nova writes. */
    private val novaJson = """
        {"kind":"home","version":1,"columns":9,"rows":12,"subgrid":true,"pageCount":3,"defaultPage":1,"dockEnabled":true,"dockColumns":7,"dockPages":1,"items":[
          ${listOf(0, 16, 4, 6, 8, 11).joinToString(",") { x ->
        """{"placement":{"kind":"desktop","page":0,"x":$x,"y":19},"content":{"kind":"app","app":{"component":"com.app$x/com.app$x.Main","profile":"personal"}}}"""
    }},
          {"placement":{"kind":"dock","page":0,"column":0},"content":{"kind":"app","app":{"component":"com.phone/com.phone.Main","profile":"personal"}}},
          {"placement":{"kind":"dock","page":0,"column":6},"content":{"kind":"folder","title":"Games","apps":[{"component":"com.chess/.Main","profile":"personal"},{"component":"com.cards/.Main","profile":"personal"}]}}
        ]}
    """.trimIndent()

    @Test fun `Nova's JSON layout is read and fitted to Kirie's largest grid`() {
        val file = folder.newFile().apply { writeText(novaJson) }
        val packages = listOf(0, 4, 6, 8, 11, 16).map { "com.app$it" } + listOf("com.phone", "com.chess", "com.cards")
        val matcher = AppMatcher(packages.map { "$it/$it.Main#0" }, mainSerial = 0)
        val r = ForeignLayouts.convert(other(file), matcher, { true }, 4, 5, 5)
        assertEquals("Nova Launcher", r.source)
        assertEquals(listOf(7, 8, 7), listOf(r.columns, r.rows, r.dockSlots))
        assertEquals(0, r.missing)
        // Six apps side by side near the bottom stay side by side, in the same order.
        val row = r.layout.items.filterIsInstance<HomeItem.App>().filter { it.slot is Slot.Home }.sortedBy { (it.slot as Slot.Home).x }
        assertEquals(listOf(0, 4, 6, 8, 11, 16).map { "com.app$it/com.app$it.Main#0" }, row.map { it.appKey })
        assertEquals(listOf(0, 2, 3, 4, 5, 6).map { Slot.Home(0, it, 6) }, row.map { it.slot })
        val folder = r.layout.items.filterIsInstance<HomeItem.Folder>().single()
        assertEquals("Games" to Slot.Dock(6), folder.name to folder.slot)
        assertEquals(2, folder.appKeys.size)
    }

    @Test fun `file names inside the zip don't matter`() {
        val layout = other(zip("data/prefs" to novaXml, "data/home_screen" to database()))
        assertEquals("Nova Launcher", layout.source)
        assertEquals(1, layout.items.size)
    }

    @Test fun `a database without a home screen doesn't hide the one that has it`() {
        val icons = File(folder.newFolder(), "i.db").also { f -> SQLiteDatabase.openOrCreateDatabase(f, null).use { it.execSQL("CREATE TABLE icons (a)") } }
        assertEquals(1, other(zip("app_icons.db" to icons.readBytes(), "launcher_4_by_5.db" to database())).items.size)
    }

    @Test fun `icons still in the write-ahead log are read`() {
        val file = File(folder.newFolder(), "launcher.db")
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.enableWriteAheadLogging()
        db.fill(icons = 3)
        // Copied while the launcher is still running, as its own backup does.
        val log = File(file.path + "-wal")
        assertTrue(log.length() > 0)
        val zip = zip("launcher.db-wal" to log.readBytes(), "launcher.db" to file.readBytes())
        db.close()
        assertEquals(3, other(zip).items.size)
    }

    @Test fun `large icon pictures don't stop the import`() {
        assertEquals(2, other(zip("nova.db" to database(icons = 2, iconBytes = 3_000_000))).items.size)
    }

    @Test fun `what is wrong with a file is said`() {
        assertTrue("isn't a backup" in problem(folder.newFile().apply { writeText("hello") }))
        assertTrue("isn't a backup" in problem(zip("photo.txt" to "hello".toByteArray())))
        assertTrue("no home screen icons" in problem(zip("nova.db" to database(icons = 0))))
        val whole = zip("nova.db" to database(icons = 5)).readBytes()
        assertTrue("damaged" in problem(folder.newFile().apply { writeBytes(whole.copyOf(whole.size / 2)) }))
        assertTrue("couldn't open" in problem(folder.newFile()))
        assertTrue("couldn't open" in problem(File(folder.root, "gone")))
    }

    @Test fun `a saved Kirie backup comes back, also over a longer file`() {
        val layout = HomeLayout(listOf(HomeItem.App("pkg.a/.Main#0", Slot.Home(0, 1, 2), id = "a")), initialized = true)
        val text = Backup.build(JSONObject(), layout, emptyMap()).toString(2)
        val file = folder.newFile().apply { writeText("x".repeat(text.length * 2)) }
        assertEquals(BackupFile.Saved.PICKED, BackupFile.save(context, Uri.fromFile(file), "b.json", text))
        assertEquals(layout.items, (read(file) as LayoutFile.Kirie).contents.layout.items)
        // The same with the invisible mark some editors put in front.
        file.writeText("\uFEFF$text")
        assertEquals(layout.items, (read(file) as LayoutFile.Kirie).contents.layout.items)
    }
}
