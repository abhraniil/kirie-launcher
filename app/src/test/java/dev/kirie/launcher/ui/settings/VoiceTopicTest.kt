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
import dev.kirie.launcher.voice.VoiceLanguageMode
import dev.kirie.launcher.voice.VoicePacks
import dev.kirie.launcher.voice.VoiceSettings
import java.io.File
import dev.kirie.launcher.voice.VoicePackManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        rule.onAllNodesWithText("Download").assertCountEquals(VoiceLanguage.entries.size)
        rule.onNodeWithText("Download on Wi-Fi only").assertExists()
        // Nothing is downloaded yet, so there is nothing to set about listening.
        rule.onAllNodesWithText("Say \"open\" to open an app").assertCountEquals(0)
    }

    @Test fun nothingDownloadsWithoutUltimate() {
        val app = RuntimeEnvironment.getApplication()
        Ultimate.get(app).setForTest(false)
        val packs = VoicePackManager.get(app)
        assertEquals("Offline voice is part of Kirie Ultimate", packs.download(VoiceLanguage.ENGLISH))
        assertEquals("Offline voice is part of Kirie Ultimate", packs.downloadFinder())
        assertFalse(packs.state.value.busy)
    }

    @Test fun anOlderFileWaitsForUpdateToBePressed() {
        val app = RuntimeEnvironment.getApplication()
        val packs = VoicePackManager.get(app)
        val vad = packs.fileOf(VoicePacks.VAD)
        val old = File(vad.parentFile, "en-ru-uk-v0.tzf")
        vad.parentFile?.mkdirs()
        listOf(vad, old).forEach { it.writeText("x") }
        packs.rescan()
        try {
            assertFalse(packs.state.value.has(VoiceLanguage.ENGLISH))
            show(ultimate = true)
            rule.onNodeWithText("Update").assertExists()
            assertFalse(packs.state.value.busy)
        } finally {
            vad.delete()
            old.delete()
            packs.rescan()
        }
    }

    @Test fun choosingBothDownloadsNothingByItself() {
        val app = RuntimeEnvironment.getApplication()
        val packs = VoicePackManager.get(app)
        val files = (VoicePacks.filesFor(VoiceLanguage.entries.toSet())).map { packs.fileOf(it) }
        files.forEach { it.parentFile?.mkdirs(); it.writeText("x") }
        VoiceSettings.get(app).update { it.copy(mode = VoiceLanguageMode.BOTH) }
        packs.rescan()
        try {
            show(ultimate = true)
            // The language finder waits for its own button.
            rule.onNodeWithText("Language finder").assertExists()
            rule.onAllNodesWithText("Download").assertCountEquals(1)
            assertFalse(packs.state.value.busy)
        } finally {
            files.forEach { it.delete() }
            VoiceSettings.get(app).update { it.copy(mode = VoiceLanguageMode.ENGLISH) }
            packs.rescan()
        }
    }
}
