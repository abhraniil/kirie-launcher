package dev.kirie.launcher.data

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SavedScreensTest {
    @Test
    fun `a full list keeps what it has and says no`() {
        val context = RuntimeEnvironment.getApplication()
        for (i in 1..SavedScreens.MOST) assertTrue(SavedScreens.add(context, HomeLayout(), now = i.toLong()))
        assertFalse(SavedScreens.add(context, HomeLayout(), now = 100L))
        assertEquals((1..SavedScreens.MOST).map { it.toLong() }, SavedScreens.list(context).map { it.id })
    }
}
