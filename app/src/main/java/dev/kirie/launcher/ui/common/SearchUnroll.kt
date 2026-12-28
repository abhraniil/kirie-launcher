package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp

/*
 * The home search bar opening into the search page: the page is only seen through an opening that
 * starts as the bar and grows to the whole screen, while the page's own field starts where the bar
 * is and travels to its place. Closing rolls it back into the bar.
 */

/** The opening on the way from the bar ([from]) to the whole screen. */
class UnrollShape(private val from: Rect, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val opening = lerp(from, Rect(Offset.Zero, size), progress)
        return Outline.Rounded(RoundRect(opening, CornerRadius(from.height / 2 * (1f - progress))))
    }
}

/** Where the search field rests on its page, so that it can come from the bar. */
@Stable
class UnrollingField {
    internal var page: LayoutCoordinates? = null
    internal var field: LayoutCoordinates? = null

    /** Draws the field [progress] of the way from the bar ([from], in the page) to its own place. */
    fun GraphicsLayerScope.unroll(from: Rect, progress: Float) {
        val page = page?.takeIf { it.isAttached } ?: return
        val own = field?.takeIf { it.isAttached }?.let { page.localBoundingBoxOf(it, clipBounds = false) } ?: return
        if (own.isEmpty) return
        val left = 1f - progress
        translationX = (from.center.x - own.center.x) * left
        translationY = (from.center.y - own.center.y) * left
        scaleX = lerp(from.width / own.width, 1f, progress)
    }
}
