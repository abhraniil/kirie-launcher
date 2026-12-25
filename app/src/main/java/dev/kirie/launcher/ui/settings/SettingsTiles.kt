package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme

/*
 * Tiles two to a row, like Android's quick settings: what is on is lit, so a topic can be read at
 * a glance. In the settings search each becomes an ordinary row, so results read as one list.
 */

private val TileShape = RoundedCornerShape(22.dp)

/** One thing to set: a tile on its topic, an ordinary row in the search. */
internal interface Choice {
    @Composable fun AsRow()
    @Composable fun AsTile(modifier: Modifier)
}

/** Something that is on or off. */
internal class Toggle(
    private val label: String,
    private val icon: ImageVector,
    private val on: Boolean,
    private val note: String = "",
    private val enabled: Boolean = true,
    private val onChange: (Boolean) -> Unit,
) : Choice {
    @Composable
    override fun AsRow() = SwitchRow(label, note, on, enabled, icon, onChange)

    @Composable
    override fun AsTile(modifier: Modifier) {
        val haptics = LocalHapticFeedback.current
        Tile(
            icon, label, under = note, chosen = on, lit = on, enabled = enabled,
            modifier = modifier.clip(TileShape).toggleable(on, enabled = enabled, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            },
        )
    }
}

/** A choice from a longer list. */
internal class Pick<T>(
    private val label: String,
    private val icon: ImageVector,
    private val options: List<T>,
    private val selected: T,
    private val name: (T) -> String,
    /** Under the label in the search, and under the choice's name on the tile. */
    private val note: String = "",
    /** False for a choice that means "nothing", which leaves the icon grey. */
    private val lit: Boolean = true,
    private val optionIcon: ((T) -> ImageVector)? = null,
    private val optionNote: (T) -> String = { "" },
    private val onSelect: (T) -> Unit,
) : Choice {
    @Composable
    override fun AsRow() = PickerRow(label, options, selected, name, onSelect, note, icon = icon, optionIcon = optionIcon, optionNote = optionNote)

    @Composable
    override fun AsTile(modifier: Modifier) {
        var choosing by rememberSaveable(label) { mutableStateOf(false) }
        Tile(
            icon, name(selected), over = label, under = note, lit = lit,
            modifier = modifier.clip(TileShape).clickable(role = Role.DropdownList, onClickLabel = "Change") { choosing = true },
        )
        if (choosing) {
            ChoiceDialog(label, options, selected, name, optionIcon, optionNote, onSelect = { onSelect(it); choosing = false }, onDismiss = { choosing = false })
        }
    }
}

/** Something to do, or to open. */
internal class Action(
    private val label: String,
    private val icon: ImageVector,
    private val note: String = "",
    /** Marks it as the one in use, among others like it. */
    private val chosen: Boolean = false,
    private val onClick: () -> Unit,
) : Choice {
    @Composable
    override fun AsRow() = ActionRow(label, note, onClick, icon = icon)

    @Composable
    override fun AsTile(modifier: Modifier) =
        Tile(icon, label, under = note, chosen = chosen, modifier = modifier.clip(TileShape).clickable(role = Role.Button, onClick = onClick))
}

/** Choices as tiles. [title] and [keywords] are only for the search. */
@Composable
internal fun Choices(title: String, choices: List<Choice>, keywords: String = "") {
    if (LocalSettingsQuery.current.isNotBlank()) Section(title, keywords = keywords) { choices.forEach { it.AsRow() } }
    else TwoUp(choices.map { c -> { modifier -> c.AsTile(modifier) } })
}

/** Two tiles to a row, as tall as each other; one left over takes the whole row. */
@Composable
internal fun TwoUp(tiles: List<@Composable (Modifier) -> Unit>, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun Tile(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    /** A small line over the label: what the tile sets. */
    over: String = "",
    /** A small line under it. */
    under: String = "",
    /** On, or the one in use: the whole tile takes colour. */
    chosen: Boolean = false,
    /** Whether the icon has its colour; it is grey for what is off. */
    lit: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = KirieTheme.colors
    val fill by animateColorAsState(if (chosen) colors.chosen else colors.card, KirieMotion.effects(), label = "tile")
    val plate by animateColorAsState(if (lit) iconColor(icon) else colors.well, KirieMotion.effects(), label = "plate")
    val mark by animateColorAsState(if (lit) Color.White else colors.muted, KirieMotion.effects(), label = "mark")
    val ink = if (chosen) colors.onAccentSoft else colors.ink
    val quiet = if (chosen) colors.onAccentSoft.copy(alpha = 0.8f) else colors.muted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(fill)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .alpha(if (enabled) 1f else 0.45f),
    ) {
        IconPlate(icon, 34.dp, plate, mark)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            if (over.isNotEmpty()) SmallLine(over, quiet)
            Text(
                label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = titleStyle().copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = ink),
            )
            if (under.isNotEmpty()) SmallLine(under, quiet)
        }
    }
}

@Composable
private fun SmallLine(text: String, color: Color) =
    Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis, style = supportingStyle().copy(fontSize = 12.sp, lineHeight = 15.sp, color = color))
