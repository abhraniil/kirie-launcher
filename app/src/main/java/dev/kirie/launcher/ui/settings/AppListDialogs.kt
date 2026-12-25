package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.search.SearchRank
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** Every app with a switch: on means hidden from the drawer and search. */
@Composable
internal fun HiddenAppsDialog(
    apps: List<AppInfo>,
    hidden: Set<String>,
    onToggle: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit,
) = AppSwitchDialog(
    title = "Hidden apps",
    description = "They leave the drawer and search, and stay installed.",
    apps = apps,
    chosen = hidden,
    onText = "Hidden",
    offText = "Shown",
    onToggle = onToggle,
    onDismiss = onDismiss,
)

/**
 * Every app with a switch, the ones already chosen first. TalkBack reads a switched-on app as
 * [onText] and any other as [offText].
 */
@Composable
internal fun AppSwitchDialog(
    title: String,
    description: String,
    apps: List<AppInfo>,
    chosen: Set<String>,
    onText: String,
    offText: String,
    onToggle: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Order is fixed when the dialog opens, so rows don't jump while switching.
    val sorted = remember(apps) { apps.sortedBy { it.key !in chosen } }
    AppListDialog(title, description, sorted, closeLabel = "Done", onDismiss = onDismiss) { app ->
        val on = app.key in chosen
        AppRow(
            app,
            Modifier
                .toggleable(value = on, role = Role.Switch) { v ->
                    haptics.performHapticFeedback(if (v) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onToggle(app, v)
                }
                .semantics {
                    val state = if (on) onText else offText
                    if (state.isNotEmpty()) stateDescription = state
                },
        ) { KirieSwitch(on) }
    }
}

/** Every app as a tappable row; tapping one picks it and closes the dialog. */
@Composable
internal fun AppPickerDialog(
    title: String,
    apps: List<AppInfo>,
    selected: String?,
    onPick: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    AppListDialog(title, null, apps, closeLabel = "Cancel", onDismiss = onDismiss) { app ->
        val isSelected = app.key == selected
        AppRow(
            app,
            Modifier
                .background(if (isSelected) colors.accentSoft else Color.Transparent)
                .clickable(role = Role.Button) {
                    onPick(app)
                    onDismiss()
                },
        ) {
            if (isSelected) Icon(Icons.Outlined.Check, contentDescription = "Chosen", tint = colors.onAccentSoft, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun AppRow(app: AppInfo, modifier: Modifier, trailing: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(KirieShapes.Inner)
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Image(app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
        Text(app.label, maxLines = 2, style = titleStyle(), modifier = Modifier.weight(1f).padding(horizontal = 16.dp))
        trailing()
    }
}

/** From this many apps on, the list gets a search field. */
private const val SEARCH_FROM = 12

@Composable
private fun AppListDialog(
    title: String,
    description: String?,
    apps: List<AppInfo>,
    closeLabel: String,
    onDismiss: () -> Unit,
    row: @Composable (AppInfo) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val searchable = apps.size >= SEARCH_FROM
    val shown = remember(apps, query) {
        val q = SearchRank.normalize(query.trim())
        if (q.isEmpty()) apps else apps.filter { q in SearchRank.normalize(it.label) }
    }
    SheetDialog(title, description, onDismiss, buttons = { TextAction(closeLabel, onDismiss) }) {
        if (searchable) {
            SearchField(query, "Search apps", { query = it }, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp))
        }
        LazyColumn(
            Modifier
                .weight(1f, fill = false)
                // With a search the list keeps its height, so the dialog doesn't jump while typing.
                .then(if (searchable) Modifier.height(480.dp) else Modifier.heightIn(max = 480.dp)),
        ) {
            items(shown, key = { it.key }) { app -> row(app) }
            if (shown.isEmpty()) {
                item {
                    Text(
                        if (apps.isEmpty()) "No apps" else "No app called “${query.trim()}”",
                        style = supportingStyle(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 20.dp),
                    )
                }
            }
        }
    }
}
