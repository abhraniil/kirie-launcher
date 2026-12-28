package dev.kirie.launcher.ui.common

import android.graphics.Rect as ViewRect
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/**
 * Draws an outline round whatever has the keyboard's focus in here, on top of everything: white with
 * a dark edge, so it shows on any wallpaper and any card. Never while Kirie is used by touch. One for
 * each window; the controls themselves don't have to do anything.
 */
@Composable
fun Modifier.focusRing(): Modifier {
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard &&
        // Not behind an open menu or dialog, which shows its own.
        LocalWindowInfo.current.isWindowFocused
    val window = LocalView.current
    val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var focused by remember { mutableStateOf(false) }
    var ring by remember { mutableStateOf<Rect?>(null) }
    // Followed frame by frame, as pages scroll and menus grow under it, and only while a keyboard is used.
    LaunchedEffect(keyboard, focused, window) {
        ring = null
        if (!keyboard || !focused) return@LaunchedEffect
        val at = ViewRect()
        while (true) {
            withInfiniteAnimationFrameNanos { }
            val origin = here[0]?.takeIf { it.isAttached }?.positionInRoot()
            window.getFocusedRect(at)
            // With no control to name, a window answers with all of itself.
            val all = at.width() >= window.width && at.height() >= window.height
            ring = if (origin == null || at.isEmpty || all) null
            else Rect(at.left - origin.x, at.top - origin.y, at.right - origin.x, at.bottom - origin.y)
        }
    }
    return this
        .onPlaced { here[0] = it }
        .onFocusChanged { focused = it.hasFocus }
        .drawWithContent {
            drawContent()
            val r = ring ?: return@drawWithContent
            val corner = CornerRadius(minOf(r.width, r.height, 32.dp.toPx()) / 2)
            // Inside the control's own edge, where a list or a sheet can't cut it off.
            fun outline(color: Color, width: Float, inset: Float) = r.deflate(inset).let {
                if (!it.isEmpty) drawRoundRect(color, it.topLeft, it.size, corner, style = Stroke(width))
            }
            outline(Color.Black.copy(alpha = 0.75f), 4.dp.toPx(), 2.dp.toPx())
            outline(Color.White, 2.dp.toPx(), 2.dp.toPx())
        }
}
