package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.edit
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * The drawer's own tabs: one row per tab (tap to rename, pick apps, move or delete), and a
 * row to add one. The tabs Kirie sorts apps into itself are a separate switch.
 */
@Composable
internal fun DrawerTabsTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    var editing by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    Section("Tabs", keywords = "drawer categories") {
        SwitchRow("Sort apps into tabs", "Social, Games, Work and more", s.drawerCategories) { v -> onChange { it.copy(drawerCategories = v) } }
        s.drawerTabs.forEach { tab ->
            ActionRow(tab.name.ifBlank { "Tab" }, "", { editing = tab.id }, value = counted(tab.apps.size, "app"))
        }
        SettingRow("Add a tab", "", Modifier.clickable(role = Role.Button) { creating = true }) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = KirieTheme.colors.ink, modifier = Modifier.size(25.dp))
        }
    }
    if (creating) {
        NameDialog("New tab", "", onDone = { name ->
            val tab = AppGroup(AppGroup.newId(), name.ifBlank { "Tab" }, emptyList())
            onChange { it.copy(drawerTabs = it.drawerTabs + tab) }
            editing = tab.id
        }, onDismiss = { creating = false })
    }
    val tab = editing?.let { id -> s.drawerTabs.firstOrNull { it.id == id } }
    if (tab != null) {
        TabDialog(
            tab = tab,
            index = s.drawerTabs.indexOf(tab),
            count = s.drawerTabs.size,
            apps = apps,
            onChange = { change -> onChange { it.copy(drawerTabs = it.drawerTabs.edit(tab.id, change)) } },
            onMove = { by ->
                onChange {
                    val list = it.drawerTabs.toMutableList()
                    val from = list.indexOfFirst { t -> t.id == tab.id }
                    val to = (from + by).coerceIn(0, list.lastIndex)
                    if (from >= 0) list.add(to, list.removeAt(from))
                    it.copy(drawerTabs = list)
                }
            },
            onDelete = {
                onChange { it.copy(drawerTabs = it.drawerTabs.filter { t -> t.id != tab.id }) }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun TabDialog(
    tab: AppGroup,
    index: Int,
    count: Int,
    apps: List<AppInfo>,
    onChange: ((AppGroup) -> AppGroup) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var renaming by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    SheetDialog(tab.name.ifBlank { "Tab" }, onDismiss = onDismiss, buttons = { TextAction("Done", onDismiss) }) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Column {
                ActionRow("Apps", "", { choosing = true }, value = counted(tab.apps.size, "app"), icon = Icons.Outlined.Apps)
                ActionRow("Rename", "", { renaming = true }, icon = Icons.Outlined.Edit)
                if (index > 0) ActionRow("Move left", "", { onMove(-1) }, icon = Icons.AutoMirrored.Outlined.ArrowBack)
                if (index < count - 1) ActionRow("Move right", "", { onMove(1) }, icon = Icons.AutoMirrored.Outlined.ArrowForward)
                ActionRow("Delete tab", "", onDelete, danger = true, icon = Icons.Outlined.Delete)
            }
        }
    }
    if (renaming) {
        NameDialog("Rename tab", tab.name, onDone = { name -> onChange { it.copy(name = name.ifBlank { it.name }) } }, onDismiss = { renaming = false })
    }
    if (choosing) {
        AppSwitchDialog(
            title = "Apps in ${tab.name.ifBlank { "this tab" }}",
            description = "They stay in All too.",
            apps = apps,
            chosen = tab.apps.toSet(),
            onText = "In this tab",
            offText = "Not in this tab",
            onToggle = { app, on -> onChange { it.copy(apps = if (on) (it.apps - app.key) + app.key else it.apps - app.key) } },
            onDismiss = { choosing = false },
        )
    }
}

/** The longest tab name that still fits a chip. */
private const val NAME_LENGTH = 24

@Composable
private fun NameDialog(title: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    // Starts with the old name selected, so typing replaces it.
    var name by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    val finish = {
        onDone(name.text.trim())
        onDismiss()
    }
    SheetDialog(
        title,
        onDismiss = onDismiss,
        buttons = {
            TextAction("Cancel", onDismiss)
            PillButton("Save", finish)
        },
    ) {
        // Inside the dialog, so the field is there to take the focus.
        LaunchedEffect(Unit) { focus.requestFocus() }
        EntryField(
            name,
            { name = if (it.text.length <= NAME_LENGTH) it else it.copy(text = it.text.take(NAME_LENGTH)) },
            label = "Tab name",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            onDone = finish,
            modifier = Modifier.padding(horizontal = 12.dp).focusRequester(focus),
        )
    }
}
