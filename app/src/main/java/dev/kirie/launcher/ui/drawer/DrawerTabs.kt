package dev.kirie.launcher.ui.drawer

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.rememberGlidingHighlight
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * The drawer's tabs as tonal chips, on a second line when they need it. The mark of the chosen one
 * glides from chip to chip. The private one carries a lock.
 */
@Composable
internal fun DrawerTabs(tabs: List<DrawerTab>, selected: Int, privateLocked: Boolean, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val rest = LocalDrawerSurfaces.current.well
    // Where each chip is, written when they are laid out and read by the mark.
    val chips = remember(tabs) { mutableStateMapOf<Int, Rect>() }
    val mark = rememberGlidingHighlight(chips[selected], tabs)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 4.dp)
            .drawBehind {
                fun chip(at: Rect, color: Color) = drawRoundRect(color, at.topLeft, at.size, CornerRadius(at.height / 2))
                chips.values.forEach { chip(it, rest) }
                (mark.now() ?: chips[selected])?.let { chip(it, colors.accentSoft) }
            }
            .selectableGroup(),
    ) {
        tabs.forEachIndexed { i, tab ->
            TabChip(
                tab.title, i == selected, locked = if (tab.private) privateLocked else null,
                Modifier.minimumInteractiveComponentSize().onPlaced { chips[i] = it.boundsInParent() },
            ) { onSelect(i) }
        }
    }
}

/** The words of one chip; its shape is drawn behind all of them. [locked] is null for a tab that never locks. */
@Composable
private fun TabChip(title: String, selected: Boolean, locked: Boolean?, modifier: Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    val ink by animateColorAsState(if (selected) colors.onAccentSoft else colors.muted, KirieMotion.effects(), label = "tab")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(KirieShapes.Pill)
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
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ink))
    }
}
