package dev.kirie.launcher.ui.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * A dialog that keeps clear of the keyboard: [content] is only ever as tall as the room above it.
 * Give the long part of it `weight(1f, fill = false)` and its own scrolling, so the buttons stay in sight.
 */
@Composable
fun FormDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    // As large as the screen: a window that wraps its content is not told how high the keyboard is.
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DismissOnHome(onDismiss)
        Box(
            Modifier
                .fillMaxSize()
                // Outside the card a tap closes it. Back does too, so TalkBack needs no button here.
                .pointerInput(Unit) { detectTapGestures { dismiss() } }
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.widthIn(max = 480.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }) { content() }
        }
    }
}
