package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Slot

/** An icon being dragged. [from] is null when it was picked up in the app drawer. */
data class DragPayload(val app: AppInfo, val from: Slot?)

/**
 * Shared drag state. An icon starts a drag after a long press; the root screen draws the
 * floating icon at [position] (window coordinates) and decides where it lands in [onDrop].
 */
@Stable
class DragController {
    var payload by mutableStateOf<DragPayload?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set

    val isDragging: Boolean get() = payload != null

    var onDrop: (DragPayload, Offset) -> Unit = { _, _ -> }

    fun start(payload: DragPayload, at: Offset) {
        this.payload = payload
        position = at
    }

    fun moveTo(at: Offset) {
        position = at
    }

    fun end() {
        val p = payload ?: return
        payload = null
        onDrop(p, position)
    }

    fun cancel() {
        payload = null
    }
}
