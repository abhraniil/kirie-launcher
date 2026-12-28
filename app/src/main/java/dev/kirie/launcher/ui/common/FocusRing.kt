package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.onFocusedBoundsChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp

/**
 * Draws an outline round whatever has the keyboard's focus in here, on top of everything: white with
 * a dark edge, so it shows on any wallpaper and any card. Never while Kirie is used by touch. One for
 * each window; the controls themselves don't have to do anything.
 */
@Composable
fun Modifier.focusRing(): Modifier {
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var focused by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var ring by remember { mutableStateOf<Rect?>(null) }
    // Followed frame by frame, as pages scroll and menus grow under it, and only while a keyboard is used.
    LaunchedEffect(keyboard, focused) {
        ring = null
        val target = focused
        if (!keyboard || target == null) return@LaunchedEffect
        while (true) {
            withInfiniteAnimationFrameNanos { }
            val inside = here[0]?.takeIf { it.isAttached }
            ring = if (inside != null && target.isAttached) inside.localBoundingBoxOf(target).takeUnless { it.isEmpty } else null
        }
    }
    return this
        .onPlaced { here[0] = it }
        .onFocusedBoundsChanged { focused = it }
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
