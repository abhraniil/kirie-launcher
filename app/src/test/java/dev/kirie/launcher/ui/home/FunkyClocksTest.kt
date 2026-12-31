package dev.kirie.launcher.ui.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.KirieTheme
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The six loud clocks draw at several times and sizes (pictures in build/pictures). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w640dp-h900dp-hdpi", application = Application::class)
class FunkyClocksTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun at(hour: Int, minute: Int) = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31, hour, minute, 0) }.timeInMillis

    private val faces: List<@Composable (Long) -> Unit> = listOf(
        { StickerClockFace(it) }, { FlipClockFace(it) }, { DotClockFace(it) },
        { TapeClockFace(it) }, { OrbitClockFace(it) }, { PosterClockFace(it) },
    )

    private fun draw(name: String, time: Long, width: Int, height: Int) {
        rule.setContent {
            KirieTheme(LauncherSettings().accent) {
                Column(Modifier.fillMaxSize().background(Color(0xFF4A4947)), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    faces.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            pair.forEach { face -> Box(Modifier.size(width.dp, height.dp)) { face(time) } }
                        }
                    }
                }
            }
        }
        assertEquals(6, rule.onAllNodesWithContentDescription("31", substring = true).fetchSemanticsNodes().size)
        rule.onRoot().captureRoboImage("build/pictures/funky-clocks-$name/clocks.png")
    }

    @Test fun afternoon() = draw("phone", at(13, 35), 300, 260)

    @Test fun onTheHour() = draw("hour", at(11, 0), 300, 260)

    @Test fun small() = draw("small", at(22, 27), 130, 130)
}
