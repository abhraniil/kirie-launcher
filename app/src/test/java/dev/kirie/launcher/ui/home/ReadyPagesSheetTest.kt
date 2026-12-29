package dev.kirie.launcher.ui.home

import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ReadyApp
import dev.kirie.launcher.data.ReadyPage
import dev.kirie.launcher.data.ReadyPages
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sheet of ready-made pages: choosing and adding, and pictures of it on several screens (in build/pictures). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class ReadyPagesSheetTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var settings by mutableStateOf(LauncherSettings())
    private var selected by mutableStateOf(ReadyPage.OFFICE)
    private val done = mutableListOf<String>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    private val packages = ReadyPage.entries.flatMap { it.packages }.distinct() + (1..6).map { "game.number$it" }
    private val apps = packages.mapIndexed { i, pkg ->
        val icon = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = ColorUtils.HSLToColor(floatArrayOf(i * 47f % 360, 0.65f, 0.55f))
        android.graphics.Canvas(icon).drawCircle(48f, 48f, 46f, paint)
        val name = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        AppInfo(pkg, name, ComponentName(pkg, "Main"), Process.myUserHandle(), icon.asImageBitmap(), false, 0L)
    }
    private val byKey = apps.associateBy { it.key }

    private fun pictures(): List<ReadyPicture> {
        val usable = apps.map { ReadyApp(it.key, it.packageName, if (it.packageName.startsWith("game")) ApplicationInfo.CATEGORY_GAME else -1) }
        return ReadyPage.entries.map { ReadyPicture(it, ReadyPages.build(it, usable, settings.gridColumns, settings.gridRows)) }
    }

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = Brand), LocalAppsByPackage provides byKey) {
            KirieTheme(settings.accent) {
                Box(Modifier.fillMaxSize().background(Color(0xFF4A5568))) {
                    val pictures = pictures()
                    // Where the "+" card is in edit mode, more or less.
                    Box(Modifier.padding(start = 40.dp, end = 40.dp, top = 60.dp).fillMaxWidth().fillMaxHeight(0.7f)) {
                        PlusPage({}) { ReadyPageFace(pictures.first { it.page == selected }, settings, byKey) }
                    }
                    ReadyPagesSheet(settings, pictures, byKey, selected, { selected = it }, { done += it.name }, { done += "empty" }, { done += "close" })
                }
            }
        }
    }

    private fun picture(name: String) = rule.onRoot().captureRoboImage("build/pictures/ready-pages/$name.png")

    @Test fun `a tap chooses a page and the button adds it`() {
        show()
        rule.onNodeWithContentDescription("Office", substring = true).assertIsSelected()
        rule.onNodeWithContentDescription("Gaming", substring = true).performClick()
        assertEquals(emptyList<String>(), done)
        rule.onNode(hasText("Add Gaming") and hasClickAction()).performClick()
        rule.onNode(hasText("Empty page") and hasClickAction()).performClick()
        assertEquals(listOf("GAMING", "empty"), done)
    }

    @Test fun phone() { show(); picture("phone") }

    @Test fun phoneBlack() { settings = settings.copy(settingsTheme = SettingsTheme.BLACK); selected = ReadyPage.TRAVEL; show(); picture("phone-black") }

    @Test @Config(qualifiers = "w360dp-h592dp-hdpi") fun smallPhone() {
        show()
        rule.onNode(hasText("Add Office") and hasClickAction()).assertIsDisplayed()
        picture("small-phone")
    }

    @Test fun largeText() { RuntimeEnvironment.setFontScale(1.3f); show(); picture("large-text") }

    @Test @Config(qualifiers = "w1280dp-h752dp-mdpi") fun tablet() { show(); picture("tablet") }

    @Test fun wideGrid() { settings = settings.copy(gridColumns = 5, gridRows = 6); selected = ReadyPage.GAMING; show(); picture("wide-grid") }

    /** Each page at the size it has on a phone. */
    @Test fun wholePages() {
        var page by mutableStateOf(ReadyPage.OFFICE)
        rule.setContent {
            CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = Brand), LocalAppsByPackage provides byKey) {
                KirieTheme(settings.accent) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF4A5568)).padding(horizontal = 12.dp, vertical = 80.dp)) {
                        ReadyPageFace(pictures().first { it.page == page }, settings, byKey)
                    }
                }
            }
        }
        ReadyPage.entries.forEach {
            rule.runOnIdle { page = it }
            rule.waitForIdle()
            rule.onRoot().captureRoboImage("build/pictures/ready-pages-whole/${it.ordinal}-${it.name.lowercase()}.png")
        }
    }
}
