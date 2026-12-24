package dev.kirie.launcher.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * A panel over the wallpaper or the home screen: the drawer, an open folder, a dialog.
 * [opacity] below 1 lets the (blurred) wallpaper show through.
 */
@Composable
fun KirieSheet(
    modifier: Modifier = Modifier,
    shape: Shape = KirieShapes.Sheet,
    opacity: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .clip(shape)
            .background(KirieTheme.colors.sheet.copy(alpha = opacity)),
        propagateMinConstraints = true,
        content = content,
    )
}
