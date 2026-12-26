package dev.kirie.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * A small pill, [bottom] above the screen's edge, after something is removed from home: "Removed Maps · Undo".
 * [message] null hides it; the last message stays drawn while it slides away.
 */
@Composable
fun UndoPill(message: String?, bottom: Dp, onUndo: (() -> Unit)?, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf("") }
    var undo by remember { mutableStateOf(onUndo) }
    // Kept as they were while the pill leaves.
    if (message != null) {
        shown = message
        undo = onUndo
    }
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier.padding(bottom = bottom, start = 24.dp, end = 24.dp),
        enter = slideInVertically(KirieMotion.spatial()) { it } + fadeIn(KirieMotion.effects()) + scaleIn(KirieMotion.spatial(), initialScale = 0.9f),
        exit = slideOutVertically(KirieMotion.effects()) { it / 2 } + fadeOut(KirieMotion.effects()),
    ) {
        val colors = KirieTheme.colors
        val shape = KirieShapes.Pill
        Row(
            Modifier
                .widthIn(max = 420.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(colors.sheet)
                // Keep taps that miss Undo on the pill, away from the icons under it.
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { liveRegion = LiveRegionMode.Polite }
                .heightIn(min = 56.dp)
                .padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shown,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink),
                maxLines = if (undo == null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = if (undo == null) 16.dp else 8.dp),
            )
            undo?.let { action -> Box(
                Modifier
                    .clip(shape)
                    .background(colors.accentSoft)
                    .clickable(role = Role.Button, onClick = action)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Undo", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onAccentSoft))
            } }
        }
    }
}

/** The pill's text for a removed home item. */
fun removedMessage(item: HomeItem, appLabel: (String) -> String?): String = when (item) {
    is HomeItem.App -> appLabel(item.appKey)?.let { "Removed $it" } ?: "Removed app"
    is HomeItem.Folder -> item.name.ifBlank { "Folder" }.let { "Removed $it" }
    is HomeItem.Shortcut -> "Removed ${item.label}"
    is HomeItem.Widget, is HomeItem.Builtin -> "Removed widget"
    is HomeItem.Stack -> "Removed widget stack"
}
