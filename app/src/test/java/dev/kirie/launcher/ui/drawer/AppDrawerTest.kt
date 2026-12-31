package dev.kirie.launcher.ui.drawer

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.testApp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The app drawer used the way a person uses it: listing, search, tabs and folders. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class AppDrawerTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val banjo = testApp("Banjo")
    private val cactus = testApp("Cactus")
    private val dolphin = testApp("Dolphin")
    private val walrus = testApp("Walrus")
    private val apps = listOf(banjo, cactus, dolphin, walrus)

    private var settings by mutableStateOf(LauncherSettings())
    private var query by mutableStateOf("")
    private val opened = mutableListOf<String>()
    private val searches = mutableListOf<String>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = Brand)) {
            KirieTheme {
                AppDrawer(
                    shown = true,
                    apps = apps,
                    query = query,
                    onQueryChange = { query = it },
                    settings = settings,
                    launchCounts = emptyMap(),
                    lastUsed = emptyMap(),
                    history = emptyList(),
                    focusSearch = false,
                    drag = DragController(),
                    onOpenApp = { app, _ -> opened += app.label },
                    menuFor = { emptyList<IconMenuAction>() },
                    searchShortcuts = { emptyList() },
                    onOpenShortcut = {},
                    onSearchUsed = { searches += it },
                    onClearHistory = {},
                    onDragStarted = {},
                    onClose = {},
                    onSettingsChange = { change -> settings = change(settings) },
                )
            }
        }
    }

    private fun icon(label: String) = rule.onNodeWithContentDescription(label)
    private fun button(text: String) = rule.onNode(hasText(text) and hasClickAction())
    private fun search(text: String) = rule.onNode(hasSetTextAction()).performTextInput(text)
    private fun hold(label: String) = icon(label).performSemanticsAction(SemanticsActions.OnLongClick)

    @Test fun `every app is listed except hidden ones`() {
        settings = settings.copy(hiddenApps = setOf(walrus.key))
        show()
        listOf("Banjo", "Cactus", "Dolphin").forEach { icon(it).assertExists() }
        icon("Walrus").assertDoesNotExist()
    }

    @Test fun `a tap on an app opens it`() {
        show()
        icon("Dolphin").performClick()
        assertEquals(listOf("Dolphin"), opened)
    }

    @Test fun `search narrows the list, Enter opens the top hit and clearing brings all back`() {
        show()
        search("cac")
        icon("Cactus").assertExists()
        icon("Banjo").assertDoesNotExist()
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("Cactus"), opened)
        assertEquals(listOf("cac"), searches)
        rule.onNodeWithContentDescription("Clear search").performClick()
        assertEquals("", query)
        icon("Banjo").assertExists()
    }

    @Test fun `search does not turn up hidden apps`() {
        settings = settings.copy(hiddenApps = setOf(cactus.key))
        show()
        search("cactus")
        icon("Cactus").assertDoesNotExist()
    }

    @Test fun `a sum is answered above the apps`() {
        show()
        search("6*7")
        rule.onNode(hasText("42", substring = true)).assertExists()
    }

    @Test fun `a tab of one's own shows only its apps`() {
        settings = settings.copy(drawerTabs = listOf(AppGroup("t1", "Music", listOf(banjo.key))))
        show()
        icon("Cactus").assertExists()
        button("Music").performClick()
        icon("Banjo").assertExists()
        icon("Cactus").assertDoesNotExist()
        button("All").performClick()
        icon("Cactus").assertExists()
    }

    @Test fun `hidden apps are reached through the Private tab`() {
        settings = settings.copy(hiddenApps = setOf(walrus.key), privateTab = true, privateLock = false)
        show()
        icon("Walrus").assertDoesNotExist()
        button("Private").performClick()
        icon("Walrus").assertExists()
        icon("Banjo").assertDoesNotExist()
    }

    @Test fun `a folder keeps its apps out of the list and opens to show them`() {
        settings = settings.copy(drawerFolders = listOf(AppGroup("f1", "Toys", listOf(banjo.key, cactus.key))))
        show()
        icon("Banjo").assertDoesNotExist()
        rule.onNodeWithContentDescription("Folder Toys, 2 apps").performClick()
        icon("Banjo").assertExists()
        icon("Cactus").performClick()
        assertEquals(listOf("Cactus"), opened)
        // Opening an app closes the folder behind it.
        icon("Banjo").assertDoesNotExist()
    }

    @Test fun `an app can be taken out of a folder`() {
        settings = settings.copy(drawerFolders = listOf(AppGroup("f1", "Toys", listOf(banjo.key, cactus.key))))
        show()
        rule.onNodeWithContentDescription("Folder Toys, 2 apps").performClick()
        hold("Banjo")
        button("Remove from folder").performClick()
        assertEquals(listOf(cactus.key), settings.drawerFolders.single().apps)
    }

    @Test fun `an app can be put in a new folder`() {
        show()
        hold("Dolphin")
        button("Add to folder…").performClick()
        rule.onNodeWithContentDescription("New folder").performTextInput("Sea")
        rule.onNodeWithContentDescription("New folder").performImeAction()
        assertEquals("Sea", settings.drawerFolders.single().name)
        assertEquals(listOf(dolphin.key), settings.drawerFolders.single().apps)
        icon("Dolphin").assertDoesNotExist()
        rule.onNodeWithContentDescription("Folder Sea, 1 app").assertExists()
    }
}
