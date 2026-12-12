package dev.kirie.launcher.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * A sheet of paper with a second, darker sheet peeking out above it:
 * the "layered cut-out" look used for the drawer and settings.
 *
 * [opacity] below 1 lets the wallpaper show through (the drawer's translucent background).
 */
@Composable
fun PaperSheet(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    opacity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = KirieTheme.colors
    Box(modifier, propagateMinConstraints = true) {
        // Back layer, nudged up so a thin edge shows above the front sheet.
        Box(
            Modifier
                .matchParentSize()
                .offset(y = (-6).dp)
                .clip(shape)
                .background(colors.back.copy(alpha = opacity)),
        )
        // Front layer.
        Box(
            Modifier
                .clip(shape)
                .background(colors.sheet.copy(alpha = opacity)),
            content = content,
        )
    }
}
