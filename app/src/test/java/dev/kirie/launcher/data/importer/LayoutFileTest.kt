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
@Config(application = Application::class)
class LayoutFileTest {
    @get:Rule val folder = TemporaryFolder()
    private val context get() = RuntimeEnvironment.getApplication()

    private fun read(file: File) = LayoutFile.read(context, Uri.fromFile(file))
    private fun other(file: File) = (read(file) as LayoutFile.Other).layout
    private fun problem(file: File) = assertThrows(BackupProblem::class.java) { read(file) }.message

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
