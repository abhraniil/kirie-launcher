package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.rememberGlidingHighlight
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** One tab: its [name] on the bar, its [title] over what the search finds, and its icon, filled while it is chosen. */
internal class TabLabel(val name: String, val title: String, val icon: ImageVector, val chosenIcon: ImageVector)

/** The capsule the tabs float on, and the pill behind the chosen one, which glides from tab to tab. */
private val BAR = RoundedCornerShape(32.dp)
private val MARK = RoundedCornerShape(28.dp)
private val BAR_EDGE = 4.dp
private val BAR_SHADE = Color(0x6614182C)

/**
 * The four tabs, at the end of every settings screen. A tap on the tab that already shows goes back
 * to its closed list, so nothing else on the screen has to lead back.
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
            .padding(horizontal = 20.dp)
            .shadow(10.dp, BAR, ambientColor = BAR_SHADE, spotColor = BAR_SHADE)
            // Nearly solid: what is under it isn't blurred, so it mustn't show through.
            .background(colors.card.copy(alpha = 0.94f), BAR)
            .padding(BAR_EDGE)
            .drawBehind {
                val at = mark.now() ?: Rect(selected.toFloat(), 0f, selected.toFloat(), 0f)
                val tab = size.width / tabs.size
                val left = at.left * tab
                val right = (at.right + 1f) * tab
                drawRoundRect(
                    colors.well,
                    Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - right else left, 0f),
                    Size(right - left, size.height),
                    CornerRadius(size.height / 2),
                )
            }
            .selectableGroup(),
    ) {
        tabs.forEachIndexed { i, tab ->
            val isSelected = i == selected
            val tint by animateColorAsState(if (isSelected) colors.accent else colors.ink, KirieMotion.effects(), label = "tab")
            val press = remember { MutableInteractionSource() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = if (shortScreen()) 52.dp else 56.dp)
                    .clip(MARK)
                    .selectable(selected = isSelected, interactionSource = press, indication = LocalIndication.current, role = Role.Tab) {
                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(i)
                    }
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(if (isSelected) tab.chosenIcon else tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                Text(
                    tab.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, color = tint),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
