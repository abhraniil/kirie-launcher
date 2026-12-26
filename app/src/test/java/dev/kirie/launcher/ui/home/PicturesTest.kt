package dev.kirie.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.*
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.theme.KirieTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h900dp-xhdpi", application = android.app.Application::class)
class PicturesTest {
    private val night = listOf(Color(0xFF23303F), Color(0xFF52606E), Color(0xFF8A7F78))
    private val pale = listOf(Color(0xFFE9EDF1), Color(0xFFD9DEDF), Color(0xFFC9CCC6))
    private val W = 93.dp
    private val H = 118.dp

    @Composable
    private fun Page(light: Boolean, accent: Accent, content: @Composable () -> Unit) = KirieTheme(accent) {
        CompositionLocalProvider(LocalIconStyle provides IconStyle(darkLabels = light)) {
            Column(Modifier.size(412.dp, 900.dp).background(Brush.verticalGradient(if (light) pale else night)).padding(horizontal = 20.dp, vertical = 24.dp)) { content() }
        }
    }

    @Composable private fun Cell(x: Int, y: Int, tone: WidgetTone = WidgetTone.AUTO, content: @Composable () -> Unit) =
        Box(Modifier.size(W * x, H * y), contentAlignment = Alignment.Center) { CompositionLocalProvider(LocalWidgetLook provides toneLook(tone)) { content() } }

    @Composable private fun Pre(k: KirieWidget, x: Int = 2, y: Int = 2, tone: WidgetTone = WidgetTone.AUTO) = Cell(x, y, tone) { WidgetPreview(k, 1f) }

    private fun one(light: Boolean, accent: Accent, t: WidgetTone, name: String) = captureRoboImage("build/pictures/$name.png") {
        Page(light, accent) {
            Row { Pre(KirieWidget.TODO, tone = t); Pre(KirieWidget.HABIT, tone = t) }
            Row { Pre(KirieWidget.COUNTDOWN, tone = t); Pre(KirieWidget.SUN, tone = t) }
            Pre(KirieWidget.YEAR, 4, 2, t)
            Pre(KirieWidget.PEOPLE, 4, 1, t)
        }
    }

    @Test fun a1() = one(false, Accent.VERMILION, WidgetTone.AUTO, "a1")
    @Test fun a2() = one(true, Accent.VERMILION, WidgetTone.WHITE, "a2")
    @Test fun a3() = one(false, Accent.VERMILION, WidgetTone.BLACK, "a3")
    @Test fun a4() = one(true, Accent.VERMILION, WidgetTone.CLEAR, "a4")

    @Test fun b1() = b(false, "b1")
    @Test fun b2() = b(true, "b2")
    private fun b(light: Boolean, name: String) = captureRoboImage("build/pictures/$name.png") {
        val now = System.currentTimeMillis()
        Page(light, Accent.VERMILION) {
            Row { Cell(2, 2) { StackedClockFace(now) }; Pre(KirieWidget.PHOTO) }
            Cell(4, 2) { WordClockFace(now) }
            Pre(KirieWidget.TIMER, 4, 1)
            Row {
                Cell(2, 1) { Glass { CountdownFace(Countdown("Anniversary dinner", LocalDate.now().minusDays(1234)), LocalDate.now()) } }
                Cell(2, 1) { Glass(corners = CardCorners) { HabitFace(Habit("Read", setOf(LocalDate.now().toEpochDay())), LocalDate.now()) } }
            }
            Row {
                Cell(2, 1) { Glass(corners = CardCorners) { TodoFace(TodoList(listOf(Todo("Water the plants"), Todo("Call"), Todo("x"))), {}) } }
                Cell(2, 1) { Glass(corners = CardCorners) { EmptyFace(androidx.compose.material.icons.Icons.Rounded.let { menuless }, "To-do", "Tap to add something") } }
            }
        }
    }
    private val menuless = dev.kirie.launcher.ui.common.menuIconFor("Colour")

    @Test fun c1() = c(WidgetTone.WHITE, true, "c1")
    @Test fun c2() = c(WidgetTone.CLEAR, false, "c2")
    @Test fun c3() = c(WidgetTone.BLACK, false, "c3")
    private fun c(t: WidgetTone, light: Boolean, name: String) = captureRoboImage("build/pictures/$name.png") {
        Page(light, Accent.VERMILION) {
            Row { Cell(2, 2, t) { Glass(square = true, look = LocalWidgetLook.current!!, corners = CardCorners) { DateFace(System.currentTimeMillis(), null) } }; Pre(KirieWidget.BATTERY_RING, tone = t) }
            Row { Pre(KirieWidget.ANALOG_CLOCK, tone = t); Pre(KirieWidget.NOTE, tone = t) }
            Pre(KirieWidget.PROGRESS, 4, 2, t)
            Row { Pre(KirieWidget.BATTERY, 2, 1, t); Pre(KirieWidget.NEXT_ALARM, 2, 1, t) }
        }
    }

    @Test @Config(qualifiers = "+night") fun a5() = one(false, Accent.WALLPAPER, WidgetTone.AUTO, "a5")
    @get:org.junit.Rule val rule = androidx.compose.ui.test.junit4.createComposeRule()
    private fun dialog(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { Page(false, Accent.WALLPAPER) { content() } }
        rule.mainClock.advanceTimeBy(1000)
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/pictures/$name.png")
    }
    @Test fun d1() = dialog("d1") { WidgetColourDialog(WidgetTone.WHITE, {}, {}) }
    @Test fun d2() = pic("d2") { TodoDialog(TodoList(listOf(Todo("Water the plants"), Todo("Call Ana about the weekend"), Todo("Buy bread", true))), {}, {}) }
    @Test fun d3() = pic("d3") { CountdownDialog(Countdown("Holiday", LocalDate.of(2027, 1, 19)), {}, {}) }
    @Test fun d4() = pic("d4") { HabitDialog("Read", {}, {}) }
    private fun pic(name: String, content: @Composable () -> Unit) = captureRoboImage("build/pictures/$name.png") { Page(false, Accent.WALLPAPER) { content() } }
    @Test fun d5() = dialog("d5") { WorldClockDialog(emptyList(), {}, {}) }
}
