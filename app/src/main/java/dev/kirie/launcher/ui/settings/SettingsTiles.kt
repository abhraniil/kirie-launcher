package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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

/** Something that is on or off. */
internal class Toggle(
    val label: String,
    val icon: ImageVector,
    val on: Boolean,
    val note: String = "",
    val enabled: Boolean = true,
    val onChange: (Boolean) -> Unit,
)

/** A choice from a longer list. */
internal class Pick<T>(
    private val label: String,
    private val icon: ImageVector,
    private val options: List<T>,
    private val selected: T,
    private val name: (T) -> String,
    /** Under the label in the search, and instead of the choice's name on the tile. */
    private val note: String = "",
    /** False for a choice that means "nothing", which leaves the tile unlit. */
    private val lit: Boolean = true,
    private val optionIcon: ((T) -> ImageVector)? = null,
    private val optionNote: (T) -> String = { "" },
    private val onSelect: (T) -> Unit,
) {
    @Composable
    fun AsRow() = PickerRow(label, options, selected, name, onSelect, note, icon = icon, optionIcon = optionIcon, optionNote = optionNote)

    @Composable
    fun AsTile(modifier: Modifier) {
        var choosing by rememberSaveable(label) { mutableStateOf(false) }
        Tile(
            icon, name(selected), over = label, lit = false, plate = lit,
            modifier = modifier.clip(TileShape).clickable(role = Role.DropdownList, onClickLabel = "Change") { choosing = true },
            under = note,
        )
        if (choosing) {
            ChoiceDialog(label, options, selected, name, optionIcon, optionNote, onSelect = { onSelect(it); choosing = false }, onDismiss = { choosing = false })
        }
    }
}

/** Toggles as tiles. [title] and [keywords] are only for the search. */
@Composable
internal fun Toggles(title: String, vararg toggles: Toggle, keywords: String = "") {
    if (LocalSettingsQuery.current.isNotBlank()) {
        Section(title, keywords = keywords) {
            toggles.forEach { SwitchRow(it.label, it.note, it.on, it.enabled, it.icon, it.onChange) }
        }
        return
    }
    val haptics = LocalHapticFeedback.current
    TwoUp(
        toggles.map { t ->
            { modifier ->
                Tile(
                    t.icon, t.label, under = t.note, lit = t.on, enabled = t.enabled,
                    modifier = modifier.clip(TileShape).toggleable(t.on, enabled = t.enabled, role = Role.Switch) { on ->
                        haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                        t.onChange(on)
                    },
                )
            }
        },
    )
}

/** Picks as tiles. [title] and [keywords] are only for the search. */
@Composable
internal fun Picks(title: String, picks: List<Pick<*>>, keywords: String = "") {
    if (LocalSettingsQuery.current.isNotBlank()) Section(title, keywords = keywords) { picks.forEach { it.AsRow() } }
    else TwoUp(picks.map { p -> { modifier -> p.AsTile(modifier) } })
}

/** A tile that only opens something, for the list of topics in the search. */
@Composable
internal fun TopicTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) =
    Tile(icon, label, modifier = modifier.clip(TileShape).clickable(role = Role.Button, onClick = onClick))

/** Two tiles to a row, as tall as each other; one left over takes the whole row. */
@Composable
internal fun TwoUp(tiles: List<@Composable (Modifier) -> Unit>, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    lit: Boolean = false,
    /** Colours only the icon, for a tile that has a value rather than being on. */
    plate: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = KirieTheme.colors
    val fill by animateColorAsState(if (lit) colors.chosen else colors.card, KirieMotion.effects(), label = "tile")
    val disc by animateColorAsState(if (lit) colors.accent else if (plate) colors.accentSoft else colors.well, KirieMotion.effects(), label = "disc")
    val mark by animateColorAsState(if (lit) colors.onAccent else if (plate) colors.onAccentSoft else colors.muted, KirieMotion.effects(), label = "mark")
    val ink = if (lit) colors.onAccentSoft else colors.ink
    val quiet = if (lit) colors.onAccentSoft.copy(alpha = 0.8f) else colors.muted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(fill)
            .heightIn(min = 62.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .alpha(if (enabled) 1f else 0.45f),
    ) {
        Box(Modifier.size(36.dp).background(disc, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = mark, modifier = Modifier.size(20.dp))
        }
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
