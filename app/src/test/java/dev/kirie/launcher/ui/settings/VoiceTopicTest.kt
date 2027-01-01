package dev.kirie.launcher.ui.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import dev.kirie.launcher.billing.Ultimate
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.useFont
import dev.kirie.launcher.voice.VoiceLanguage
import dev.kirie.launcher.voice.VoicePackManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Offline voice is Kirie Ultimate: without it, nothing of it can be set or downloaded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class VoiceTopicTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    @After fun end() = Ultimate.forgetForTest()

    private fun show(ultimate: Boolean) = rule.setContent {
        KirieSettingsTheme { Column { VoiceTopic(SettingsActions(ultimate = ultimate)) } }
    }

    @Test fun withoutUltimateOnlyTheWayToIt() {
        show(ultimate = false)
        rule.onNodeWithText("Part of Kirie Ultimate").assertExists()
        rule.onAllNodesWithText("English").assertCountEquals(0)
        rule.onAllNodesWithText("Download on Wi-Fi only").assertCountEquals(0)
    }

    @Test fun withUltimateTheLanguagesToDownload() {
        show(ultimate = true)
        rule.onNodeWithText("English").assertExists()
        rule.onAllNodesWithText("Tap to download").assertCountEquals(VoiceLanguage.entries.size)
        rule.onNodeWithText("Download on Wi-Fi only").assertExists()
        // Nothing is downloaded yet, so there is nothing to set about listening.
        rule.onAllNodesWithText("Say \"open\" to open an app").assertCountEquals(0)
    }

    @Test fun nothingDownloadsWithoutUltimate() {
        val app = RuntimeEnvironment.getApplication()
        Ultimate.get(app).setForTest(false)
        val packs = VoicePackManager.get(app)
        assertEquals("Offline voice is part of Kirie Ultimate", packs.download(setOf(VoiceLanguage.ENGLISH)))
        assertTrue(packs.state.value.downloading.isEmpty())
    }
}
