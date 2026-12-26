package dev.kirie.launcher.ui.home

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.*
import dev.kirie.launcher.data.*
import dev.kirie.launcher.ui.common.*
import dev.kirie.launcher.ui.drawer.AppDrawer
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.widgets.WidgetPicker
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*
import java.time.LocalDate

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class PicturesTest(private val size: String, private val q: String, private val font: Float) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun sizes() = listOf(
            arrayOf<Any>("tiny", "w320dp-h568dp-xhdpi", 1f), arrayOf<Any>("small", "w360dp-h640dp-xhdpi", 1.3f), arrayOf<Any>("phone", "w412dp-h915dp-xhdpi", 1f),
            arrayOf<Any>("fold", "w673dp-h841dp-hdpi", 1f), arrayOf<Any>("tablet", "w800dp-h1280dp-mdpi", 1f), arrayOf<Any>("land", "w1280dp-h800dp-land-mdpi", 1f),
        )
        private val names = "Phone Messages Camera Photos Maps Calendar Gmail Chrome YouTube Spotify Clock Notes Weather Drive Contacts Calculator Files Settings Play Podcasts Health Wallet Translate Keep Authenticator News Books Radio Fitness Recorder Compass Bank".split(" ")
        val apps by lazy { names.mapIndexed { i, n ->
            val b = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); val p = Paint(3)
            p.color = android.graphics.Color.HSVToColor(floatArrayOf(i * 47f % 360, 0.55f, 0.85f)); c.drawRoundRect(0f, 0f, 144f, 144f, 40f, 40f, p)
            p.color = -1; p.textSize = 76f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true; c.drawText(n.take(1), 72f, 98f, p)
            AppInfo("p$i/.M#0", n, ComponentName("p$i", ".M"), android.os.Process.myUserHandle(), b.asImageBitmap(), false, i.toLong())
        } }
        val byKey by lazy { apps.associateBy { it.key } }
        fun app(i: Int, p: Int, x: Int, y: Int) = HomeItem.App("p$i/.M#0", Slot.Home(p, x, y), "a$p$i$x$y")
        fun w(k: KirieWidget, p: Int, x: Int, y: Int, sx: Int = k.spanX.let { if (it == 0) 4 else it }, sy: Int = k.spanY, t: WidgetTone = WidgetTone.AUTO) = HomeItem.Builtin(k, Slot.Home(p, x, y), sx, sy, "$k$p$x$y", t)
        val dock = (0..4).map { HomeItem.App("p$it/.M#0", Slot.Dock(it), "d$it") }
        val folder = HomeItem.Folder("Travel", listOf(4, 5, 12, 13, 14, 15, 16).map { "p$it/.M#0" }, Slot.Home(0, 3, 3), "f")
    }

    private val night get() = q.replace(Regex("-(xhdpi|hdpi|mdpi)$"), "-night-$1")
    private fun shot(name: String, q: String = this.q, content: @Composable () -> Unit) {
        if (System.getenv("ONLY")?.let { it.isNotEmpty() && name !in it.split(",") } == true) return
        RuntimeEnvironment.setQualifiers(q)
        captureRoboImage("build/pictures/${name}_$size.png") {
            KirieTheme(Accent.WALLPAPER) {
                CompositionLocalProvider(LocalIconStyle provides IconStyle(labelFont = dev.kirie.launcher.ui.theme.Brand), LocalDensity provides Density(LocalDensity.current.density, font), LocalAppsByPackage provides apps.associateBy { it.packageName }, LocalAppSuggestions provides AppSuggestions(pick = { _, n -> apps.drop(9).take(n) })) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF23303F), Color(0xFF52606E), Color(0xFF8A7F78))))) { content() }
                }
            }
        }
    }

    @Composable private fun Home(page: Int, edit: Boolean = false, s: LauncherSettings = LauncherSettings(), items: List<HomeItem>) {
        val map = PageMap(1, false, 0)
        val pager = rememberPagerState { 1 }
        HomeScreen(items, byKey, rememberFitted(s), pager, map, remember { LoopWindow(0) }, remember { DragController() }, false,
            HomeCallbacks({ _, _ -> }, { _, _ -> }, { _, _ -> emptyList() }, {}), edit, remember { HomeEdit({}, {}, {}, {}, {}) }, 0, {}, {}, {}, null, {}, {})
    }

    private val mixed get() = listOf(w(KirieWidget.CLOCK, 0, 0, 0), w(KirieWidget.GLANCE, 0, 0, 2), app(5, 0, 0, 3), app(6, 0, 1, 3), app(7, 0, 2, 3), folder, app(8, 0, 0, 4), app(9, 0, 1, 4), app(24, 0, 2, 4), app(25, 0, 3, 4)) + dock
    private val lists: List<HomeItem> get() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        WidgetStore.set(c, "TODO000", TodoList(listOf(Todo("Water the plants"), Todo("Call Ana about Sunday"), Todo("Buy bread", true), Todo("Pay rent"))).encode())
        val t = LocalDate.now()
        WidgetStore.set(c, "HABIT020", Habit("Read", (0L..90).filter { it < 4 || it % 5 != 1L }.map { t.toEpochDay() - it }.toSet()).encode())
        WidgetStore.set(c, "COUNTDOWN002", Countdown("Holiday", t.plusDays(24)).encode())
        WidgetStore.set(c, "PEOPLE004", People.encode(listOf(Person("Ana Silva", "1"), Person("Ben", "2"), Person("Mia", "3"), Person("Leonardo", "4"))))
        return listOf(w(KirieWidget.TODO, 0, 0, 0), w(KirieWidget.HABIT, 0, 2, 0, t = WidgetTone.WHITE), w(KirieWidget.COUNTDOWN, 0, 0, 2, t = WidgetTone.BLACK), w(KirieWidget.STACKED_CLOCK, 0, 2, 2), w(KirieWidget.PEOPLE, 0, 0, 4)) + dock
    }

    @Test fun home() = shot("home") { Home(0, items = mixed) }
    @Test fun lists() { RuntimeEnvironment.setQualifiers(q); val l = lists; shot("lists") { Home(0, items = l) } }
    @Test fun more() = shot("more") { Home(0, items = listOf(w(KirieWidget.WORD_CLOCK, 0, 0, 0), w(KirieWidget.YEAR, 0, 0, 2), w(KirieWidget.TIMER, 0, 0, 4)) + dock) }
    @Test fun old() = shot("old") { Home(0, items = listOf(w(KirieWidget.CALENDAR, 0, 0, 0), w(KirieWidget.BATTERY_RING, 0, 2, 0), w(KirieWidget.PROGRESS, 0, 0, 2), w(KirieWidget.WORLD_CLOCK, 0, 0, 4)) + dock) }
    @Test fun ones() = shot("ones") { Home(0, items = listOf(w(KirieWidget.TODO, 0, 0, 0, 1, 1), w(KirieWidget.HABIT, 0, 1, 0, 1, 1), w(KirieWidget.COUNTDOWN, 0, 2, 0, 1, 1), w(KirieWidget.SUN, 0, 3, 0, 1, 1), w(KirieWidget.YEAR, 0, 0, 1, 1, 1), w(KirieWidget.TIMER, 0, 1, 1, 1, 1), w(KirieWidget.STACKED_CLOCK, 0, 2, 1, 1, 1), w(KirieWidget.WORD_CLOCK, 0, 3, 1, 1, 1), w(KirieWidget.PEOPLE, 0, 0, 2, 2, 1), w(KirieWidget.TIMER, 0, 2, 2, 2, 1), w(KirieWidget.WORD_CLOCK, 0, 0, 3, 2, 2), w(KirieWidget.YEAR, 0, 2, 3, 2, 2)) + dock) }
    @Test fun edit() = shot("edit") { Home(0, true, items = mixed.filterNot { it.id == "a5003" }); Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) { EditBar(true, listOf("Wallpaper", "Themes", "Widgets", "Settings").map { HomeMenuAction(it, menuIconFor("Colour")) {} }, 0f) } }
    @Test fun folder() = shot("folder") { Home(0, items = mixed); FolderPopup(folder, folder.appKeys.map { byKey[it]!! }, rememberFitted(LauncherSettings()), remember { DragController() }, { _, _ -> }, { emptyList() }, {}, {}, {}, onAddApps = {}) }
    @Composable private fun Drawer(query: String, s: LauncherSettings = LauncherSettings()) = AppDrawer(true, apps, query, {}, rememberFitted(s), emptyMap(), emptyMap(), history = emptyList(), focusSearch = false, drag = remember { DragController() }, onOpenApp = { _, _ -> }, menuFor = { emptyList() }, searchShortcuts = { emptyList() }, onOpenShortcut = {}, onSearchUsed = {}, onClearHistory = {}, onDragStarted = {}, onClose = {})
    @Test fun drawer() = shot("drawer") { Drawer("") }
    @Test fun search() = shot("search") { Drawer("ca") }
    @Test fun picker() = shot("picker") { WidgetPicker({ 2 to 2 }, {}, {}, false, {}, onClose = {}) }
    @Test fun fresh() { RuntimeEnvironment.setQualifiers(q); val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        listOf("COUNTER001", "COUNTER221").forEach { WidgetStore.set(c, it, dev.kirie.launcher.data.Counter("Water", 5).encode()) }
        shot("fresh") { Home(0, items = listOf(w(KirieWidget.SUGGESTED, 0, 0, 0), w(KirieWidget.COUNTER, 0, 0, 1), w(KirieWidget.COUNTER, 0, 2, 1, 2, 1), w(KirieWidget.COUNTER, 0, 2, 2, 1, 1), w(KirieWidget.CONTROLS, 0, 3, 2, 1, 1), w(KirieWidget.CONTROLS, 0, 0, 3), w(KirieWidget.CONTROLS, 0, 0, 4, 2, 1), w(KirieWidget.SUGGESTED, 0, 2, 4, 2, 1)) + dock) } }
    @Composable private fun Ag(m: Modifier, n: Int) { val t = System.currentTimeMillis(); val h = 3_600_000L; Box(m) { Glass(corners = CardCorners) { AgendaFace(listOf(AgendaEvent(1, "Lunch with Ana", t + h, t + 2 * h, false), AgendaEvent(2, "Dentist", t + 26 * h, t + 27 * h, false), AgendaEvent(3, "Team planning for the new year", t + 50 * h, t + 51 * h, false)).take(n), t) {} } } }
    @Test fun agenda() = shot("agenda") { androidx.compose.foundation.layout.Column {
        Ag(Modifier.height(190.dp).fillMaxWidth(), 3); Ag(Modifier.height(90.dp).fillMaxWidth(), 3); Ag(Modifier.height(190.dp).width(170.dp), 3); Ag(Modifier.height(90.dp).fillMaxWidth(), 0) } }

    @Test fun themes() = shot("themes") { Home(0, items = mixed); Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) { ThemesPanel(LauncherSettings(), {}, true, {}, {}, {}) } }
    @Test fun tour() = shot("tour") { Home(0, items = mixed); WelcomeTourCard({}) }
    private val tabbed = LauncherSettings(drawerTabs = listOf("Work", "Games", "Travel and maps", "Kids").mapIndexed { i, n -> AppGroup("t$i", n, listOf("p$i/.M#0", "p5/.M#0")) }, drawerFolders = listOf(AppGroup("x", "Music", listOf("p9/.M#0", "p20/.M#0", "p27/.M#0"))))
    @Test fun tabs() = shot("tabs") { Drawer("", tabbed) }
    @Test fun darkhome() = shot("darkhome", night) { Home(0, items = mixed.filter { it.id != "f" } + folder) }
    @Test fun darkdrawer() = shot("darkdrawer", night) { Drawer("ca") }
    @Test fun darkpicker() = shot("darkpicker", night) { WidgetPicker({ 2 to 2 }, {}, {}, false, {}, onClose = {}) }
    @Test fun dense() = shot("dense") { Home(0, s = LauncherSettings(gridColumns = 6, gridRows = 7), items = (0..28).map { HomeItem.App("p$it/.M#0", Slot.Home(0, it % 6, it / 6), "z$it") } + dock) }

    @Composable private fun Over(c: @Composable () -> Unit) { Home(0, items = mixed); c() }
    private val tl = TodoList(listOf(Todo("Water the plants"), Todo("Call Ana about Sunday"), Todo("Buy bread", true), Todo("Pay rent")))
    @Test fun e_todo() = shot("e_todo") { Over { TodoDialog(tl, {}, {}) } }
    @Test fun e_habit() = shot("e_habit") { Over { HabitDialog("Read", {}, {}) } }
    @Test fun e_count() = shot("e_count") { Over { CountdownDialog(Countdown("Holiday", LocalDate.now().plusDays(3), true), {}, {}) } }
    @Test fun e_counter() = shot("e_counter") { Over { CounterDialog(Counter("Water", 5), LocalDate.now(), {}, {}) } }
    @Test fun e_note() = shot("e_note") { Over { NoteDialog("x") {} } }
    @Test fun e_world() = shot("e_world") { Over { WorldClockDialog(WorldClock.cities().take(3), {}, {}) } }
    @Test fun e_colour() = shot("e_colour") { Over { WidgetColourDialog(WidgetTone.WHITE, {}, {}) } }
    @Test fun e_weather() = shot("e_weather") { Over { WeatherPlaceDialog {} } }
    @Test fun e_app() = shot("e_app") { Over { EditAppDialog(apps[5], dev.kirie.launcher.data.AppOverride("Plan"), emptyList(), { null }, {}, {}, apps) } }
    @Test fun e_folder() = shot("e_folder") { Over { dev.kirie.launcher.ui.drawer.FolderChoiceDialog(apps[5], tabbed.drawerTabs, {}, {}, {}) } }
    private fun tightShot(n: String, filled: Boolean) { RuntimeEnvironment.setQualifiers(q); if (filled) { lists; val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        WidgetStore.set(c, "COUNTER022", Counter("Water", 5).encode()); WorldClock.save(c, "WORLD_CLOCK005", WorldClock.cities().take(3)) }
        val x = if (filled) "" else "9"
        fun e(i: HomeItem.Builtin) = if (filled) i else i.copy(id = i.id + x)
        shot(n) { Home(0, s = LauncherSettings(gridColumns = 5, gridRows = 7), items = listOf(e(w(KirieWidget.TODO, 0, 0, 0, 2, 2)), e(w(KirieWidget.HABIT, 0, 2, 0, 2, 2)), e(w(KirieWidget.COUNTDOWN, 0, 0, 2, 2, 2)), e(w(KirieWidget.COUNTER, 0, 2, 2, 2, 2)), e(w(KirieWidget.PEOPLE, 0, 0, 4, 4, 1)), e(w(KirieWidget.WORLD_CLOCK, 0, 0, 5, 4, 1)), e(w(KirieWidget.TODO, 0, 4, 0, 1, 1)), e(w(KirieWidget.WEATHER, 0, 4, 1, 1, 2)), if (filled) w(KirieWidget.SUGGESTED, 0, 0, 6, 4, 1) else w(KirieWidget.WEATHER, 0, 0, 6, 4, 1)) + dock) } }
    @Test fun tight() = tightShot("tight", true)
    @Test fun tightempty() = tightShot("tightempty", false)
    @Test fun e_add() = shot("e_add") { Over { dev.kirie.launcher.ui.settings.AppSwitchDialog("Add to Travel", apps, setOf(apps[3].key), "", "", { _, _ -> }, {}) } }
    @Test fun e_import() = shot("e_import") { Over { ImportPreviewDialog(dev.kirie.launcher.ImportPreview.KirieBackup(Backup.Contents(org.json.JSONObject(), HomeLayout(mixed), emptyMap())), {}, {}) } }
    @Test fun e_dark() = shot("e_dark", night) { Over { CountdownDialog(Countdown("Holiday", LocalDate.now().plusDays(3), true), {}, {}) } }
    @Test fun e_dark2() = shot("e_dark2", night) { Over { TodoDialog(tl, {}, {}) } }
}
