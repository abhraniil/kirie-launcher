package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer

/** Where a dragged thing was picked up. */
sealed interface DragSource {
    /** An app from the app drawer: dropping it adds a new icon. */
    data object Drawer : DragSource

    /** An item already on the home screen or dock. */
    data class Placed(val itemId: String) : DragSource

    /** An app inside an open folder: dropping it takes it out of the folder. */
    data class InFolder(val folderId: String) : DragSource
}

/**
 * Something being dragged.
 *
 * - [appKey] is set when an app is dragged (from the drawer, a folder or the home screen).
 * - [icon] is drawn under the finger; widgets have none and are drawn as a [spanX] × [spanY] outline.
 * - [grab] is where the finger holds the item, measured from the item's top-left corner, so a
 *   widget lands where its outline is rather than where the finger is.
 * - [preview] is a widget's own picture (see [dragPreview]), drawn under the finger.
 */
data class DragPayload(
    val source: DragSource,
    val appKey: String? = null,
    val icon: ImageBitmap? = null,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val grab: Offset = Offset.Zero,
    val preview: GraphicsLayer? = null,
)

/**
 * Shared drag state. An item starts a drag after a long press; the root screen draws the
 * floating icon at [position] (window coordinates) and decides where it lands in [onDrop].
 */
@Stable
class DragController {
    var payload by mutableStateOf<DragPayload?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set

    val isDragging: Boolean get() = payload != null

    /** What was dropped last: it is already where the finger left it, so it doesn't glide there. */
    var lastDropped by mutableStateOf<DragSource?>(null)
        private set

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
        lastDropped = p.source
        onDrop(p, position)
    }

    fun cancel() {
        payload = null
    }

    /** True while [source] is the thing being dragged (its original spot is drawn faded). */
    fun isDragging(source: DragSource): Boolean = payload?.source == source
}
