package dev.kirie.launcher.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.github.takahirom.roborazzi.*
import dev.kirie.launcher.LauncherViewModel
import dev.kirie.launcher.MainActivity
import dev.kirie.launcher.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class, qualifiers = "w412dp-h915dp-xhdpi")
class WholePicturesTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = ViewModelProvider(rule.activity)[LauncherViewModel::class.java]
    private val layout get() = vm.layout.value
    private fun field(o: Any, n: String) = o.javaClass.getDeclaredField(n).apply { isAccessible = true }.get(o)!!
    private fun key(i: Int) = "p$i/.M#0"

    @get:Rule val names = org.junit.rules.TestName()
    @org.junit.After fun done() { log("end ${names.methodName}"); running = null }
    companion object {
        @Volatile var running: Pair<String, Long>? = null
        fun log(t: String) = java.io.File("build/whole.log").appendText(t + "\n")
        init {
            val main = Thread.currentThread()
            Thread {
                while (true) {
                    Thread.sleep(2000)
                    val r = running ?: continue
                    if (System.currentTimeMillis() - r.second > 45_000) {
                        repeat(4) { i -> Thread.sleep(300); Thread.getAllStackTraces().filterKeys { "Main" in it.name || it == main }.forEach { (k, v) -> log("HANG ${r.first} #$i ${k.name}\n" + v.take(60).joinToString("\n")) } }
                        Runtime.getRuntime().halt(3)
                    }
                }
            }.apply { isDaemon = true }.start()
        }
    }
    @Before fun only() { running = names.methodName to System.currentTimeMillis(); log("start ${names.methodName}"); Assume.assumeTrue(System.getenv("ONLY").orEmpty().let { it.isEmpty() || "whole" in it }) }

    private fun start(vararg items: HomeItem, s: (LauncherSettings) -> LauncherSettings = { it }) {
        rule.activity.getSharedPreferences("x", 0)
        val repo = field(vm, "appRepository")
        rule.waitUntil(10_000) { (field(repo, "_loaded") as MutableStateFlow<Boolean>).value }
        @Suppress("UNCHECKED_CAST")
        (field(repo, "_apps") as MutableStateFlow<List<AppInfo>>).value = PicturesTest.apps
        vm.updateSettings { s(LauncherSettings()) }
        rule.waitUntil(20_000) { vm.settings.value.drawerFolders.size == s(LauncherSettings()).drawerFolders.size }
        val store = field(vm, "layoutRepository") as LayoutRepository
        Thread { runBlocking { store.update { HomeLayout(items.toList(), initialized = true) } } }.start()
        rule.waitUntil(10_000) { layout.items == items.toList() && vm.apps.value.isNotEmpty() }
        rule.waitForIdle()
        for (t in listOf("Skip", "Not now", "Later")) runCatching { rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    }
    private fun pic(n: String) = rule.onAllNodes(isRoot())[0].captureRoboImage("build/pictures/whole-${n}_phone.png")
    private fun at(name: String): Offset = rule.onAllNodesWithContentDescription(name).fetchSemanticsNodes().first { it.boundsInRoot.width > 1f && it.boundsInRoot.top > 1f }.boundsInRoot.center
    /** Long-presses [name], then moves the finger through [stops] in small steps. */
    private fun drag(name: String, first: Offset, second: Offset = Offset.Unspecified, mid: () -> Unit = {}) {
        val stops = listOf(first, second).filter { it != Offset.Unspecified }
        val from = at(name)
        val root = rule.onAllNodes(isRoot())[0]
        root.performTouchInput { down(from); advanceEventTime(700); move() }
        rule.mainClock.advanceTimeBy(700)
        var last = from
        stops.forEach { stop ->
            for (i in 1..20) { root.performTouchInput { moveTo(last + (stop - last) * (i / 20f)); advanceEventTime(16) }; rule.mainClock.advanceTimeBy(16) }
            last = stop
            rule.mainClock.advanceTimeBy(300)
        }
        rule.waitForIdle(); mid()
        root.performTouchInput { up() }
        rule.waitForIdle()
    }
    private fun wait(what: String, ok: () -> Boolean) = try { rule.waitUntil(8_000, ok) } catch (e: Throwable) { pic("failed"); fail("$what: ${layout.items}") }
    private fun app(i: Int, x: Int, y: Int, id: String = "i$i") = HomeItem.App(key(i), Slot.Home(0, x, y), id)
    private val folder = HomeItem.Folder("Travel", listOf(4, 5, 12, 13, 14).map(::key), Slot.Home(0, 3, 3), "f")
    private fun keys() = (layout.byId("f") as? HomeItem.Folder)?.appKeys

    private fun openFolder() { rule.onAllNodes(hasContentDescription("Travel", substring = true))[0].performClick(); rule.waitForIdle() }

    @Test fun folderOrder() {
        start(folder, app(8, 0, 0)); pic("start"); openFolder(); pic("folder")
        drag("Maps", at("Weather")) { pic("reorder") }
        wait("Maps third") { keys() == listOf(5, 12, 4, 13, 14).map(::key) }
        pic("reordered")
        rule.onNodeWithText("Travel").assertExists()
        // And back again, from where it is now.
        drag("Maps", at("Drive"), at("Calendar"))
        wait("Maps first") { keys() == listOf(4, 5, 12, 13, 14).map(::key) }
    }
    @Test fun offTheCard() {
        start(folder, app(8, 0, 0)); openFolder()
        val spot = Offset(0f, 170f)
        val cell = 412f * 2 / 4
        drag("Calendar", Offset(cell * 1.5f, spot.y)) { pic("off") }
        wait("Calendar on the page") { layout.items.any { it is HomeItem.App && it.appKey == key(5) } }
        assertEquals(Slot.Home(0, 1, 0), layout.items.first { it is HomeItem.App && it.appKey == key(5) }.slot)
        assertEquals(listOf(4, 12, 13, 14).map(::key), keys())
        pic("offdone")
    }
    @Test fun lineUp() {
        start(app(8, 1, 2), app(9, 3, 3), app(24, 2, 4))
        val root = rule.onAllNodes(isRoot())[0]
        root.performTouchInput { longClick(Offset(100f, 200f)) }
        rule.waitForIdle(); pic("edit")
        rule.onNodeWithContentDescription("Line up the icons").performClick()
        wait("lined up") { layout.items.map { it.slot }.toSet() == setOf(Slot.Home(0, 0, 2), Slot.Home(0, 1, 2), Slot.Home(0, 2, 2)) }
        rule.waitForIdle(); pic("linedup")
        rule.onNodeWithContentDescription("Put the icons back").performClick()
        wait("put back") { layout.byId("i9")!!.slot == Slot.Home(0, 3, 3) }
    }
    @Test fun iconOnWidget() {
        start(HomeItem.Builtin(KirieWidget.CLOCK, Slot.Home(0, 0, 0), 4, 2, "w"), app(8, 1, 4))
        val row = at("YouTube").y / 5
        drag("YouTube", Offset(300f, row * 1.9f)) { pic("onwidget") }
        wait("beside the widget") { layout.byId("i8")!!.slot != Slot.Home(0, 1, 4) }
        assertEquals(2, (layout.byId("i8")!!.slot as Slot.Home).y)
    }
    @Test fun drawerFolder() {
        start(app(8, 0, 0)) { it.copy(drawerFolders = listOf(AppGroup("x", "Music", listOf(9, 20, 27).map(::key)))) }
        rule.onAllNodes(isRoot())[0].performTouchInput { swipe(Offset(400f, 1300f), Offset(400f, 200f), 250) }
        rule.waitForIdle(); pic("drawer")
        rule.onAllNodes(hasContentDescription("Music", substring = true))[0].performClick(); rule.waitForIdle(); pic("drawerfolder")
        fun order() = vm.settings.value.drawerFolders.single().apps
        drag("Spotify", at("Radio")) { pic("drawerreorder") }
        wait("Spotify last ${order()}") { order() == listOf(20, 27, 9).map(::key) }
        assertEquals(1, layout.items.size)
        drag("Spotify", Offset(500f, 1500f), Offset(500f, 900f)) { pic("drawerout") }
        wait("Spotify on the page") { layout.items.size == 2 }
        assertEquals(3, order().size)
    }
    @Test fun drawerToHome() {
        start(app(8, 0, 0))
        rule.onAllNodes(isRoot())[0].performTouchInput { swipe(Offset(400f, 1300f), Offset(400f, 200f), 250) }
        rule.waitForIdle()
        drag("Camera", Offset(500f, 900f)) { pic("fromdrawer") }
        wait("Camera on the page") { layout.items.size == 2 }
        pic("added")
    }

    @Test fun todoFromSearch() {
        start(HomeItem.Builtin(KirieWidget.TODO, Slot.Home(0, 0, 0), 2, 2, "todo"), app(8, 0, 4))
        rule.onAllNodes(isRoot())[0].performTouchInput { swipe(Offset(400f, 1300f), Offset(400f, 200f), 250) }
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("todo buy milk"); rule.waitForIdle(); pic("todosearch")
        rule.onNodeWithText("Add “Buy milk” to your to-do list").performClick(); rule.waitForIdle(); pic("todoadded")
        assertEquals("Buy milk", TodoList.decode(WidgetStore.get(rule.activity, "todo")).items.single().text)
    }
    @Test fun removeAndUndo() {
        start(app(8, 1, 2), app(9, 2, 2))
        drag("Spotify", Offset(120f, 50f)) { pic("remove") }
        wait("removed") { layout.items.size == 1 }
        pic("undo")
        rule.onNodeWithText("Undo").performClick()
        wait("back") { layout.byId("i9")?.slot == Slot.Home(0, 2, 2) }
    }
    @Test fun makeFolder() {
        start(app(8, 1, 2), app(9, 2, 2))
        drag("Spotify", at("YouTube")) { pic("makefolder") }
        wait("folder") { layout.items.singleOrNull() is HomeItem.Folder }
        pic("madefolder")
    }
    @Test fun nextPage() {
        start(app(8, 1, 2), app(9, 2, 2))
        drag("Spotify", Offset(815f, 700f)) { rule.mainClock.advanceTimeBy(700); Thread.sleep(600); rule.mainClock.advanceTimeBy(900); rule.waitForIdle(); pic("flip") }
        wait("page two") { (layout.byId("i9")!!.slot as Slot.Home).page == 1 }
    }
    @Test fun stackAndFlip() {
        start(HomeItem.Builtin(KirieWidget.YEAR, Slot.Home(0, 0, 0), 4, 2, "a"), HomeItem.Builtin(KirieWidget.WORLD_CLOCK, Slot.Home(0, 0, 3), 4, 1, "b"))
        val root = rule.onAllNodes(isRoot())[0]; val from = Offset(400f, 1010f)
        pic("beforestack")
        root.performTouchInput { down(from) }; rule.mainClock.advanceTimeBy(800); pic("widgethold")
        for (i in 1..30) { root.performTouchInput { moveTo(from + Offset(0f, -650f) * (i / 30f)) }; rule.mainClock.advanceTimeBy(16) }
        rule.mainClock.advanceTimeBy(300); pic("stackhint")
        root.performTouchInput { up() }; rule.waitForIdle()
        wait("stack") { layout.items.singleOrNull() is HomeItem.Stack }
        pic("stacked")
        root.performTouchInput { swipe(Offset(400f, 380f), Offset(400f, 80f), 200) }; rule.waitForIdle(); pic("stackflipped")
    }
    @Test fun themes() {
        start(app(8, 1, 2), app(9, 2, 2))
        rule.onAllNodes(isRoot())[0].performTouchInput { longClick(Offset(100f, 200f)) }; rule.waitForIdle()
        rule.onNodeWithText("Themes").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Midnight").performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(500); pic("midnight")
    }
    @Test fun widgetsPage() {
        start(app(8, 1, 2))
        rule.onAllNodes(isRoot())[0].performTouchInput { longClick(Offset(100f, 200f)) }; rule.waitForIdle()
        rule.onNodeWithText("Widgets").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Year in dots").performClick(); wait("added") { layout.items.size == 2 }; rule.waitForIdle(); pic("widgetadded")
    }

    @Test fun faded() { start(folder, app(8, 0, 0)); drag("YouTube", Offset(300f, 1000f)) { pic("faded") } }

    @Test @Config(qualifiers = "ar-ldrtl-w360dp-h640dp-xhdpi") fun rtl() {
        start(folder, app(8, 1, 0)); pic("rtl"); openFolder()
        drag("Maps", at("Weather")) { pic("rtlreorder") }
        wait("Maps third") { keys() == listOf(5, 12, 4, 13, 14).map(::key) }
    }
    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi") fun tinyTop() {
        start(app(8, 1, 2), app(9, 3, 3)); pic("tiny")
        drag("YouTube", Offset(320f, 104f)) { pic("tinytop") }
        wait("top row") { (layout.byId("i8")!!.slot as Slot.Home).y == 0 }
    }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun smallTargets() {
        start(app(8, 1, 2), app(9, 3, 3)); pic("smallrest"); drag("YouTube", Offset(360f, 500f)) { pic("small") }
    }
    @Test @Config(qualifiers = "w393dp-h852dp-xhdpi") fun midTargets() {
        start(app(8, 1, 2), app(9, 3, 3)); pic("midrest"); drag("YouTube", Offset(360f, 700f)) { pic("mid") }
    }
    @Test fun bigFolder() {
        start(HomeItem.Folder("Lots", (4..31).map(::key), Slot.Home(0, 0, 0), "f")); rule.onAllNodes(hasContentDescription("Lots", substring = true))[0].performClick(); rule.waitForIdle(); pic("bigfolder")
        drag("Maps", at("Gmail")) { pic("bigreorder") }
        wait("moved") { keys()!!.indexOf(key(4)) == 2 }
    }
}
