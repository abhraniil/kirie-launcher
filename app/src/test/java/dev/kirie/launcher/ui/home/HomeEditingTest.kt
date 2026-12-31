package dev.kirie.launcher.ui.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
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

/** The home screen and its edit mode: what each touch asks the launcher to do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class HomeEditingTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val banjo = testApp("Banjo")
    private val cactus = testApp("Cactus")
    private val apps = listOf(banjo, cactus).associateBy { it.key }
    private val done = mutableListOf<String>()

    /** An icon on page 0 with a gap before it; page 1 has what a test puts there. */
    private val icon = HomeItem.App(banjo.key, Slot.Home(0, 2, 2), id = "banjo")

    @Before fun start() = useFont(AppFont.FIGTREE)

    private fun show(
        items: List<HomeItem> = listOf(icon),
        settings: LauncherSettings = LauncherSettings(homeSearchBar = false),
        editMode: Boolean = false,
        pages: Int = 2,
        page: Int = 0,
    ) = rule.setContent {
        val map = remember { PageMap(pages, false, 0, plusPage = editMode) }
        CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = Brand)) {
            KirieTheme {
                HomeScreen(
                    items = items,
                    appsByKey = apps,
                    settings = settings,
                    pagerState = rememberPagerState(initialPage = page) { map.pagerCount },
                    pageMap = map,
                    loopWindow = remember { LoopWindow(page) },
                    drag = DragController(),
                    showEmptyHint = false,
                    callbacks = HomeCallbacks(
                        openApp = { app, _ -> done += "open ${app.label}" },
                        openFolder = { folder, _ -> done += "open folder ${folder.name}" },
                        menuFor = { item, _ -> listOf(IconMenuAction("Remove") { done += "remove ${item.id}" }) },
                        openClock = {},
                    ),
                    editMode = editMode,
                    homeEdit = HomeEdit(
                        enter = { done += "edit" },
                        exit = { done += "exit $it" },
                        addPage = { done += "add page" },
                        setHomePage = { done += "home $it" },
                        removePage = { done += "remove page $it" },
                        movePage = { from, to -> done += "move $from to $to" },
                        tidyPage = { done += "tidy $it" },
                    ),
                    homePage = 0,
                    onGridBounds = {},
                    onDockBounds = {},
                    onGesture = {},
                    onDoubleTap = {},
                    onSearch = {},
                )
            }
        }
    }

    private fun button(description: String) = rule.onNodeWithContentDescription(description)

    @Test fun `a tap on an icon opens the app`() {
        show()
        button("Banjo").performClick()
        assertEquals(listOf("open Banjo"), done)
    }

    @Test fun `a tap on a folder opens it`() {
        show(items = listOf(HomeItem.Folder("Toys", listOf(banjo.key, cactus.key), Slot.Home(0, 0, 0))))
        button("Folder Toys, 2 apps").performClick()
        assertEquals(listOf("open folder Toys"), done)
    }

    @Test fun `an icon's menu acts on that icon`() {
        show()
        button("Banjo").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.onNode(hasText("Remove") and hasClickAction()).performClick()
        assertEquals(listOf("remove banjo"), done)
    }

    @Test fun `holding an empty place starts edit mode`() {
        show()
        rule.onRoot().performTouchInput { longClick(Offset(width * 0.15f, height * 0.1f)) }
        assertEquals(listOf("edit"), done)
    }

    @Test fun `only an empty page can be removed`() {
        show(editMode = true, page = 1)
        // Both pages are composed; page 0 holds an icon, so the one button is page 1's.
        button("Remove page").performClick()
        assertEquals(listOf("remove page 1"), done)
    }

    @Test fun `a page with something on it has no remove button`() {
        show(editMode = true, pages = 1)
        button("Remove page").assertDoesNotExist()
    }

    @Test fun `the arrow moves the page one place on`() {
        show(editMode = true)
        button("Move page earlier").assertDoesNotExist()
        button("Move page later").performClick()
        assertEquals(listOf("move 0 to 1"), done)
    }

    @Test fun `a page with gaps offers to line up its icons`() {
        show(editMode = true)
        button("Line up the icons").performClick()
        assertEquals(listOf("tidy 0"), done)
    }

    @Test fun `a locked layout cannot be rearranged`() {
        show(editMode = true, settings = LauncherSettings(homeSearchBar = false, lockLayout = true))
        button("Move page later").assertDoesNotExist()
        button("Line up the icons").assertDoesNotExist()
    }
}
