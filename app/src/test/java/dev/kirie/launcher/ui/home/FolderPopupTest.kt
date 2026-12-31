package dev.kirie.launcher.ui.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.testApp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An open folder: opening its apps, renaming it, adding to it and closing it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class FolderPopupTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val apps = listOf(testApp("Banjo"), testApp("Cactus"))
    private val folder = HomeItem.Folder("Toys", apps.map { it.key }, Slot.Home(0, 0, 0))
    private val done = mutableListOf<String>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = Brand)) {
            KirieTheme {
                FolderPopup(
                    folder = folder,
                    apps = apps,
                    settings = LauncherSettings(),
                    drag = DragController(),
                    onOpenApp = { app, _ -> done += "open ${app.label}" },
                    menuFor = { emptyList() },
                    onRename = { done += "rename $it" },
                    onDragStarted = {},
                    onDismiss = { done += "close" },
                    onAddApps = { done += "add" },
                )
            }
        }
    }

    @Test fun `a tap on an app opens it`() {
        show()
        rule.onNodeWithContentDescription("Cactus").performClick()
        assertEquals(listOf("open Cactus"), done)
    }

    @Test fun `a new name is saved`() {
        show()
        rule.onNodeWithContentDescription("Rename folder").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("Games")
        rule.onNodeWithContentDescription("Save name").performClick()
        rule.waitForIdle()
        assertEquals(listOf("rename Games"), done)
    }

    @Test fun `the plus tile offers more apps`() {
        show()
        rule.onNodeWithText("Add apps").performClick()
        assertEquals(listOf("add"), done)
    }

    @Test fun `a tap beside the card closes it, a tap on the card does not`() {
        show()
        // The count under the name, not the whole card, whose middle is on an icon.
        rule.onNodeWithText("2 apps", useUnmergedTree = true).performClick()
        assertEquals(emptyList<String>(), done)
        rule.onRoot().performTouchInput { click(Offset(width / 2f, 10f)) }
        assertEquals(listOf("close"), done)
    }
}
