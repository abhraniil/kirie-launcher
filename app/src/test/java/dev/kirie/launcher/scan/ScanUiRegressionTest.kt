package dev.kirie.launcher.scan

import dev.kirie.launcher.ui.widgets.BuiltinCard
import dev.kirie.launcher.ui.settings.PillRow
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.FormSheet
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.home.AppSuggestions
import dev.kirie.launcher.ui.home.LocalAppSuggestions
import dev.kirie.launcher.ui.home.SuggestedWidget
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import dev.kirie.launcher.ui.wallpaper.EditorTopBar
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Each of these failed, or would have, before its fix. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi", application = Application::class)
class ScanUiRegressionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    private fun app(label: String) = AppInfo(
        key = "a/a.Main#0",
        label = label,
        component = ComponentName("a", "a.Main"),
        user = Process.myUserHandle(),
        icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).asImageBitmap(),
        isSystemApp = false,
        installedAt = 0,
    )

    @Test
    fun `the suggested apps widget shows a new name straight away`() {
        fun named(label: String) = AppSuggestions(version = listOf("a"), pick = { _, _ -> listOf(app(label)) }, current = listOf(app(label)))
        var suggestions by mutableStateOf(named("Before"))
        rule.setContent {
            KirieTheme {
                CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = Brand), LocalAppSuggestions provides suggestions) {
                    Box(Modifier.size(360.dp, 110.dp)) {
                        SuggestedWidget(HomeItem.Builtin(KirieWidget.SUGGESTED, Slot.Home(0, 0, 0), 4, 1), DragController(), false, emptyList()) {}
                    }
                }
            }
        }
        rule.onNodeWithContentDescription("Before").assertExists()
        suggestions = named("After")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("After").assertExists()
    }

    @Test
    fun `a consent sheet's title fits at 200 percent text`() {
        rule.setContent {
            KirieTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    FormSheet("Kirie's accessibility service", "Agree", {}, side = { TextAction("Not now") {} }) {}
                }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Kirie's accessibility service").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val l = layouts.first()
        assertFalse("title is cut off: ${l.size}, lines ${l.lineCount}, ${l.didOverflowWidth}/${l.didOverflowHeight}", l.hasVisualOverflow)
    }

    @Test
    fun `the buttons over a wallpaper photo keep their words at 200 percent text`() {
        rule.setContent {
            KirieTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    EditorTopBar({}, {}, {})
                }
            }
        }
        listOf("Live wallpapers", "Other photo").forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val l = layouts.first()
            // All on one line it has to be as wide as its words; squeezed it must have wrapped.
            val whole = l.multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue("$label is squeezed: ${l.size.width} of $whole, lines ${l.lineCount}", l.lineCount == 2 || l.size.width >= whole - 1f)
            assertFalse("$label is cut off", l.didOverflowHeight)
        }
    }

    @Test
    fun `a tap on a widget's preview in the gallery adds it`() {
        var added = 0
        rule.setContent {
            KirieTheme {
                BuiltinCard(KirieWidget.AGENDA, 150.dp, Modifier.width(320.dp)) { added++ }
            }
        }
        // Onto the preview's first event, which has a tap of its own on the home screen.
        for (y in 1..9) rule.onRoot().performTouchInput { click(Offset(width / 2f, 182.dp.toPx() * y / 10)) }
        rule.waitForIdle()
        assertEquals(9, added)
    }

    @Test
    fun `settings pills keep their names whole at 200 percent text on a narrow screen`() {
        val names = listOf("Wallpaper", "Screenshot", "Off")
        rule.setContent {
            KirieTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    Box(Modifier.width(296.dp)) { PillRow("Style", names, "Off", { it }, {}, labelled = false) }
                }
            }
        }
        names.forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val l = layouts.first()
            assertTrue("$label is squeezed: ${l.size.width}", l.size.width >= l.multiParagraph.intrinsics.maxIntrinsicWidth - 1f)
        }
    }
}
