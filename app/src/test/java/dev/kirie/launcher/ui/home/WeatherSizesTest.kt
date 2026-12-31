package dev.kirie.launcher.ui.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import dev.kirie.launcher.weather.Forecast
import dev.kirie.launcher.weather.Sky
import dev.kirie.launcher.weather.WeatherPlace
import dev.kirie.launcher.weather.WeatherState
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The temperature is whole at every small size a weather card can be (pictures in build/pictures). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-xhdpi", application = Application::class)
class WeatherSizesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    private var width by mutableStateOf(110)
    private var height by mutableStateOf(110)
    private var degrees by mutableStateOf(21.0)

    private fun weather() = WeatherState(
        place = WeatherPlace("Lisbon", "", 0.0, 0.0),
        forecast = Forecast(tempC = degrees, code = 0, isDay = true, highC = 24.0, lowC = 15.0, days = emptyList(), fetchedAt = 0L, hours = emptyList()),
    )

    private fun show() = rule.setContent {
        KirieTheme(LauncherSettings().accent) {
            Box(Modifier.size(width.dp, height.dp).testTag("card")) {
                Glass(look = skyLook(Sky.CLEAR, true)) { WeatherFace(weather(), 0L) }
            }
        }
    }

    @Test fun temperatureIsNeverCutOff() {
        show()
        for (t in listOf(2.0, 21.0, -12.0)) for (w in listOf(80, 100, 111, 124, 135, 150, 170, 200, 239)) for (h in listOf(70, 100, 111, 124, 129, 140)) {
            rule.runOnIdle { degrees = t; width = w; height = h }
            rule.waitForIdle()
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText("${t.toInt()}°", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            // Not hasVisualOverflow: in a result asked for this way it compares the card's width with the text's.
            val text = layouts.single()
            val wanted = text.multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue("${t.toInt()}° is cut off at $w × $h: $wanted px in ${text.size.width}", wanted <= text.size.width + 1f && !text.didOverflowHeight)
        }
    }

    @Test fun pictures() {
        show()
        for ((w, h) in listOf(111 to 111, 123 to 123, 140 to 140, 200 to 100, 90 to 100)) {
            rule.runOnIdle { width = w; height = h }
            rule.waitForIdle()
            rule.onNodeWithTag("card").captureRoboImage("build/pictures/weather-sizes/${w}x$h.png")
        }
    }
}
