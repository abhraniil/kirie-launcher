package dev.kirie.launcher.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** What dropping an item on one of the targets at the top of the screen does. */
enum class DropAction(val label: String, val icon: ImageVector, val destructive: Boolean) {
    REMOVE("Remove", Icons.Rounded.Close, destructive = true),
    APP_INFO("App info", Icons.Rounded.Info, destructive = false),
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

    /** Below this a drop is meant for the top row of the home screen, which the targets lie over. */
    var bottom = Float.POSITIVE_INFINITY

    fun hit(at: Offset): DropAction? = if (at.y > bottom) null else rects.entries.firstOrNull { it.value.contains(at) }?.key

    internal fun put(action: DropAction, rect: Rect) { rects[action] = rect }

    internal fun clear(action: DropAction) { rects.remove(action) }
}

/**
 * Pixel-style row of drop targets along the top while something is dragged. The target under
 * the finger swells and fills with its colour, with a light tick as the finger arrives on it.
 */
@Composable
fun DropTargetBar(drag: DragController, actions: List<DropAction>, zones: DropZones, modifier: Modifier = Modifier) {
    if (actions.isEmpty()) return
    // Recomposes only when the hovered target changes, not on every finger move.
    val hovered by remember(zones) { derivedStateOf { zones.hit(drag.position) } }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(hovered) { if (hovered != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, KirieMotion.spatial()) }

    // Three targets with an icon and a word each don't fit across every phone, and some fonts are wide.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val screen = LocalWindowInfo.current.containerSize.width
    val fit = remember(actions, density, screen, Brand) {
        with(density) {
            val words = actions.sumOf { measurer.measure(it.label, targetStyle(), maxLines = 1).size.width }.toDp()
            val room = screen.toDp() - 24.dp - words
            when {
                room >= 64.dp * actions.size + 10.dp * (actions.size - 1) -> TargetFit.ROOMY
                room >= 48.dp * actions.size + 6.dp * (actions.size - 1) -> TargetFit.SNUG
                else -> TargetFit.WORDS
            }
        }
    }
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
            .padding(top = 10.dp, start = 12.dp, end = 12.dp)
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * -32.dp.toPx()
            },
        horizontalArrangement = Arrangement.spacedBy(if (fit == TargetFit.ROOMY) 10.dp else 6.dp, Alignment.CenterHorizontally),
    ) {
        actions.forEach { action -> DropTarget(action, hovered == action, zones, fit, Modifier.weight(1f, fill = false)) }
    }
}

/** How much room each target has: on a narrow phone they sit closer, and on the smallest they are words only. */
private enum class TargetFit { ROOMY, SNUG, WORDS }

private fun targetStyle() = TextStyle(fontFamily = Brand, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun DropTarget(action: DropAction, active: Boolean, zones: DropZones, fit: TargetFit, modifier: Modifier = Modifier) {
    DisposableEffect(action, zones) { onDispose { zones.clear(action) } }
    val colors = KirieTheme.colors
    val scheme = MaterialTheme.colorScheme
    val fill = animateColorAsState(
        when {
            !active -> colors.sheet
            action.destructive -> scheme.error
            else -> colors.accent
        },
        KirieMotion.effects(),
        label = "dropFill",
    )
    val content = when {
        active -> if (action.destructive) scheme.onError else colors.onAccent
        action.destructive -> scheme.error
        else -> colors.ink
    }
    val scale = animateFloatAsState(if (active) 1.1f else 1f, KirieMotion.quick(), label = "dropScale")
    // A little slop round each pill, so a quick fling up still lands on it. None under it: the top row is there.
    val slop = with(LocalDensity.current) { 12.dp.toPx() }
    Row(
        modifier
            .onGloballyPositioned { zones.put(action, it.boundsInWindow().let { b -> Rect(b.left - slop, b.top - slop, b.right + slop, b.bottom) }) }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = KirieShapes.Pill
                clip = true
                shadowElevation = 6.dp.toPx()
            }
            .drawBehind { drawRect(fill.value) }
            .heightIn(min = 48.dp)
            .padding(horizontal = if (fit == TargetFit.ROOMY) 18.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (fit != TargetFit.WORDS) Icon(action.icon, contentDescription = null, tint = content, modifier = Modifier.size(if (fit == TargetFit.SNUG) 18.dp else 20.dp))
        Text(
            action.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = targetStyle().copy(color = content),
            modifier = Modifier.padding(start = when (fit) { TargetFit.ROOMY -> 8.dp; TargetFit.SNUG -> 6.dp; TargetFit.WORDS -> 0.dp }),
        )
    }
}
