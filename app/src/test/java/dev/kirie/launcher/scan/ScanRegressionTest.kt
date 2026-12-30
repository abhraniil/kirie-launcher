package dev.kirie.launcher.scan

import android.app.Application
import android.net.Uri
import dev.kirie.launcher.data.BackupProblem
import dev.kirie.launcher.data.importer.LayoutFile
import dev.kirie.launcher.data.SettingsRepository
import dev.kirie.launcher.notifications.AppNotifications
import dev.kirie.launcher.notifications.KirieNotificationListener
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.system.WallpaperSetter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertThrows
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Each of these failed before its fix. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScanRegressionTest {
    @Test
    fun `dots are cleared when the listener is destroyed`() {
        val controller = Robolectric.buildService(KirieNotificationListener::class.java).create()
        val service = controller.get()
        service.onNotificationRemoved(null)
        Thread.sleep(500)
        NotificationStore.publish(mapOf("a#0" to AppNotifications(1, "t", "x")))
        controller.destroy()
        Thread.sleep(1000)
        assertEquals(emptyMap<String, AppNotifications>(), NotificationStore.byApp.value)
    }

    @Test
    fun `an imported setting of the wrong type doesn't break reading the settings`() {
        val repo = SettingsRepository(RuntimeEnvironment.getApplication())
        runBlocking {
            repo.importJson(JSONObject("""{"grid_columns":{"s":"x"}}"""))
            repo.settings.first()
        }
    }

    @Test
    fun `an unreadable value in a backup is left out and the rest is kept`() {
        val repo = SettingsRepository(RuntimeEnvironment.getApplication())
        val settings = runBlocking {
            repo.importJson(JSONObject("""{"grid_rows":{"i":"many"},"grid_columns":{"i":6}}"""))
            repo.settings.first()
        }
        assertEquals(6, settings.gridColumns)
    }

    @Test
    fun `a zip that unpacks to far more than a backup holds is refused`() {
        val context = RuntimeEnvironment.getApplication()
        val zip = File(context.cacheDir, "huge.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            val block = ByteArray(1024 * 1024)
            repeat(5) { n ->
                out.putNextEntry(ZipEntry("db$n"))
                out.write("SQLite format 3".toByteArray())
                repeat(60) { out.write(block) }
                out.closeEntry()
            }
        }
        val problem = assertThrows(BackupProblem::class.java) { LayoutFile.read(context, Uri.fromFile(zip)) }
        assertEquals("Backup too big", problem.cause?.message)
    }

    @Test
    fun `the wallpaper stays portrait on a phone held sideways`() {
        RuntimeEnvironment.setQualifiers("w800dp-h360dp-land")
        val size = WallpaperSetter.screenSize(RuntimeEnvironment.getApplication())
        assertTrue("got ${size.x}x${size.y}", size.x < size.y)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
    fun `the wallpaper is made landscape on a landscape tablet`() {
        val size = WallpaperSetter.screenSize(RuntimeEnvironment.getApplication())
        assertTrue("got ${size.x}x${size.y}", size.x > size.y)
    }
}
