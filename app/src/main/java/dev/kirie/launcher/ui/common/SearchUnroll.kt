package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/*
 * The home search bar opening into the search page: the page is only seen through an opening that
 * starts as the bar and grows to the whole screen, while the page's own field starts where the bar
 * is and travels to its place. Closing rolls it back into the bar.
 */

/** The opening on the way from the bar ([from]) to the whole screen. */
class UnrollShape(private val from: Rect, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val opening = lerp(from, Rect(Offset.Zero, size), travelled(progress))
        return Outline.Rounded(RoundRect(opening, CornerRadius(from.height / 2 * (1f - travelled(progress)))))
    }
}

/** Over this first part of the way the page and the bar change places; it only moves after that. */
private const val SWAP = 0.12f

/** How far the page and its field have come from the bar, for a drawer that is [progress] open. */
private fun travelled(progress: Float) = ((progress - SWAP) / (1f - SWAP)).coerceIn(0f, 1f)

/** How much of the page shows, and with the rest the bar it came from, so there are never two. */
fun swapped(progress: Float) = (progress / SWAP).coerceIn(0f, 1f)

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
        val left = 1f - travelled(progress)
        translationX = (from.center.x - own.center.x) * left
        translationY = (from.center.y - own.center.y) * left
        scaleX = lerp(from.width / own.width, 1f, travelled(progress))
    }

    /**
     * What is on the page beside the field: it comes out from behind the field as that travels, and
     * goes back behind it, so the two never lie over each other and the page is never seen empty.
     */
    @Composable
    fun Modifier.behindField(from: Rect, progress: () -> Float): Modifier {
        val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
        return this
            .onPlaced { here[0] = it }
            .graphicsLayer { compositingStrategy = if (progress() < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
            .drawWithContent {
                drawContent()
                val p = travelled(progress())
                val page = page?.takeIf { it.isAttached }
                val field = field?.takeIf { it.isAttached }
                val own = here[0]?.takeIf { it.isAttached }
                if (p >= 1f || page == null || field == null || own == null) return@drawWithContent
                val rest = page.localBoundingBoxOf(field, clipBounds = false)
                val top = page.localPositionOf(own, Offset.Zero).y
                val moved = (from.center.y - rest.center.y) * (1f - p) - top
                val soft = 40.dp.toPx()
                // All of it is out by the time the field has arrived.
                val out = soft * ((p - 0.8f) / 0.2f).coerceIn(0f, 1f)
                val brush = if (rest.center.y <= top) {
                    val edge = rest.bottom + moved - out
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black), edge, edge + soft)
                } else {
                    val edge = rest.top + moved + out
                    Brush.verticalGradient(listOf(Color.Black, Color.Transparent), edge - soft, edge)
                }
                drawRect(brush, blendMode = BlendMode.DstIn)
            }
    }
}
