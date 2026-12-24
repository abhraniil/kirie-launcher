package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.MutableSharedFlow

/** Tells open dialogs that Home was pressed: they are windows of their own, so nothing else closes them. */
object HomePresses {
    private val presses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun report() {
        presses.tryEmit(Unit)
    }

    internal suspend fun onEach(action: () -> Unit): Nothing = presses.collect { action() }
}

/** Inside a dialog: the Home button closes it, like it closes everything else over the home screen. */
@Composable
fun DismissOnHome(onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) { HomePresses.onEach { dismiss() } }
}
