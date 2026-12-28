package dev.kirie.launcher.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout

/**
 * Measures the content (so it stays composed and laid out, ready to show) but only places it while
 * [placed] is true. Unplaced content draws nothing and gets no touches.
 *
 * A finger that is still down on it keeps it in place until it lifts. Taken away under a finger, a
 * list never hears the end of its drag: it stays pulled out and ignores every later one.
 */
@Composable
internal fun Modifier.placedWhile(placed: Boolean): Modifier {
    var touched by remember { mutableStateOf(false) }
    return this
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                if (placed || touched) placeable.place(0, 0)
            }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touched = true
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    touched = false
                }
            }
        }
}
