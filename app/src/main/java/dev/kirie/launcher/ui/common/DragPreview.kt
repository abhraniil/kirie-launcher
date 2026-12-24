package dev.kirie.launcher.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer

/**
 * While [active], also records what this element draws into [layer], so the drag overlay can
 * draw the same picture under the finger.
 */
fun Modifier.dragPreview(layer: GraphicsLayer, active: Boolean): Modifier =
    if (!active) this
    else drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }
