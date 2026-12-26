package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.Slot

/** Where a dragged thing was picked up. */
sealed interface DragSource {
    /** An app from the app drawer: dropping it adds a new icon. */
    data object Drawer : DragSource

    /** An app inside an open drawer folder: on its folder it changes places, on the home screen it adds a new icon. */
    data class InDrawerFolder(val folderId: String) : DragSource

    /** An item already on the home screen or dock. */
    data class Placed(val itemId: String) : DragSource

    /** An app inside an open folder: dropping it takes it out of the folder. */
    data class InFolder(val folderId: String) : DragSource
}

/** Dragged out of the app drawer, from its list or one of its folders. */
val DragSource?.isDrawer: Boolean get() = this is DragSource.Drawer || this is DragSource.InDrawerFolder

/**
 * Something being dragged.
 *
 * - [appKey] is set when an app is dragged (from the drawer, a folder or the home screen).
 * - [icon] is drawn under the finger; widgets have none and are drawn as a [spanX] × [spanY] outline.
 * - [grab] is where the finger holds the item, measured from the item's top-left corner, so a
 *   widget lands where its outline is rather than where the finger is.
 * - [preview] is the item's own picture (see [dragPreview]), drawn under the finger. Set together
 *   with [icon] (a folder), the picture is drawn and the item still lands like an icon.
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
 * Something just let go, gliding from the finger to [slot], whose place on screen is [to].
 * [joins] is true when it goes into the app or folder there, so it shrinks into it.
 */
class Landing(val payload: DragPayload, val slot: Slot, val to: Rect, val joins: Boolean) {
    /** True for the item that is landing: it stays hidden while its picture is still on the way. */
    fun hides(item: HomeItem): Boolean =
        payload.source.isFor(item) ||
            (item is HomeItem.App && item.appKey == payload.appKey && item.slot == slot)
}

/** True when [item] (or the stack it is) is what was picked up here. */
fun DragSource?.isFor(item: HomeItem): Boolean {
    val id = (this as? DragSource.Placed)?.itemId ?: return false
    return item.id == id || (item is HomeItem.Stack && item.widgets.any { it.id == id })
}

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

    /** What was let go a moment ago and is still gliding into place. */
    var landing by mutableStateOf<Landing?>(null)
        private set

    var onDrop: (DragPayload, Offset) -> Unit = { _, _ -> }

    fun start(payload: DragPayload, at: Offset) {
        this.payload = payload
        landing = null
        position = at
    }

    /** Called from [onDrop] when the item has somewhere to go. */
    fun land(landing: Landing) {
        this.landing = landing
    }

    fun landed() {
        landing = null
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
