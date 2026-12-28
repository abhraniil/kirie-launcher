package dev.kirie.launcher.ui.common

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The drawer closes under the finger that pulls its list down, and has to work the next time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-hdpi", application = Application::class)
class PlacedWhileTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a list that goes away under a pull is back in place and scrolls the next time`() {
        var open by mutableStateOf(true)
        val list = LazyListState()
        rule.setContent {
            CompositionLocalProvider(LocalOverscrollFactory provides ElasticOverscrollFactory(LocalDensity.current)) {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.placedWhile(open).fillMaxSize(), list) {
                        items(100) { Box(Modifier.testTag("row $it").fillMaxWidth().height(60.dp)) }
                    }
                }
            }
        }
        rule.onRoot().performTouchInput {
            down(Offset(centerX, 300f))
            repeat(10) { moveBy(Offset(0f, 30f)) }
        }
        rule.waitForIdle()
        assertTrue(rule.onNodeWithTag("row 0").getBoundsInRoot().top > 20.dp)
        rule.runOnIdle { open = false }
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            moveBy(Offset(0f, 30f))
            up()
        }
        rule.runOnIdle { open = true }
        rule.waitForIdle()
        assertEquals(0f, rule.onNodeWithTag("row 0").getBoundsInRoot().top.value, 0.5f)
        rule.onRoot().performTouchInput { swipeUp() }
        rule.runOnIdle { assertTrue(list.firstVisibleItemIndex > 0) }
    }
}
