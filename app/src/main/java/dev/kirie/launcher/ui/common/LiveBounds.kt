package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced

/**
 * Where an element is on screen, worked out only when asked (on a tap or a long press).
 *
 * `onGloballyPositioned` runs for every icon on every frame while a page swipes or the drawer
 * scrolls, and writing the result into state made those frames do extra work. The layout
 * coordinates Compose hands to [liveBounds] stay live, so reading them later gives the
 * current position without tracking it frame by frame.
 */
@Stable
class LiveBounds {
    internal var coordinates: LayoutCoordinates? = null

    /** The element's bounds in window coordinates, or [Rect.Zero] before it is placed. */
    fun current(): Rect = coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
}

@Composable
fun rememberLiveBounds(): LiveBounds = remember { LiveBounds() }

fun Modifier.liveBounds(bounds: LiveBounds): Modifier = onPlaced { bounds.coordinates = it }
