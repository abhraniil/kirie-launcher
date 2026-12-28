package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * Kirie's long-press menu card. It grows out of the item it belongs to, from the side that faces it,
 * and goes back into it. With [modal] off, a touch outside closes the menu and still reaches what is
 * under it.
 */
@Composable
internal fun KirieDropdown(open: Boolean, onDismiss: () -> Unit, modal: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    if (open) DismissOnHome(onDismiss)
    // Stays until it has gone back into its item.
    var shown by remember { mutableStateOf(open) }
    if (open && !shown) shown = true
    if (!shown) return
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    val margin = with(LocalDensity.current) { 48.dp.roundToPx() }
    val side = with(LocalDensity.current) { 8.dp.roundToPx() }
    val place = remember(margin, side) { MenuPlace(margin, side) { origin = it } }
    Popup(popupPositionProvider = place, onDismissRequest = onDismiss, properties = PopupProperties(focusable = modal && open)) {
        val grown = remember { Animatable(0f) }
        LaunchedEffect(open) {
            if (open) grown.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 520f))
            else {
                grown.animateTo(0f, spring(dampingRatio = 1f, stiffness = 1_400f, visibilityThreshold = 0.02f))
                shown = false
            }
        }
        val card = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .graphicsLayer {
                    val p = grown.value
                    val scale = 0.25f + 0.75f * p
                    scaleX = scale
                    scaleY = scale
                    // Solid early on, so it reads as one thing growing and not as a fade.
                    alpha = (p * 3f).coerceIn(0f, 1f)
                    transformOrigin = origin
                    shadowElevation = 8.dp.toPx()
                    shape = card
                    clip = true
                }
                .background(KirieTheme.colors.sheet)
                .focusRing()
                .widthIn(min = 244.dp, max = 300.dp)
                .padding(vertical = 8.dp)
                .width(IntrinsicSize.Max)
                .verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}

/**
 * Under the item if there is room, else over it, else beside its middle; in line with its start, or
 * with its end near the screen's edge, and always [side] clear of that. [onOrigin] hears from which point of the menu it should grow.
 */
internal class MenuPlace(private val margin: Int, private val side: Int, private val onOrigin: (TransformOrigin) -> Unit) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val w = popupContentSize.width
        val h = popupContentSize.height
        val fromLeft = anchorBounds.left
        val fromRight = anchorBounds.right - w
        val order = if (layoutDirection == LayoutDirection.Ltr) listOf(fromLeft, fromRight) else listOf(fromRight, fromLeft)
        val x = order.firstOrNull { it >= side && it + w <= windowSize.width - side } ?: order.last().coerceIn(side, (windowSize.width - side - w).coerceAtLeast(side))
        // Clear of the status bar and the navigation bar, as far as the menu is not too tall for that.
        val top = minOf(margin, (windowSize.height - h).coerceAtLeast(0))
        val y = when {
            anchorBounds.bottom + h <= windowSize.height - margin -> anchorBounds.bottom
            anchorBounds.top - h >= margin -> anchorBounds.top - h
            else -> (anchorBounds.center.y - h / 2).coerceIn(top, (windowSize.height - margin - h).coerceAtLeast(top))
        }
        onOrigin(
            TransformOrigin(
                if (w == 0) 0.5f else ((anchorBounds.center.x - x) / w.toFloat()).coerceIn(0f, 1f),
                if (h == 0) 0.5f else ((anchorBounds.center.y - y) / h.toFloat()).coerceIn(0f, 1f),
            ),
        )
        return IntOffset(x, y)
    }
}
