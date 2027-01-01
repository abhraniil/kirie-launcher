package dev.kirie.launcher.ui.settings

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.kirie.launcher.ui.home.LookPanel
import dev.kirie.launcher.ui.home.LookTab
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.core.graphics.ColorUtils
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.common.HOLD_MILLIS
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.icons.IconDress
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.LocalLookTools
import dev.kirie.launcher.ui.common.LookTools
import dev.kirie.launcher.wallpaper.ThemeWallpaper
import kotlinx.coroutines.flow.MutableStateFlow
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.useFont
import androidx.work.Configuration
import androidx.work.WorkManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The settings screen as a whole: getting about in it, its controls, and that the closed lists fit a
 * phone without scrolling (pictures in build/pictures). Heights are what is left between the phone's own bars.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class SettingsScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var settings by mutableStateOf(LauncherSettings())
    private var opened by mutableIntStateOf(0)
    private lateinit var place: SettingsPlace
    private var actions by mutableStateOf(SettingsActions())

    @Before fun start() {
        // What Kirie starts by itself, but a test has to.
        if (!WorkManager.isInitialized()) WorkManager.initialize(RuntimeEnvironment.getApplication(), Configuration.Builder().build())
        place = SettingsPlace(RuntimeEnvironment.getApplication())
        useFont(AppFont.FIGTREE)
    }

    private val apps by lazy {
        listOf("Phone", "Messages", "Chrome", "Camera", "Photos", "Maps", "Calendar", "YouTube", "Clock", "Music", "WhatsApp", "Mail", "Files", "Notes", "Contacts", "Weather", "Wallet", "Recorder", "Calculator", "Drive")
            .mapIndexed { i, name ->
                val icon = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                paint.color = ColorUtils.HSLToColor(floatArrayOf(i * 47f % 360, 0.65f, 0.55f))
                android.graphics.Canvas(icon).drawRoundRect(4f, 4f, 92f, 92f, 28f, 28f, paint)
                paint.color = android.graphics.Color.WHITE
                android.graphics.Canvas(icon).apply { drawCircle(48f, 42f, 18f, paint); drawRect(40f, 55f, 56f, 74f, paint) }
                AppInfo(name, name, ComponentName("test.${name.lowercase()}", "Main"), Process.myUserHandle(), icon.asImageBitmap(), false, 0L)
            }
    }

    /** Draws the styles as the app does, from the icons above. */
    private val tools = object : LookTools {
        override val wallpaperWork = MutableStateFlow<Pair<ThemeWallpaper, Work>?>(null)
        override fun setWallpaper(wallpaper: ThemeWallpaper) { wallpaperWork.value = wallpaper to Work.DONE }
        override suspend fun icons(apps: List<AppInfo>, look: LauncherSettings, wallpaper: ThemeWallpaper?, sizePx: Int) = apps.map {
            val dress = IconDress.of(look.iconLook, (wallpaper ?: ThemeWallpaper.SEA).accent, dark = false, lightWallpaper = wallpaper?.light == true)
            IconRenderer.render(BitmapDrawable(rule.activity.resources, it.icon.asAndroidBitmap()), sizePx, look.iconShape, dress, onWallpaper = true).asImageBitmap()
        }
    }

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalLookTools provides tools, LocalIconStyle provides IconStyle(labelFont = Brand)) {
            key(opened) { SettingsScreen(settings, place, onChange = { settings = it(settings) }, actions = actions, apps = apps) }
        }
    }

    /** Closes settings and opens it again. */
    private fun reopen() { rule.runOnIdle { opened++ }; rule.waitForIdle() }

    private fun back() { rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }

    private fun tap(text: String) { rule.onNode(hasText(text) and hasClickAction()).performClick(); rule.waitForIdle() }

    private fun scrollTo(text: String) { rule.onNode(hasText(text) and hasClickAction()).performScrollTo(); rule.waitForIdle() }

    private fun tapTab(name: String) {
        val tab = SemanticsMatcher("is a tab") { it.config.getOrNull(SemanticsProperties.Role) == androidx.compose.ui.semantics.Role.Tab }
        rule.onNode(hasText(name) and tab).performClick()
        rule.waitForIdle()
    }

    // ---- Getting about ----

    @Test fun `a topic opens in the list and closes the one before`() {
        show()
        tap("Search bar")
        assertEquals("bar", place.topicOf(0))
        rule.onNodeWithContentDescription("Opacity").assertExists()
        // Under the open bar the row can be out of view.
        scrollTo("Names and dots")
        tap("Names and dots")
        assertEquals("names", place.topicOf(0))
        rule.onNodeWithContentDescription("Opacity").assertDoesNotExist()
        rule.onNode(hasText("Names in the dock")).assertIsDisplayed()
        tap("Names and dots")
        assertNull(place.topicOf(0))
        rule.onNode(hasText("Names in the dock")).assertDoesNotExist()
    }

    @Test fun `the tab that shows closes its open topic`() {
        show()
        tap("Search bar")
        assertEquals("bar", place.topicOf(0))
        tapTab("Home")
        assertNull(place.topicOf(0))
        rule.onNode(hasText("Dock") and hasClickAction()).assertIsDisplayed()
    }

    @Test fun `back closes the open topic`() {
        show()
        tap("Search bar")
        assertEquals("bar", place.topicOf(0))
        back(); assertNull(place.topicOf(0))
    }

    @Test fun `each tab keeps its topic, and settings opens where it was left`() {
        show()
        tap("Names and dots"); tapTab("Drawer"); tap("Layout"); tapTab("Home")
        assertEquals("names", place.topicOf(0))
        rule.onNode(hasText("Names in the dock")).assertIsDisplayed()
        tapTab("Drawer")
        reopen()
        assertEquals(1, place.tab)
        assertEquals("drawer-layout", place.topicOf(1))
    }

    @Test fun `a topic at the end of the list comes into view when it opens`() {
        show()
        tap("Pages")
        rule.onNode(hasText("Swiping looks like")).assertIsDisplayed()
        rule.onNode(hasText("Lock layout") and hasClickAction()).assertIsDisplayed()
    }

    @Test fun `settings opened at a topic shows it`() {
        place.goTo(2, "notch-3")
        show()
        rule.onNode(hasText("Three taps") and hasClickAction()).assertIsDisplayed()
        rule.onNode(hasText("Quick settings") and hasClickAction()).assertIsDisplayed()
    }

    // ---- Controls ----

    @Test fun `each gesture gets its own action`() {
        show()
        tapTab("Gestures"); tap("Swipe down"); tap("Torch")
        assertEquals(GestureAction.TORCH, settings.swipeDownAction)
        assertEquals(GestureAction.OPEN_DRAWER, settings.swipeUpAction)
        tap("Swipe up"); tap("Search")
        assertEquals(GestureAction.SEARCH, settings.swipeUpAction)
        assertEquals(GestureAction.TORCH, settings.swipeDownAction)
    }

    @Test fun `a gesture opens an app chosen in its topic`() {
        show()
        tapTab("Gestures"); tap("Double tap"); tap("An app…")
        rule.onNode(hasText("Clock") and hasClickAction()).assertIsDisplayed()
        tap("Clock")
        assertEquals(GestureAction.OPEN_APP, settings.doubleTapAction)
        assertEquals(apps.first { it.label == "Clock" }.key, settings.gestureApps[Gesture.DOUBLE_TAP])
        scrollTo("Torch"); tap("Torch")
        assertEquals(GestureAction.TORCH, settings.doubleTapAction)
    }

    @Test fun `apps are hidden and shown again in the list itself`() {
        show()
        tapTab("Drawer"); tap("Hidden apps"); tap("Messages"); tap("Phone")
        assertEquals(apps.filter { it.label == "Messages" || it.label == "Phone" }.map { it.key }.toSet(), settings.hiddenApps)
        tap("Phone")
        assertEquals(1, settings.hiddenApps.size)
    }

    @Test fun `showing a hidden app again takes the screen lock while Ask to unlock is on`() {
        val keyguard = RuntimeEnvironment.getApplication().getSystemService(android.app.KeyguardManager::class.java)
        org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceSecure(true)
        val messages = apps.first { it.label == "Messages" }.key
        settings = LauncherSettings(hiddenApps = setOf(messages))
        show()
        tapTab("Drawer"); tap("Hidden apps")
        // The list itself shows which apps are hidden, so it waits for the screen lock too.
        tap("Show hidden apps")
        assertEquals(setOf(messages), settings.hiddenApps)
        settings = settings.copy(privateLock = false)
        // Hiding more asks nothing.
        tap("Phone")
        assertEquals(2, settings.hiddenApps.size)
        tap("Messages")
        assertEquals(false, messages in settings.hiddenApps)
    }

    @Test fun `a tab is added and opened with its name`() {
        show()
        tapTab("Drawer"); tap("Tabs")
        rule.onNode(hasSetTextAction()).performTextInput("Travel")
        rule.onNodeWithContentDescription("Add the tab").performClick(); rule.waitForIdle()
        assertEquals(listOf("Travel"), settings.drawerTabs.map { it.name })
        rule.onNodeWithContentDescription("Delete tab").performClick(); rule.waitForIdle()
        assertEquals(0, settings.drawerTabs.size)
    }

    @Test fun `a slider follows the finger both ways`() {
        showLook(LookTab.ICONS)
        val size = rule.onNodeWithContentDescription("Home and dock")
        size.performTouchInput { swipeRight(startX = centerX) }
        rule.waitForIdle()
        val most = settings.iconSizeDp
        assertTrue(most in 52..LauncherSettings.ICON_SIZE_RANGE.last)
        size.performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(LauncherSettings.ICON_SIZE_RANGE.first, settings.iconSizeDp)
        size.performClick() // in the middle
        rule.waitForIdle()
        assertTrue(settings.iconSizeDp in (LauncherSettings.ICON_SIZE_RANGE.first + 1) until most)
        // The drawer kept the size it had.
        assertEquals(56, settings.drawerIconSizeDp)
    }

    @Test fun `the home screen is only reset by holding, not by a tap`() {
        var resets = 0
        actions = SettingsActions(resetLayout = { resets++ })
        show()
        tapTab("Extras"); tap("Home app and backup"); scrollTo("Reset home screen"); tap("Reset home screen")
        assertEquals(0, resets)
        val row = rule.onNode(hasText("Reset home screen") and hasClickAction())
        row.performTouchInput { down(center); advanceEventTime(HOLD_MILLIS / 2); up() }
        rule.waitForIdle()
        assertEquals(0, resets)
        row.performTouchInput { down(center); advanceEventTime(HOLD_MILLIS + 300); move(); up() }
        rule.waitForIdle()
        assertEquals(1, resets)
    }

    @Test fun `without a finger the reset takes two activations`() {
        var resets = 0
        actions = SettingsActions(resetLayout = { resets++ })
        show()
        tapTab("Extras"); tap("Home app and backup")
        val row = rule.onNode(hasText("Reset home screen") and hasClickAction())
        row.performSemanticsAction(SemanticsActions.OnClick); rule.mainClock.advanceTimeBy(100)
        assertEquals(0, resets)
        row.performSemanticsAction(SemanticsActions.OnClick); rule.mainClock.advanceTimeBy(100)
        assertEquals(1, resets)
    }

    @Test fun `the search finds a control that works in place`() {
        show()
        rule.onNodeWithContentDescription("Search settings").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("handwritten")
        rule.waitForIdle()
        tap("Handwritten")
        assertEquals(AppFont.HANDWRITTEN, settings.font)
    }

    @Test fun `a topic opened from the search is all in view`() {
        show()
        rule.onNodeWithContentDescription("Search settings").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("three")
        rule.waitForIdle()
        tap("Three taps")
        assertEquals("notch-3", place.topicOf(2))
        rule.onNode(hasText("Three taps") and hasClickAction()).assertIsDisplayed()
        rule.onNode(hasTextExactly("Nothing") and hasClickAction()).assertIsDisplayed()
    }

    // ---- Pictures ----

    private fun scrollRoom(): Float = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .fetchSemanticsNodes().maxOfOrNull { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() } ?: 0f

    /** Pictures of each list closed and with each topic open; returns those that have to scroll. */
    private fun pictures(screen: String): List<String> {
        show()
        val scrolls = mutableListOf<String>()
        val tabs = settingsTabs(settings, {}, SettingsActions(), apps)
        tabs.forEachIndexed { i, tab ->
            (listOf(null) + tab.topics.filter { it.onTap == null && !it.plain }.map { it.id }).forEach { id ->
                val name = id ?: "tab$i"
                rule.runOnIdle { if (id != null) place.goTo(i, id) else { place.tab = i; place.saveTopic(i, null) } }
                reopen()
                rule.mainClock.advanceTimeBy(1500)
                if (scrollRoom() > 0f) scrolls += name
                rule.onRoot().captureRoboImage("build/pictures/$screen/$i-${name.replace('/', '_')}.png")
            }
        }
        println("SCROLLS on $screen: $scrolls")
        return scrolls
    }

    /** The closed lists that fit on a phone. Gestures has a row for each gesture. */
    private val closed = setOf("tab0", "tab1", "tab3")

    @Test fun phone() = assertEquals(emptySet<String>(), pictures("phone").toSet() intersect closed)

    @Test @Config(qualifiers = "w360dp-h592dp-hdpi") fun smallPhone() = assertEquals(emptySet<String>(), pictures("small-phone").toSet() intersect closed)

    /** Pages that show something else once they are used. */
    @Test fun inUse() {
        show()
        fun picture(name: String) { rule.mainClock.advanceTimeBy(1500); rule.waitForIdle(); rule.onRoot().captureRoboImage("build/pictures/in-use/$name.png") }
        fun go(tab: Int, topic: String) { rule.runOnIdle { place.goTo(tab, topic) }; reopen() }
        go(2, "double-tap"); tap("An app…"); scrollTo("Clock"); tap("Clock"); picture("3-double-tap-app")
        go(3, "backup")
        actions = SettingsActions(backupWork = Work.DONE); picture("4-backup-saved")
        actions = SettingsActions()
        settings = settings.copy(
            hiddenApps = apps.take(2).map { it.key }.toSet(), privateTab = true, notchTaps = true,
            drawerTabs = listOf(AppGroup("a", "Travel", apps.drop(3).take(4).map { it.key }), AppGroup("b", "Home", emptyList())),
        )
        go(1, "drawer-hidden"); picture("6-hidden")
        go(1, "drawer-tabs"); tap("Travel"); picture("7-tab-open")
        go(2, "notch-1"); picture("8-notch-setup")
    }

    private var lookTab by mutableStateOf(LookTab.THEMES)
    private var themePreview by mutableStateOf<ThemePreset?>(null)

    private fun showLook(tab: LookTab, ultimate: Boolean = true, onUpgrade: () -> Unit = {}) {
        lookTab = tab
        rule.setContent {
            CompositionLocalProvider(LocalLookTools provides tools, LocalIconStyle provides IconStyle(labelFont = Brand)) {
                Box(Modifier.fillMaxSize().background(Color(0xFF55618A))) {
                    LookPanel(
                        settings = settings,
                        apps = apps,
                        tab = lookTab,
                        onTab = { lookTab = it },
                        ultimate = ultimate,
                        preview = themePreview,
                        onPreview = { themePreview = it },
                        onUpgrade = onUpgrade,
                        onChange = { settings = it(settings) },
                        canUndo = false,
                        onUndo = {},
                        onClose = {},
                    )
                }
            }
        }
    }

    @Test fun `a theme brings its wallpaper only when asked`() {
        showLook(LookTab.THEMES)
        fun picture(name: String) { rule.mainClock.advanceTimeBy(1500); rule.waitForIdle(); rule.onRoot().captureRoboImage("build/pictures/look/$name.png") }
        tap("Canyon")
        assertEquals("Canyon", ThemePreset.nameOf(settings))
        assertNull(tools.wallpaperWork.value)
        picture("0-themes")
        scrollTo("Use its wallpaper"); tap("Use its wallpaper")
        assertEquals(ThemeWallpaper.PAPER, tools.wallpaperWork.value?.first)
        scrollTo("Standard look"); tap("Standard look")
        assertEquals("Standard", ThemePreset.nameOf(settings))
        tapTab("Icons"); tap("Pixel")
        assertEquals(IconLook.PIXEL, settings.iconLook)
        tap("Pastel")
        assertEquals(IconLook.PASTEL, settings.iconLook)
        tap("Lines")
        assertEquals(IconLook.LINES, settings.iconLook)
        picture("1-icons")
        tapTab("Wallpaper")
        picture("2-wallpaper")
        tap("From the web"); tap("Own link"); picture("3-wallpaper-web")
        rule.runOnIdle { lookTab = LookTab.THEMES }
        picture("4-themes")
    }

    @Test fun `the search leads to the look`() {
        var opened: LookTab? = null
        actions = SettingsActions(openLook = { opened = it }, ultimate = true)
        show()
        rule.onNodeWithContentDescription("Search settings").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("icon pack")
        rule.waitForIdle()
        tap("Open icons")
        assertEquals(LookTab.ICONS, opened)
    }

    @Test fun `free themes apply and Lagoon previews without changing settings`() {
        var asked = 0
        showLook(LookTab.THEMES, ultimate = false, onUpgrade = { asked++ })
        tap("Daylight")
        assertEquals("Daylight", ThemePreset.nameOf(settings))
        tap("Midnight")
        assertEquals("Midnight", ThemePreset.nameOf(settings))
        val saved = settings
        tap("Lagoon")
        assertEquals("Lagoon", themePreview?.title)
        assertEquals(saved, settings)
        assertNull(tools.wallpaperWork.value)
        tap("Unlock Ultimate")
        assertEquals(1, asked)
        tap("Back to themes")
        assertNull(themePreview)
        assertEquals(saved, settings)
    }

    @Test fun `without Ultimate the search still offers Look and leads to buying Ultimate`() {
        var opened: LookTab? = null
        var asked = 0
        actions = SettingsActions(openLook = { opened = it }, openUltimate = { asked++ })
        show()
        rule.onNodeWithContentDescription("Search settings").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("icon pack")
        rule.waitForIdle()
        tap("Open icons")
        assertEquals(LookTab.ICONS, opened)
        rule.onNode(hasSetTextAction()).performTextReplacement("upgrade")
        rule.waitForIdle()
        tap("See it")
        assertEquals(1, asked)
    }
}
