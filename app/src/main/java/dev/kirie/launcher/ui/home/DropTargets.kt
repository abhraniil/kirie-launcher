package dev.kirie.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource

/** What dropping an item on one of the targets at the top of the screen does. */
enum class DropAction(val label: String, val icon: ImageVector, val destructive: Boolean) {
    REMOVE("Remove", Icons.Rounded.Close, destructive = true),
    APP_INFO("App info", Icons.Outlined.Info, destructive = false),
    UNINSTALL("Uninstall", Icons.Rounded.Delete, destructive = true),
}

/**
 * The targets offered while [payload] is dragged: Remove for anything already on the home
 * screen or dock, App info and Uninstall for apps (Uninstall only for apps the user installed).
 */
fun dropActionsFor(payload: DragPayload, app: AppInfo?, locked: Boolean): List<DropAction> = buildList {
    if (payload.source is DragSource.Placed && !locked) add(DropAction.REMOVE)
    if (app != null) {
        add(DropAction.APP_INFO)
        if (!app.isSystemApp) add(DropAction.UNINSTALL)
    }
}

/**
 * Where the drop targets are on screen (window coordinates). Plain fields, not state: the
 * bar writes them once when laid out, and only the drop and the hover check read them.
 */
@Stable
class DropZones {
    private val rects = mutableMapOf<DropAction, Rect>()

    fun hit(at: Offset): DropAction? = rects.entries.firstOrNull { it.value.contains(at) }?.key

    internal fun put(action: DropAction, rect: Rect) { rects[action] = rect }

    internal fun clear(action: DropAction) { rects.remove(action) }
}

/**
 * Pixel-style row of drop targets along the top while something is dragged. The target under
 * the finger swells and takes its colour, with a light tick as the finger arrives on it.
 */
@Composable
fun DropTargetBar(drag: DragController, actions: List<DropAction>, zones: DropZones, modifier: Modifier = Modifier) {
    if (actions.isEmpty()) return
    // Recomposes only when the hovered target changes, not on every finger move.
    val hovered by remember(zones) { derivedStateOf { zones.hit(drag.position) } }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(hovered) { if (hovered != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(180)) }

    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, start = 16.dp, end = 16.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * -12.dp.toPx()
            },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        actions.forEach { action -> DropTarget(action, hovered == action, zones) }
    }
}

@Composable
private fun DropTarget(action: DropAction, active: Boolean, zones: DropZones) {
    DisposableEffect(action, zones) { onDispose { zones.clear(action) } }
    val tint = if (action.destructive) Color(0xFFFF5252) else Color(0xFF64B5F6)
    val fill by animateColorAsState(if (active) tint.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.38f), tween(140), label = "dropFill")
    val scale by animateFloatAsState(if (active) 1.08f else 1f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "dropScale")
    val shape = RoundedCornerShape(50)
    // A little slop round each pill, so a quick fling up still lands on it.
    val slop = with(LocalDensity.current) { 12.dp.toPx() }
    Row(
        Modifier
            .onGloballyPositioned { zones.put(action, it.boundsInWindow().inflate(slop)) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(fill, shape)
            .border(1.dp, Color.White.copy(alpha = if (active) 0f else 0.55f), shape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Box(Modifier.width(8.dp))
        Text(action.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
