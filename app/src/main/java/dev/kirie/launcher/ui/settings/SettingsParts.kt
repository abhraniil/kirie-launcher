package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/*
 * The building blocks of a settings page: rows straight on the page, with room round them and no
 * cards, and a small heading over a group where a page has more than one. The controls that sit on
 * rows are in SettingsControls.kt.
 */

private val ROW_HEIGHT = 52.dp

/** Marks a group's direct child as a setting row, so a search counts and shows only real rows. */
private const val ROW_TAG = "setting-row"

/** The title of the settings page being shown, or null in the search results. */
internal val LocalPageTitle = compositionLocalOf<String?> { null }

/**
 * A heading, its rows, and an optional [note] under them.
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

    // On a page whose section has the page's own name, its title already says it.
    if (visible && title != LocalPageTitle.current) GroupLabel(if (hits != null) "${LocalTabTitle.current} · $title" else title)
    CompositionLocalProvider(
        LocalSettingsQuery provides if (whole) "" else query,
        LocalSectionTitle provides "$title $keywords",
    ) {
        RowGroup(filtering, visible, { found -> visibleRows = found; hits?.report(key, found) }, rows)
    }
    if (!filtering && !note.isNullOrEmpty()) NoteText(note)
}

/** The small heading over a group. */
@Composable
internal fun GroupLabel(text: String) {
    Text(
        text,
        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, color = KirieTheme.colors.muted),
        modifier = Modifier
            .padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** Stacks rows, and counts and shows only the matching ones while searching. */
@Composable
private fun RowGroup(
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
        // With no match the group takes no space, but its rows stay composed so that a change in
        // the search can bring them back.
        layout(constraints.maxWidth, if (visible) shown.sumOf { it.height } else 0) {
            if (!visible) return@layout
            var y = 0
            shown.forEach { placeable ->
                placeable.place(0, y)
                y += placeable.height
            }
        }
    }
}

/** A short muted note under a group. */
@Composable
internal fun NoteText(text: String) {
    Text(text, style = supportingStyle(), modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))
}

@Composable
internal fun titleStyle() =
    TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp, color = KirieTheme.colors.ink)

@Composable
internal fun supportingStyle() =
    TextStyle(fontFamily = Brand, fontSize = 13.5.sp, lineHeight = 18.5.sp, color = KirieTheme.colors.muted)

/** True when the row should show for the current search. */
@Composable
private fun rowMatches(label: String, description: String): Boolean {
    val query = LocalSettingsQuery.current
    return query.isBlank() || settingMatches(query, LocalSectionTitle.current, label, description)
}

/** A row's name and a supporting line. */
@Composable
internal fun RowText(label: String, description: String, modifier: Modifier = Modifier, labelColor: Color? = null) {
    Column(modifier) {
        Text(label, style = titleStyle().copy(color = labelColor ?: KirieTheme.colors.ink))
        if (description.isNotEmpty()) Text(description, style = supportingStyle(), modifier = Modifier.padding(top = 2.dp))
    }
}

/** The shared row: an icon, the text, and a control on the right. [modifier] makes the row tappable. */
@Composable
internal fun SettingRow(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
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
            .clip(KirieShapes.Inner)
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = if (icon != null) ROW_HEIGHT + 12.dp else ROW_HEIGHT)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .alpha(if (enabled) 1f else 0.45f),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = labelColor ?: KirieTheme.colors.ink, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(18.dp))
        }
        RowText(label, description, Modifier.weight(1f), labelColor)
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** What a row is set to now, quiet at its end, and the arrow that says there is more behind it. */
@Composable
internal fun RowValue(value: String, arrow: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (value.isNotEmpty()) {
            Text(
                value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                style = supportingStyle().copy(fontSize = 16.sp, lineHeight = 21.sp),
                modifier = Modifier.widthIn(max = 180.dp),
            )
        }
        if (arrow) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = KirieTheme.colors.muted, modifier = Modifier.padding(start = 6.dp).size(24.dp))
    }
}

/** A row for a control that needs the whole width (a slider, segments, swatches). */
@Composable
internal fun BlockRow(label: String, description: String = "", content: @Composable () -> Unit) {
    if (!rowMatches(label, description)) return
    Column(
        Modifier
            .layoutId(ROW_TAG)
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

/** A row that opens something inside Kirie or runs an action, with its [value] (such as "2 apps") at the end. */
@Composable
internal fun ActionRow(label: String, description: String = "", onClick: () -> Unit, value: String = "", danger: Boolean = false, icon: ImageVector? = null) {
    SettingRow(
        label,
        description,
        Modifier.clickable(role = Role.Button, onClick = onClick),
        labelColor = if (danger) KirieTheme.colors.danger else null,
        icon = icon,
    ) { RowValue(value) }
}

/** A row that goes to another settings page. The search leaves it out: it finds what is on that page. */
@Composable
internal fun NavRow(label: String, value: String = "", icon: ImageVector? = null, onClick: () -> Unit) {
    if (!inSearch()) ActionRow(label, onClick = onClick, value = value, icon = icon)
}

/** A row that opens a screen outside Kirie, marked with an out-arrow. */
@Composable
internal fun LinkRow(label: String, description: String = "", warn: Boolean = false, onClick: () -> Unit) {
    SettingRow(
        label,
        description,
        Modifier.clickable(role = Role.Button, onClick = onClick),
        labelColor = if (warn) KirieTheme.colors.danger else null,
    ) {
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = KirieTheme.colors.muted, modifier = Modifier.size(20.dp))
    }
}
