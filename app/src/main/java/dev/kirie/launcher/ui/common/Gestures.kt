package dev.kirie.launcher.ui.common

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration

/**
 * Long-press opens a menu ([onLongPress]); keep the finger down and move to drag instead.
 * [bounds] is the item's rectangle in window coordinates; [payload] builds the drag payload
 * from where the finger holds the item (measured from its top-left corner).
 * Returns null from [payload] to forbid dragging (for example while the layout is locked).
 */
@Composable
fun Modifier.longPressDrag(
    drag: DragController,
    bounds: () -> Rect,
    payload: (grab: Offset) -> DragPayload?,
    onLongPress: () -> Unit,
    onDragStarted: () -> Unit = {},
): Modifier {
    val haptics = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val currentPayload by rememberUpdatedState(payload)
    val currentBounds by rememberUpdatedState(bounds)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    return pointerInput(Unit) {
        var pressAt = Offset.Zero
        var grab = Offset.Zero
        var travelled = Offset.Zero
        var dragging = false
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                pressAt = currentBounds().topLeft + offset
                grab = offset
                travelled = Offset.Zero
                dragging = false
                currentOnLongPress()
            },
            onDrag = { change, amount ->
                change.consume()
                travelled += amount
                if (!dragging && travelled.getDistance() > touchSlop) {
                    val p = currentPayload(grab)
                    if (p != null) {
                        dragging = true
                        drag.start(p, pressAt + travelled)
                        currentOnDragStarted()
                    }
                } else if (dragging) {
                    drag.moveTo(pressAt + travelled)
                }
            },
            onDragEnd = { if (dragging) drag.end() },
            onDragCancel = { if (dragging) drag.cancel() },
        )
    }
}
