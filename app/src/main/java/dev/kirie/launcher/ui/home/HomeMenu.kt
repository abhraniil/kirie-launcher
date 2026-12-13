package dev.kirie.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme

/** One tile of the home screen's long-press menu. */
@Immutable
data class HomeMenuAction(val label: String, val glyph: DrawScope.(Color) -> Unit, val onClick: () -> Unit)

/**
 * The home screen's long-press menu: a paper card with a row of round icon tiles, opening
 * from the finger at [touch] (in the anchor's coordinates) and kept on screen.
 */
@Composable
internal fun HomeMenuPopup(open: Boolean, touch: Offset, actions: List<HomeMenuAction>, onDismiss: () -> Unit) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = open
    if (!state.currentState && !state.targetState) return
    val gap = with(LocalDensity.current) { 18.dp.roundToPx() }
    val margin = with(LocalDensity.current) { 12.dp.roundToPx() }
    val provider = remember(touch, gap, margin) { AtFinger(touch, gap, margin) }
    Popup(popupPositionProvider = provider, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        AnimatedVisibility(
            visibleState = state,
            enter = fadeIn(tween(140)) + scaleIn(tween(180), initialScale = 0.88f, transformOrigin = TransformOrigin(0.5f, 1f)),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.92f, transformOrigin = TransformOrigin(0.5f, 1f)),
        ) {
            MenuCard(actions, onDismiss)
        }
    }
}

@Composable
private fun MenuCard(actions: List<HomeMenuAction>, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.padding(end = 3.dp, bottom = 4.dp)) {
        // The paper-cut shadow: a second sheet, offset, no blur.
        Box(Modifier.matchParentSize().offset(3.dp, 4.dp).background(colors.back, shape))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .clip(shape)
                .background(colors.sheet)
                .border(1.dp, colors.line, shape)
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            actions.forEach { action ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) {
                            onDismiss()
                            action.onClick()
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(colors.well),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.size(22.dp)) { action.glyph(this, colors.accent) }
                    }
                    Text(
                        action.label,
                        maxLines = 2,
                        minLines = 2,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 14.sp, color = colors.ink),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

/** Centres the popup above the finger, or below it near the top, always inside the window. */
private class AtFinger(val touch: Offset, val gap: Int, val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val fx = anchorBounds.left + touch.x.toInt()
        val fy = anchorBounds.top + touch.y.toInt()
        val x = (fx - popupContentSize.width / 2).coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
        val above = fy - gap - popupContentSize.height
        val y = if (above >= margin) above else (fy + gap).coerceAtMost(windowSize.height - popupContentSize.height - margin)
        return IntOffset(x, y)
    }
}
