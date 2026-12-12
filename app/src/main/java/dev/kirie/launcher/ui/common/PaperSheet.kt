package dev.kirie.launcher.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * A sheet of paper with a second, darker sheet peeking out underneath:
 * the "layered cut-out" look used for the drawer, menus and settings.
 */
@Composable
fun PaperSheet(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier, propagateMinConstraints = true) {
        // Back layer, offset down a little.
        Box(
            Modifier
                .matchParentSize()
                .offset(y = (-6).dp)
                .clip(shape)
                .background(colors.tertiary.copy(alpha = 0.9f)),
        )
        // Front layer.
        Box(
            Modifier
                .shadow(6.dp, shape, clip = false)
                .clip(shape)
                .background(colors.surface),
            content = content,
        )
    }
}
