package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import dev.kirie.launcher.ui.theme.KirieMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a big action has to be held. */
internal const val HOLD_MILLIS = 1_100L

/**
 * For what can't be undone: [onHeld] runs once this has been held for [HOLD_MILLIS], and [fill] runs
 * across it meanwhile. Letting go early drains it and nothing happens. TalkBack can't hold, so there
 * it takes a second activation, and a keyboard holds Enter. [action] is what it does, such as "Reset".
 */
@Composable
internal fun Modifier.holdToConfirm(action: String, fill: Color, onHeld: () -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val held by rememberUpdatedState(onHeld)
    val done = remember { Animatable(0f) }
    var keyDown by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    val start = { scope.launch { done.animateTo(1f, tween((HOLD_MILLIS * (1f - done.value)).toInt(), easing = LinearEasing)) } }
    val drain = { scope.launch { done.animateTo(0f, KirieMotion.effects()) } }
    val finish = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        drain()
        held()
    }
    LaunchedEffect(armed) {
        if (!armed) return@LaunchedEffect
        delay(6_000)
        armed = false
    }
    LaunchedEffect(keyDown) {
        if (!keyDown) return@LaunchedEffect
        start()
        delay(HOLD_MILLIS)
        keyDown = false
        finish()
    }
    return this
        .drawBehind {
            // Nothing past either end, whatever the spring does.
            val width = size.width * done.value.coerceIn(0f, 1f)
            if (width > 0f) drawRect(fill, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f), Size(width, size.height))
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown()
                start()
                // Timed by the clock and not by the animation, which is over at once where animations are off.
                val letGo = withTimeoutOrNull(HOLD_MILLIS) {
                    waitForUpOrCancellation()?.consume()
                    true
                }
                if (letGo == true) drain()
                else {
                    finish()
                    // The rest of this touch belongs to nothing.
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
        }
        .onKeyEvent { event ->
            if (event.key != Key.Enter && event.key != Key.DirectionCenter && event.key != Key.Spacebar) return@onKeyEvent false
            if (event.type == KeyEventType.KeyDown) {
                // The key repeats while it is held; only its first press counts.
                if (event.nativeKeyEvent.repeatCount == 0) keyDown = true
            } else if (keyDown) {
                keyDown = false
                drain()
            }
            true
        }
        .focusable()
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (armed) stateDescription = "Activate again to confirm"
            onClick(action) {
                if (armed) held()
                armed = !armed
                true
            }
        }
}
