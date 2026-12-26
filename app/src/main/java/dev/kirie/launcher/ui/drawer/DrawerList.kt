package dev.kirie.launcher.ui.drawer

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DrawerIconSize
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.abs

/** How an app is laid out: beside its name, as a grid cell, or as a cell on a card. */
internal enum class CellKind { ROW, GRID, CARD }

internal fun drawerIconDp(settings: LauncherSettings): Dp =
    (if (settings.drawerIconSize == DrawerIconSize.SAME) settings.iconSizeDp else settings.drawerIconSize.dp).dp

@Composable
internal fun SectionLabel(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = KirieTheme.colors.accent),
        modifier = modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** A big letter above the apps that start with it. */
@Composable
internal fun LetterLabel(letter: String) {
    Text(
        letter,
        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = KirieTheme.colors.accent),
        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 4.dp).semantics { heading() },
    )
}

/** The suggested apps in one row, on a card that sets them apart from the full list. */
@Composable
internal fun SuggestedCard(apps: List<AppInfo>, columns: Int, modifier: Modifier = Modifier, cell: @Composable (AppInfo, Modifier) -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(KirieShapes.Card)
            .background(LocalDrawerSurfaces.current.card)
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Text(
            "Suggested",
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = KirieTheme.colors.accent),
            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp).semantics { heading() },
        )
        CellRow(apps, columns, cell)
    }
}

/** Up to [columns] apps side by side; missing ones leave their space empty. */
@Composable
private fun CellRow(apps: List<AppInfo>, columns: Int, cell: @Composable (AppInfo, Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        apps.take(columns).forEach { cell(it, Modifier.weight(1f)) }
        repeat(columns - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** "Nothing found" or an empty tab: an icon and a line or two in the middle. */
@Composable
internal fun EmptyState(message: Entry.Message, searching: Boolean, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
    ) {
        Box(Modifier.size(72.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (searching) Icons.Rounded.SearchOff else Icons.Rounded.Apps, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(32.dp))
        }
        Text(
            message.title,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp, color = colors.ink),
            modifier = Modifier.padding(top = 16.dp),
        )
        if (message.hint != null) {
            Text(
                message.hint,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Brand, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * The paged drawer: apps in pages of whole rows, swiped sideways, with dots under them and an
 * optional card of suggestions above. Pull down to close.
 */
@Composable
internal fun PagedApps(
    entries: List<Entry>,
    suggested: List<AppInfo>,
    settings: LauncherSettings,
    shown: Boolean,
    appCell: @Composable (AppInfo, Modifier, CellKind) -> Unit,
    folderCell: @Composable (Entry.Folder, Modifier) -> Unit,
    onPullDown: () -> Unit,
    onDragStart: () -> Boolean,
) {
    val columns = settings.drawerColumns
    val cells = remember(entries) { entries.filter { it is Entry.App || it is Entry.Folder } }
    val message = entries.firstOrNull { it is Entry.Message } as? Entry.Message
    val closeDistance = with(LocalDensity.current) { 96.dp.toPx() }
    val currentPullDown by rememberUpdatedState(onPullDown)
    val currentDragStart by rememberUpdatedState(onDragStart)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(closeDistance) {
                var pulled = 0f
                detectVerticalDragGestures(
                    // A drag that puts the keyboard away doesn't also close the drawer.
                    onDragStart = { pulled = if (currentDragStart()) Float.NEGATIVE_INFINITY else 0f },
                    onVerticalDrag = { _, dy ->
                        pulled += dy
                        if (pulled > closeDistance) {
                            pulled = Float.NEGATIVE_INFINITY
                            currentPullDown()
                        }
                    },
                )
            },
    ) {
        if (entries.any { it is Entry.Loading }) {
            LoadingSkeleton(columns, drawerIconDp(settings), list = false)
        } else if (message != null) {
            EmptyState(message, searching = false)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // The names grow with the phone's font size, so the rows have to as well.
            val labelHeight = if (settings.drawerLabels) with(LocalDensity.current) { (settings.labelSize.sp * 1.5f).sp.toDp() } + 4.dp else 0.dp
            val cellHeight = drawerIconDp(settings) + labelHeight + 8.dp + rowSpacing(settings) * 2
            val room = maxHeight - DOTS_HEIGHT
            val rows = (room / cellHeight).toInt().coerceAtLeast(1)
            // What is left over is shared out, so the rows fill the page evenly.
            val rowHeight = maxOf(cellHeight, room / rows)
            // Suggestions take the top row of the first page only.
            val suggestions = if (rows > 1) suggested else emptyList()
            val firstRows = if (suggestions.isNotEmpty()) rows - 1 else rows
            val pages = remember(cells, rows, columns, firstRows) {
                val first = cells.take(firstRows * columns)
                (listOf(first) + cells.drop(firstRows * columns).chunked(rows * columns)).filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }
            }
            val state = rememberPagerState { pages.size }
            LaunchedEffect(shown) { if (!shown) state.scrollToPage(0) }
            Column(Modifier.fillMaxSize()) {
                HorizontalPager(state = state, modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { p ->
                    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                        if (p == 0 && suggestions.isNotEmpty()) {
                            Box(
                                Modifier
                                    .height(rowHeight)
                                    .padding(vertical = 2.dp)
                                    .clip(KirieShapes.Card)
                                    .background(LocalDrawerSurfaces.current.card)
                                    .semantics { contentDescription = "Suggested" },
                                contentAlignment = Alignment.Center,
                            ) { CellRow(suggestions, columns) { app, m -> appCell(app, m, CellKind.CARD) } }
                        }
                        pages.getOrElse(p) { emptyList() }.chunked(columns).forEach { row ->
                            Row(Modifier.height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                                row.forEach { entry ->
                                    when (entry) {
                                        is Entry.App -> appCell(entry.app, Modifier.weight(1f), CellKind.GRID)
                                        is Entry.Folder -> folderCell(entry, Modifier.weight(1f))
                                        else -> Spacer(Modifier.weight(1f))
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(DOTS_HEIGHT), contentAlignment = Alignment.Center) {
                    if (pages.size > 1) PageDots(state, pages.size)
                }
            }
        }
    }
}

private val DOTS_HEIGHT = 28.dp

/** Space above and below each app in the grid. */
internal fun rowSpacing(settings: LauncherSettings): Dp = settings.drawerSpacing.dp.dp + 2.dp

/** Page dots; the current one is a pill that slides along with the finger. */
@Composable
private fun PageDots(state: PagerState, count: Int) {
    val colors = KirieTheme.colors
    val dot = 6.dp
    val gap = 8.dp
    val stretch = 14.dp
    Canvas(
        Modifier
            .width(dot * count + gap * (count - 1) + stretch)
            .height(dot)
            .semantics { contentDescription = "Page ${state.currentPage + 1} of $count" },
    ) {
        val at = state.currentPage + state.currentPageOffsetFraction
        var x = 0f
        repeat(count) { i ->
            val near = (1f - abs(at - i)).coerceIn(0f, 1f)
            val width = dot.toPx() + stretch.toPx() * near
            drawRoundRect(
                color = lerp(colors.muted.copy(alpha = 0.4f), colors.accent, near),
                topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x - width else x, 0f),
                size = Size(width, size.height),
                cornerRadius = CornerRadius(size.height / 2f),
            )
            x += width + gap.toPx()
        }
    }
}

/**
 * Placeholder icons (and name bars) that breathe softly while the app list loads on first
 * start, the way Pixel and Play show skeletons rather than a "Loading…" line.
 */
@Composable
internal fun LoadingSkeleton(columns: Int, iconSize: Dp, list: Boolean) {
    val well = LocalDrawerSurfaces.current.well
    val pulse = rememberInfiniteTransition(label = "skeleton")
    val alpha = pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    val rows = if (list) 8 else 4
    Column(
        verticalArrangement = Arrangement.spacedBy(if (list) 20.dp else 22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .graphicsLayer { this.alpha = alpha.value }
            .semantics { contentDescription = "Loading apps" },
    ) {
        repeat(rows) { r ->
            Row(Modifier.fillMaxWidth()) {
                repeat(columns) { c ->
                    if (list) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Box(Modifier.size(iconSize).background(well, CircleShape))
                            Spacer(Modifier.width(16.dp))
                            // Varying widths, so it reads as names rather than a table.
                            Box(Modifier.fillMaxWidth(0.35f + 0.08f * ((r * 3) % 5)).height(12.dp).background(well, CircleShape))
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(iconSize).background(well, RoundedCornerShape(iconSize * 0.3f)))
                            Box(
                                Modifier
                                    .padding(top = 8.dp)
                                    .width(iconSize * (0.6f + 0.1f * ((r + c) % 3)))
                                    .height(8.dp)
                                    .background(well, CircleShape),
                            )
                        }
                    }
                }
            }
        }
    }
}
