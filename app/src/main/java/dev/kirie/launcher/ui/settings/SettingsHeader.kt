package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** A back arrow, the title and actions in one bar. It never moves, so neither does what's under it. */
@Composable
internal fun SettingsHeader(title: String, backLabel: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp),
    ) {
        BackButton(backLabel, onBack)
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp, color = KirieTheme.colors.ink),
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
        )
        actions()
    }
}

@Composable
internal fun BackButton(label: String, onClick: () -> Unit) {
    IconButton(onClick) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = label, tint = KirieTheme.colors.ink, modifier = Modifier.size(24.dp))
    }
}

/** One tab: its name and icon. */
internal class TabLabel(val name: String, val icon: ImageVector)

/** The tabs on one tonal bar; a soft pill springs to the chosen one. */
@Composable
internal fun TabBar(tabs: List<TabLabel>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    val pill = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { pill.animateTo(selected.toFloat(), KirieMotion.spatial()) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(KirieShapes.Card)
            .background(colors.card)
            .padding(4.dp)
            .drawBehind {
                val cell = size.width / tabs.size
                drawRoundRect(colors.chosen, Offset(pill.value * cell, 0f), Size(cell, size.height), CornerRadius(20.dp.toPx()))
            }
            .selectableGroup(),
    ) {
        tabs.forEachIndexed { i, tab ->
            val isSelected = i == selected
            val tint by animateColorAsState(if (isSelected) colors.onAccentSoft else colors.muted, KirieMotion.effects(), label = "tab")
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(KirieShapes.Inner)
                    .selectable(selected = isSelected, role = Role.Tab) {
                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(i)
                    }
                    .padding(vertical = 4.dp),
            ) {
                Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Text(
                    tab.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp, color = tint),
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}
