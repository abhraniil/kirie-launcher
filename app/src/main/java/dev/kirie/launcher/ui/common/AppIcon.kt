package dev.kirie.launcher.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo

data class IconMenuAction(val label: String, val onClick: () -> Unit)

/**
 * An app icon with an optional label.
 *
 * - Tap opens the app.
 * - Long-press shows [menuActions]; keep the finger down and move to drag the icon instead.
 */
@Composable
fun AppIcon(
    app: AppInfo,
    iconSize: Dp,
    showLabel: Boolean,
    onWallpaper: Boolean,
    drag: DragController,
    dragSource: DragSource,
    onOpen: (Rect) -> Unit,
    menuActions: List<IconMenuAction>,
    modifier: Modifier = Modifier,
    labelSize: TextUnit = 12.sp,
    /** One row with the label beside the icon (the drawer's list style). */
    inRow: Boolean = false,
    /** False while the home layout is locked: long-press only opens the menu. */
    draggable: Boolean = true,
    onDragStarted: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    var menuOpen by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }

    val currentApp by rememberUpdatedState(app)
    val currentSource by rememberUpdatedState(dragSource)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentDraggable by rememberUpdatedState(draggable)

    val beingDragged = dragSource != DragSource.Drawer && drag.payload.let { it != null && it.source == dragSource && it.appKey == app.key }
    val labelColor = if (onWallpaper) Color.White else MaterialTheme.colorScheme.onSurface

    Box(modifier, contentAlignment = Alignment.Center) {
        val gestures = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // Order matters: the drag detector below must see the finger-up first so
            // that releasing a long-press does not also count as a tap.
            .clickable { onOpen(bounds) }
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .pointerInput(Unit) {
                var pressAt = Offset.Zero
                var travelled = Offset.Zero
                var dragging = false
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        pressAt = bounds.topLeft + offset
                        travelled = Offset.Zero
                        dragging = false
                        menuOpen = true
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        travelled += amount
                        if (currentDraggable && !dragging && travelled.getDistance() > touchSlop) {
                            dragging = true
                            menuOpen = false
                            drag.start(DragPayload(currentSource, currentApp.key, currentApp.icon), pressAt + travelled)
                            currentOnDragStarted()
                        } else if (dragging) {
                            drag.moveTo(pressAt + travelled)
                        }
                    },
                    onDragEnd = { if (dragging) drag.end() },
                    onDragCancel = { if (dragging) drag.cancel() },
                )
            }
            .alpha(if (beingDragged) 0.3f else 1f)
            .semantics { contentDescription = app.label }
        val labelStyle = TextStyle(
            fontSize = labelSize,
            shadow = if (onWallpaper) Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 4f) else null,
        )
        if (inRow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = gestures.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(iconSize))
                Spacer(Modifier.width(16.dp))
                Text(
                    text = app.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = labelColor,
                    style = labelStyle.copy(fontSize = labelSize * 1.25f),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = gestures.padding(vertical = 4.dp),
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
                if (showLabel) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = app.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = labelColor,
                        style = labelStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                    )
                }
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            menuActions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    onClick = {
                        menuOpen = false
                        action.onClick()
                    },
                )
            }
        }
    }
}
