package dev.kirie.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeItem

/**
 * A small dark pill near the bottom after something is removed from home: "Removed Maps · Undo".
 * [message] null hides it; the last message stays drawn while it slides away.
 */
@Composable
fun UndoPill(message: String?, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf("") }
    if (message != null) shown = message
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier.navigationBarsPadding().padding(bottom = 16.dp, start = 24.dp, end = 24.dp),
        enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = 500f)) { it } + fadeIn(tween(160)) + scaleIn(initialScale = 0.92f),
        exit = slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(160)),
    ) {
        val shape = RoundedCornerShape(50)
        Row(
            Modifier
                .widthIn(max = 420.dp)
                .shadow(10.dp, shape)
                .clip(shape)
                .background(Color(0xF0222326))
                // Keep taps that miss Undo on the pill: it lies over the search bar, which would
                // otherwise open Google, the mic or Lens.
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shown,
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClickLabel = "Undo", onClick = onUndo)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Undo", color = MaterialTheme.colorScheme.inversePrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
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
