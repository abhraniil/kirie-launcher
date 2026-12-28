package dev.kirie.launcher.ui.common

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OutOfReachTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var focused: String? = null

    @Composable
    private fun Item(name: String) = Box(Modifier.size(40.dp).onFocusChanged { if (it.isFocused) focused = name else if (focused == name) focused = null }.focusable())

    @Test
    fun `Tab passes by what is covered`() {
        var covered by mutableStateOf(true)
        lateinit var focus: FocusManager
        lateinit var window: View
        val page = FocusRequester()
        rule.setContent {
            focus = LocalFocusManager.current
            window = LocalView.current
            Column {
                Column(Modifier.outOfReach(covered, page)) {
                    Item("home 1")
                    Column(Modifier.focusGroup()) { Item("home 2") }
                }
                Column(Modifier.focusLayer(page)) {
                    Item("page 1")
                    Item("page 2")
                }
            }
        }
        fun tab(): String? {
            rule.runOnIdle { focus.moveFocus(FocusDirection.Next) }
            return rule.runOnIdle { focused }
        }
        // How the first Tab of all begins: Android gives the focus to the window, not to a control.
        rule.runOnIdle { window.requestFocus(View.FOCUS_FORWARD) }
        assertEquals("page 1", rule.runOnIdle { focused })
        assertEquals(listOf("page 2", "page 1"), List(2) { tab() })
        rule.runOnIdle { covered = false }
        assertEquals(listOf("page 2", "home 1", "home 2", "page 1"), List(4) { tab() })
        rule.runOnIdle { focus.clearFocus() }
        assertEquals("home 1", tab())
        // Covered while the focus is in it: the focus goes, and starts on the page.
        rule.runOnIdle { covered = true }
        rule.waitForIdle()
        assertEquals(null, focused)
        assertEquals("page 1", tab())
    }
}
