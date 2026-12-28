package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.rememberGlidingHighlight
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** One tab: its [name] on the bar, its [title] on its front page, and its icon, filled while it is chosen. */
internal class TabLabel(val name: String, val title: String, val icon: ImageVector, val chosenIcon: ImageVector)

/** The pill behind the chosen tab's icon, which glides from tab to tab. */
private val MARK_WIDTH = 56.dp
private val MARK_HEIGHT = 30.dp
private val MARK_TOP = 5.dp

/**
 * The four tabs, at the end of every settings screen. A tap on the tab that already shows goes back
 * to its front page, so nothing else on the screen has to lead back.
 */
@Composable
internal fun NavBar(tabs: List<TabLabel>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    // In tabs, not pixels, so a new width doesn't set it sliding.
    val mark = rememberGlidingHighlight(Rect(selected.toFloat(), 0f, selected.toFloat(), 0f))
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .drawBehind {
                val at = mark.now() ?: Rect(selected.toFloat(), 0f, selected.toFloat(), 0f)
                val tab = size.width / tabs.size
                val half = MARK_WIDTH.toPx() / 2
                val left = (at.left + 0.5f) * tab - half
                val right = (at.right + 0.5f) * tab + half
                drawRoundRect(
                    colors.accentSoft,
                    Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - right else left, MARK_TOP.toPx()),
                    Size(right - left, MARK_HEIGHT.toPx()),
                    CornerRadius(MARK_HEIGHT.toPx() / 2),
                )
            }
            .selectableGroup(),
    ) {
        tabs.forEachIndexed { i, tab ->
            val isSelected = i == selected
            val tint by animateColorAsState(if (isSelected) colors.accent else colors.muted, KirieMotion.effects(), label = "tab")
            val press = remember { MutableInteractionSource() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 60.dp)
                    .clip(KirieShapes.Inner)
                    .selectable(selected = isSelected, interactionSource = press, indication = null, role = Role.Tab) {
                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(i)
                    }
                    .padding(top = MARK_TOP, bottom = 4.dp),
            ) {
                // The touch shows in the shape of the mark, so it doesn't cover it as it glides in.
                Box(Modifier.size(MARK_WIDTH, MARK_HEIGHT).clip(CircleShape).indication(press, LocalIndication.current), contentAlignment = Alignment.Center) {
                    Icon(if (isSelected) tab.chosenIcon else tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                }
                Text(
                    tab.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, color = tint),
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

/** The way into each topic of a tab: a line icon in its own colour over its name, in even rows. */
@Composable
internal fun TopicTiles(topics: List<SettingsTopic>, onOpen: (SettingsTopic) -> Unit) {
    val colors = KirieTheme.colors
    val perRow = if (topics.size > 6 && !largeText()) 4 else 3
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        topics.chunked(perRow).forEach { row ->
            Row {
                row.forEach { topic ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .clip(KirieShapes.Card)
                            .clickable(role = Role.Button) { onOpen(topic) }
                            .padding(horizontal = 2.dp, vertical = 8.dp),
                    ) {
                        Icon(topic.icon, contentDescription = null, tint = topic.hue.color, modifier = Modifier.size(27.dp))
                        Text(
                            topic.title,
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp, color = colors.ink),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
