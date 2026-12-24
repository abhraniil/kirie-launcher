package dev.kirie.launcher.ui.drawer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** The drawer's tabs as a row of tonal chips. The private one carries a lock. */
@Composable
internal fun DrawerTabs(tabs: List<DrawerTab>, selected: Int, privateLocked: Boolean, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState()
    // Bring a chip that is cut off at the edge fully into view when it is chosen.
    LaunchedEffect(selected) {
        val info = state.layoutInfo
        val chip = info.visibleItemsInfo.firstOrNull { it.index == selected }
        val whole = chip != null && chip.offset >= 0 && chip.offset + chip.size <= info.viewportEndOffset - info.afterContentPadding
        if (!whole) state.animateScrollToItem(selected)
    }
    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.padding(bottom = 4.dp).selectableGroup(),
    ) {
        items(tabs.size) { i ->
            val tab = tabs[i]
            TabChip(tab.title, i == selected, locked = if (tab.private) privateLocked else null) { onSelect(i) }
        }
    }
}

/** [locked] is null for a tab that never locks. */
@Composable
private fun TabChip(title: String, selected: Boolean, locked: Boolean?, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    val rest = LocalDrawerSurfaces.current.well
    val ink = if (selected) colors.onAccentSoft else colors.muted
    // Read while drawing only, so the change of chip doesn't recompose.
    val filled = animateFloatAsState(if (selected) 1f else 0f, KirieMotion.quick(), label = "tab")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                val scale = 0.95f + 0.05f * filled.value
                scaleX = scale
                scaleY = scale
            }
            .clip(KirieShapes.Pill)
            .drawBehind { drawRect(lerp(rest, colors.accentSoft, filled.value.coerceIn(0f, 1f))) }
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp),
    ) {
        if (locked != null) {
            Icon(
                if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = if (locked) "Locked" else "Unlocked",
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(title, maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ink))
    }
}
