package dev.kirie.launcher.ui

import dev.kirie.launcher.data.SECOND_DOCK
import androidx.compose.foundation.layout.only
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.util.lerp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.isWidget
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.Landing
import dev.kirie.launcher.ui.common.homeLabelSize
import dev.kirie.launcher.ui.common.rememberDragTilt
import dev.kirie.launcher.ui.home.iconForHeight
import dev.kirie.launcher.ui.home.DropZones
import dev.kirie.launcher.ui.home.PageMap
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.roundToInt

/**
 * Where a drop lands. Icons land in the cell under the finger. Widgets keep the spot where
 * their outline is: their top-left corner, found from where the finger holds them.
 */
internal fun dropTarget(
    payload: DragPayload,
    at: Offset,
    settings: LauncherSettings,
    page: Int,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
): Slot? {
    if (payload.icon != null || gridBounds.isEmpty) return slotAt(at, settings, page, gridBounds, dockBounds, rtl)
    val cellW = gridBounds.width / settings.gridColumns
    val cellH = gridBounds.height / settings.gridRows
    // Probe the centre of the widget's top-left cell (top-right in RTL).
    val left = at.x - payload.grab.x
    val probeX = if (rtl) left + payload.spanX * cellW - cellW / 2 else left + cellW / 2
    val probe = Offset(probeX, at.y - payload.grab.y + cellH / 2)
    val clamped = Offset(
        probe.x.coerceIn(gridBounds.left + 1f, gridBounds.right - 1f),
        probe.y.coerceIn(gridBounds.top + 1f, gridBounds.bottom - 1f),
    )
    return if (at.y >= gridBounds.top && at.y < gridBounds.bottom) slotAt(clamped, settings, page, gridBounds, Rect.Zero, rtl) else null
}

/**
 * With icons placed anywhere, one can sit half over the next cell. A finger on the icon means that
 * icon, not the cell under it: otherwise two would end up on top of each other.
 */
internal fun onNudgedIcon(
    slot: Slot,
    at: Offset,
    payload: DragPayload,
    items: List<HomeItem>,
    settings: LauncherSettings,
    gridBounds: Rect,
    rtl: Boolean,
): Slot {
    if (!settings.freeIcons || payload.icon == null || slot !is Slot.Home) return slot
    val moved = (payload.source as? DragSource.Placed)?.itemId
    var best = slot
    var nearest = Float.MAX_VALUE
    for (item in items) {
        val home = item.slot as? Slot.Home ?: continue
        if (home.page != slot.page || item.id == moved || item.spanX != 1 || item.spanY != 1) continue
        val cell = slotRect(home, settings, gridBounds, Rect.Zero, rtl)
        val x = kotlin.math.abs(at.x - (cell.center.x + item.dx * cell.width)) / cell.width
        val y = kotlin.math.abs(at.y - (cell.center.y + item.dy * cell.height)) / cell.height
        if (x < 0.45f && y < 0.45f && x + y < nearest) {
            nearest = x + y
            best = home
        }
    }
    return best
}

/** What letting go at a spot does: put the item there, or add it to the widget or icon that is there. */
internal enum class DropHint { PLACE, STACK, FOLDER }

/**
 * A [hint], and for a stack the widget it joins, which can be bigger than the one dragged. [at] is set
 * when the item goes somewhere else than right under the finger.
 */
internal data class DropPlan(val hint: DropHint, val onto: HomeItem? = null, val at: Slot? = null)

internal fun dropHintFor(layout: HomeLayout, payload: DragPayload, slot: Slot, columns: Int, rows: Int, liveKeys: Set<String>): DropPlan {
    val moved = (payload.source as? DragSource.Placed)?.let { layout.hostOf(it.itemId) }
    if (moved != null && moved.isWidget) {
        val onto = LayoutOps.stackTarget(layout, moved.id, slot, columns, rows, liveKeys)
        // A full stack takes no more, so it doesn't invite any.
        return if (onto != null && LayoutOps.stack(layout, onto.id, moved) != null) DropPlan(DropHint.STACK, onto) else DropPlan(DropHint.PLACE)
    }
    val under = LayoutOps.occupant(layout, slot, liveKeys, ignoreId = moved?.id)
    // An icon can't share a widget's cells: it goes to the free cell nearest to the finger.
    if (payload.icon != null && slot is Slot.Home && under != null && under.isWidget && (moved == null || under.spanX * under.spanY > 1)) {
        return DropPlan(DropHint.PLACE, at = LayoutOps.nearestFreeCell(layout, slot, columns, rows, liveKeys, ignoreId = moved?.id))
    }
    if (payload.appKey == null) return DropPlan(DropHint.PLACE)
    return DropPlan(if (under is HomeItem.App || under is HomeItem.Folder) DropHint.FOLDER else DropHint.PLACE)
}

/** Where the dragged item will land. */
private data class DropSpot(val rect: Rect, val hint: DropHint)

/** Highlights where the dragged item will land and draws it under the finger, then on its way there. */
@Composable
internal fun DragOverlay(
    drag: DragController,
    settings: LauncherSettings,
    pagerState: PagerState,
    pageMap: PageMap,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
    dropZones: DropZones,
    dropHint: (DragPayload, Slot) -> DropPlan,
    /** Turns the cell under the finger into the one meant, see [onNudgedIcon]. */
    aim: (DragPayload, Slot, Offset) -> Slot,
    /** An open folder is in front of the home screen, so nothing lands there. */
    overFolder: (DragPayload) -> Boolean,
) {
    val payload = drag.payload
    if (payload != null) {
        // The finger moves every frame but the highlighted cell changes rarely: only recompose then.
        // (The floating icon follows the finger in its offset lambda, without recomposing.)
        val spot by remember(payload, settings, pageMap, gridBounds, dockBounds, rtl, dropHint, aim) {
            derivedStateOf {
                // Over a drop target at the top: no cell is highlighted.
                if (overFolder(payload) || dropZones.hit(drag.position) != null) return@derivedStateOf null
                dropTarget(payload, drag.position, settings, pageMap.real(pagerState.currentPage), gridBounds, dockBounds, rtl)?.let { under ->
                    val it = aim(payload, under, drag.position)
                    val plan = dropHint(payload, it)
                    val onto = plan.onto
                    DropSpot(
                        slotRect(onto?.slot ?: plan.at ?: it, settings, gridBounds, dockBounds, rtl, onto?.spanX ?: payload.spanX, onto?.spanY ?: payload.spanY),
                        plan.hint,
                    )
                }
            }
        }
        DropHighlight(payload, spot, gridBounds)
    }
    val carried = payload ?: drag.landing?.payload ?: return
    DraggedItem(carried, drag, settings, gridBounds)
}

/** The spot under the dragged item. It glides from cell to cell, and says "Stack" over a widget that takes it in. */
@Composable
private fun DropHighlight(payload: DragPayload, spot: DropSpot?, gridBounds: Rect) {
    val glide = remember(payload) { Animatable(Rect.Zero, Rect.VectorConverter) }
    LaunchedEffect(spot?.rect) {
        val t = spot?.rect ?: return@LaunchedEffect
        if (glide.value == Rect.Zero) glide.snapTo(t) else glide.animateTo(t, KirieMotion.quick())
    }
    if (spot == null) return
    val colors = KirieTheme.colors
    val stacks = spot.hint == DropHint.STACK
    val fill = animateColorAsState(
        when (spot.hint) {
            DropHint.PLACE -> lerp(Color.White, colors.accent, 0.35f).copy(alpha = 0.32f)
            DropHint.FOLDER -> lerp(Color.White, colors.accent, 0.35f).copy(alpha = 0.55f)
            DropHint.STACK -> colors.accent.copy(alpha = 0.5f)
        },
        KirieMotion.effects(),
        label = "dropSpot",
    )
    val inset = with(LocalDensity.current) { 4.dp.toPx() }
    Box(
        Modifier
            .offset { glide.value.deflate(inset).let { IntOffset(it.left.roundToInt(), it.top.roundToInt()) } }
            .layout { measurable, _ ->
                val r = glide.value.deflate(inset)
                val w = r.width.roundToInt().coerceAtLeast(0)
                val h = r.height.roundToInt().coerceAtLeast(0)
                val p = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { p.place(0, 0) }
            }
            .drawBehind { drawRoundRect(fill.value, cornerRadius = CornerRadius(24.dp.toPx())) },
    )
    if (stacks) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                // Over the dragged widget, which would hide it.
                .zIndex(1f)
                .layout { measurable, _ ->
                    val p = measurable.measure(Constraints())
                    layout(p.width, p.height) {
                        val r = glide.value
                        // Under a widget in the top row, where the drop targets are above it.
                        val y = if (r.top < gridBounds.top + p.height * 1.5f) r.bottom else r.top
                        p.place((r.center.x - p.width / 2).roundToInt(), (y - p.height / 2).roundToInt())
                    }
                }
                .shadow(8.dp, KirieShapes.Pill)
                .background(colors.accent, KirieShapes.Pill)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Icon(Icons.Rounded.Layers, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(20.dp))
            Text(
                "Stack",
                maxLines = 1,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onAccent),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/**
 * The picture of the item being dragged. Picking it up lifts it a little; once let go it glides
 * from the finger to its place (the item itself stays hidden until then, see [Landing]), or
 * shrinks into the icon or folder it was dropped on.
 */
@Composable
private fun DraggedItem(payload: DragPayload, drag: DragController, settings: LauncherSettings, gridBounds: Rect) {
    val density = LocalDensity.current
    val landing = drag.landing
    val asIcon = payload.icon != null
    val lift = remember(payload) { Animatable(1f) }
    LaunchedEffect(payload) { lift.animateTo(if (asIcon) 1.15f else 1.04f, KirieMotion.quick()) }
    val glide = remember(payload) { Animatable(0f) }
    LaunchedEffect(landing) {
        if (landing == null) return@LaunchedEffect
        glide.animateTo(1f, KirieMotion.spatial())
        drag.landed()
    }

    // The wider a widget is, the further its ends would swing.
    val tilt = rememberDragTilt(drag, payload, most = if (asIcon) 14f else 10f / payload.spanX.coerceAtLeast(2))

    // As large as it is on the page.
    val cellIcon = with(density) {
        val label = if (settings.showHomeLabels) homeLabelSize(settings.labelSize.sp.sp).toDp() * 1.3f else 0.dp
        if (gridBounds.isEmpty) settings.iconSizeDp.dp else iconForHeight(settings.iconSizeDp.dp, (gridBounds.height / settings.gridRows).toDp(), label)
    }
    val size = if (asIcon) DpSize(cellIcon, cellIcon) else with(density) {
        DpSize(
            (gridBounds.width / settings.gridColumns * payload.spanX).toDp(),
            (gridBounds.height / settings.gridRows * payload.spanY).toDp(),
        )
    }
    // Held where the finger grabbed it; an icon by its middle.
    val hold = if (asIcon) with(density) { (cellIcon / 2).toPx() }.let { Offset(it, it) } else payload.grab
    // An icon rests a little above the middle of its cell when there is a name under it.
    val labelled = landing != null && (if (landing.slot is Slot.Dock) settings.showDockLabels else settings.showHomeLabels)
    val labelRoom = if (labelled) with(density) { 2.dp.toPx() + homeLabelSize(settings.labelSize.sp.sp).toPx() * 0.6f } else 0f
    val rest = when {
        landing == null -> Offset.Zero
        asIcon -> landing.to.center - hold - Offset(0f, labelRoom)
        else -> landing.to.topLeft
    }
    val moving = Modifier
        .offset {
            val held = drag.position - hold
            val at = if (landing == null) held else lerp(held, rest, glide.value)
            IntOffset(at.x.roundToInt(), at.y.roundToInt())
        }
        .size(size)
        .graphicsLayer {
            val t = glide.value
            val scale = lift.value + ((if (landing?.joins == true) 0.4f else 1f) - lift.value) * t
            scaleX = scale
            scaleY = scale
            rotationZ = tilt.floatValue * (1f - t).coerceIn(0f, 1f)
            // It hangs from the finger, and lands round its own middle.
            if (!asIcon && !this.size.isEmpty()) {
                transformOrigin = TransformOrigin(
                    lerp((payload.grab.x / this.size.width).coerceIn(0f, 1f), 0.5f, t.coerceIn(0f, 1f)),
                    lerp((payload.grab.y / this.size.height).coerceIn(0f, 1f), 0.5f, t.coerceIn(0f, 1f)),
                )
            }
            if (landing?.joins == true) alpha = (1f - t * t).coerceIn(0f, 1f)
            if (asIcon) {
                shadowElevation = 12.dp.toPx() * ((lift.value - 1f) / 0.15f * (1f - t)).coerceIn(0f, 1f)
                shape = RoundedCornerShape(30)
                clip = false
            }
        }
    val preview = payload.preview
    when {
        preview != null -> Box(moving.drawBehind { drawLayer(preview) })
        payload.icon != null -> Image(payload.icon, contentDescription = null, modifier = moving)
        // A widget without a picture: a plain block of its size.
        !gridBounds.isEmpty -> Box(moving.padding(4.dp).background(KirieTheme.colors.sheet.copy(alpha = 0.6f), KirieShapes.Card))
    }
}

/** Which slot is under [at] (window coordinates), or null if it's outside the grid and dock. */
internal fun slotAt(
    at: Offset,
    settings: LauncherSettings,
    page: Int,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
): Slot? {
    if (settings.dockSlots > 0 && !dockBounds.isEmpty && dockBounds.contains(at)) {
        var i = ((at.x - dockBounds.left) / (dockBounds.width / settings.dockSlots)).toInt()
            .coerceIn(0, settings.dockSlots - 1)
        if (rtl) i = settings.dockSlots - 1 - i
        // With a second row, it is the upper half.
        return Slot.Dock(if (settings.secondDock && at.y < dockBounds.center.y) SECOND_DOCK + i else i)
    }
    // At the very edge of the screen, where a page turns, it still means the nearest column.
    if (!gridBounds.isEmpty && at.y >= gridBounds.top && at.y < gridBounds.bottom) {
        var x = ((at.x - gridBounds.left) / (gridBounds.width / settings.gridColumns)).toInt()
            .coerceIn(0, settings.gridColumns - 1)
        val y = ((at.y - gridBounds.top) / (gridBounds.height / settings.gridRows)).toInt()
            .coerceIn(0, settings.gridRows - 1)
        if (rtl) x = settings.gridColumns - 1 - x
        return Slot.Home(page, x, y)
    }
    return null
}

/** The on-screen rectangle of [slot] on the current page or dock. */
internal fun slotRect(
    slot: Slot,
    settings: LauncherSettings,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
    spanX: Int = 1,
    spanY: Int = 1,
): Rect =
    when (slot) {
        is Slot.Dock -> {
            val w = dockBounds.width / settings.dockSlots
            val place = slot.index % SECOND_DOCK
            val i = if (rtl) settings.dockSlots - 1 - place else place
            val h = if (settings.secondDock) dockBounds.height / 2 else dockBounds.height
            val top = if (settings.secondDock && slot.index < SECOND_DOCK) dockBounds.top + h else dockBounds.top
            Rect(dockBounds.left + i * w, top, dockBounds.left + (i + 1) * w, top + h)
        }
        is Slot.Home -> {
            val w = gridBounds.width / settings.gridColumns
            val h = gridBounds.height / settings.gridRows
            // Widgets are pulled inside the grid when dropped near an edge; show the same.
            val sx = spanX.coerceAtMost(settings.gridColumns)
            val sy = spanY.coerceAtMost(settings.gridRows)
            val cx = slot.x.coerceAtMost(settings.gridColumns - sx)
            val cy = slot.y.coerceAtMost(settings.gridRows - sy)
            val x = if (rtl) settings.gridColumns - cx - sx else cx
            Rect(gridBounds.left + x * w, gridBounds.top + cy * h, gridBounds.left + (x + sx) * w, gridBounds.top + (cy + sy) * h)
        }
    }
