package dev.kirie.launcher.scan

import android.app.Application
import dev.kirie.launcher.data.SettingsRepository
import dev.kirie.launcher.notifications.AppNotifications
import dev.kirie.launcher.notifications.KirieNotificationListener
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.system.WallpaperSetter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Each test says what should happen; a failure shows the suspected bug is real. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScanProofTest {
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
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
    fun `the wallpaper is made landscape on a landscape tablet`() {
        val size = WallpaperSetter.screenSize(RuntimeEnvironment.getApplication())
        assertTrue("got ${size.x}x${size.y}", size.x > size.y)
    }
}
