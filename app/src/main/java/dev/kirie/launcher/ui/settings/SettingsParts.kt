package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/*
 * The building blocks of a settings page: a section is a small heading over a group of rows, and
 * every row is a tile of its own, 2dp from the next, with big corners at the ends of the group.
 * The controls that sit on rows are in SettingsControls.kt.
 */

private val TILE_GAP = 2.dp
private val ROW_HEIGHT = 52.dp

/** Tile corners by place in the group: only, first, middle, last. */
private val TileOnly = RoundedCornerShape(24.dp)
private val TileFirst = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val TileMiddle = RoundedCornerShape(6.dp)
private val TileLast = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

/** Marks a group's direct child as a setting row, so a search counts and shows only real rows. */
private const val ROW_TAG = "setting-row"

/** The title of the settings page being shown, or null on a tab or in the search results. */
internal val LocalPageTitle = compositionLocalOf<String?> { null }

/**
 * A heading, its rows as grouped tiles, and an optional [note] under them.
 *
 * While searching, a section whose title (or [keywords]) matches shows whole. Otherwise only its
 * matching rows show, and the section disappears when there are none.
 */
@Composable
internal fun Section(title: String, note: String? = null, keywords: String = "", rows: @Composable () -> Unit) {
    val query = LocalSettingsQuery.current
    val searching = query.isNotBlank()
    val whole = searching && settingMatches(query, title, keywords)
    val filtering = searching && !whole
    var visibleRows by remember { mutableIntStateOf(0) }
    val visible = !filtering || visibleRows > 0

    val key = remember { Any() }
    val hits = LocalSearchHits.current
    if (hits != null) {
        DisposableEffect(hits, whole) {
            if (whole) hits.report(key, 1)
            onDispose { hits.forget(key) }
        }
    }

    // On a page whose section has the page's own name, the big title already says it.
    if (visible && title != LocalPageTitle.current) GroupLabel(title) else if (!searching) Spacer(Modifier.height(14.dp))
    CompositionLocalProvider(
        LocalSettingsQuery provides if (whole) "" else query,
        LocalSectionTitle provides "$title $keywords",
    ) {
        TileGroup(filtering, visible, { found -> visibleRows = found; hits?.report(key, found) }, rows)
    }
    if (!filtering && !note.isNullOrEmpty()) NoteText(note)
}

/** Rows as grouped tiles with no heading of their own. */
@Composable
internal fun Tiles(modifier: Modifier = Modifier, rows: @Composable () -> Unit) {
    Box(modifier) { TileGroup(filtering = false, visible = true, onVisibleRows = {}, rows = rows) }
}

/** The small accent heading over a group. */
@Composable
internal fun GroupLabel(text: String) {
    Text(
        text,
        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, color = KirieTheme.colors.accent),
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
            .semantics { heading() },
    )
}

/**
 * Stacks rows with a small gap and rounds each by its place in the group. Rows that draw nothing
 * take no space, so the corners always follow the rows that show.
 */
@Composable
private fun TileGroup(
    /** Searching: only setting rows count, and anything else in the group is left out. */
    filtering: Boolean,
    /** Searching: whether any row matched (known from the previous layout). */
    visible: Boolean,
    onVisibleRows: (Int) -> Unit,
    rows: @Composable () -> Unit,
) {
    val reportRows by rememberUpdatedState(onVisibleRows)
    Layout(content = rows, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val inner = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
        val shown = measurables.mapNotNull { m ->
            val placeable = m.measure(inner)
            placeable.takeIf { it.height > 0 && (!filtering || m.layoutId == ROW_TAG) }
        }
        if (filtering) reportRows(shown.size)
        val gap = TILE_GAP.roundToPx()
        // With no match the group takes no space, but its rows stay composed so that a change in
        // the search can bring them back.
        val height = if (visible && shown.isNotEmpty()) shown.sumOf { it.height } + gap * (shown.size - 1) else 0
        layout(constraints.maxWidth, height) {
            if (!visible) return@layout
            var y = 0
            shown.forEachIndexed { i, placeable ->
                val corners = when {
                    shown.size == 1 -> TileOnly
                    i == 0 -> TileFirst
                    i == shown.lastIndex -> TileLast
                    else -> TileMiddle
                }
                placeable.placeWithLayer(0, y) {
                    shape = corners
                    clip = true
                }
                y += placeable.height + gap
            }
        }
    }
}

/** A short muted note under a group. */
@Composable
internal fun NoteText(text: String) {
    Text(text, style = supportingStyle(), modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
}

@Composable
internal fun titleStyle() =
    TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp, color = KirieTheme.colors.ink)

@Composable
internal fun supportingStyle() =
    TextStyle(fontFamily = Brand, fontSize = 13.5.sp, lineHeight = 18.5.sp, color = KirieTheme.colors.muted)

/** True when the row should show for the current search. */
@Composable
private fun rowMatches(label: String, description: String): Boolean {
    val query = LocalSettingsQuery.current
    return query.isBlank() || settingMatches(query, LocalSectionTitle.current, label, description)
}

/** A row's icon on its tonal circle. */
@Composable
internal fun IconPlate(icon: ImageVector) {
    val colors = KirieTheme.colors
    Box(Modifier.size(32.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(18.dp))
    }
}

/** A row's name, its chosen [value] in the accent colour, and a supporting line. */
@Composable
internal fun RowText(label: String, description: String, modifier: Modifier = Modifier, value: String = "", labelColor: Color? = null) {
    val colors = KirieTheme.colors
    Column(modifier) {
        Text(label, style = titleStyle().copy(color = labelColor ?: colors.ink))
        if (value.isNotEmpty()) {
            Text(
                value,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = supportingStyle().copy(color = colors.accent, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (description.isNotEmpty()) Text(description, style = supportingStyle(), modifier = Modifier.padding(top = 2.dp))
    }
}

/** The shared row: an icon, the text, and a control on the right. [modifier] makes the tile tappable. */
@Composable
internal fun SettingRow(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    value: String = "",
    labelColor: Color? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (!rowMatches(label, description)) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .layoutId(ROW_TAG)
            .background(KirieTheme.colors.card)
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .alpha(if (enabled) 1f else 0.45f),
    ) {
        if (icon != null) {
            IconPlate(icon)
            Spacer(Modifier.width(14.dp))
        }
        RowText(label, description, Modifier.weight(1f), value, labelColor)
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** A tile for a control that needs the whole width (a slider, segments, swatches). */
@Composable
internal fun BlockRow(label: String, description: String = "", content: @Composable () -> Unit) {
    if (!rowMatches(label, description)) return
    Column(
        Modifier
            .layoutId(ROW_TAG)
            .background(KirieTheme.colors.card)
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

/**
 * A row that opens something inside Kirie or runs an action. [value] (such as "2 hidden") shows
 * under the label.
 */
@Composable
internal fun ActionRow(label: String, description: String = "", onClick: () -> Unit, value: String = "", danger: Boolean = false, icon: ImageVector? = null) {
    SettingRow(
        label,
        description,
        Modifier.clickable(role = Role.Button, onClick = onClick),
        value = value,
        labelColor = if (danger) KirieTheme.colors.accent else null,
        icon = icon,
    )
}

/** A row that opens a screen outside Kirie, marked with an out-arrow. */
@Composable
internal fun LinkRow(label: String, description: String = "", warn: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    SettingRow(
        label,
        description,
        Modifier.clickable(role = Role.Button, onClick = onClick),
        labelColor = if (warn) colors.accent else null,
        icon = icon,
    ) {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
    }
}
