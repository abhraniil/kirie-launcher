package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.edit
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/**
 * The drawer's own tabs: one row per tab (tap to rename, pick apps, move or delete), and a
 * row to add one. Built-in category tabs stay a separate switch.
 */
@Composable
internal fun DrawerTabsSection(numeral: String, s: LauncherSettings, onChange: (((LauncherSettings) -> LauncherSettings)) -> Unit, apps: List<AppInfo>) {
    var editing by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    Section(numeral, "Tabs", note = "Your tabs come after All. Category tabs fill in the rest.", icon = GlyphGrid) {
        SwitchRow("Category tabs", "Games, Social, Work…", s.drawerCategories) { v -> onChange { it.copy(drawerCategories = v) } }
        s.drawerTabs.forEach { tab ->
            ActionRow(tab.name.ifBlank { "Tab" }, "", { editing = tab.id }, value = appsCount(tab.apps.size))
        }
        ActionRow("New tab", "", { creating = true }, icon = GlyphAdd)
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

/** How many drawer folders there are, and how to make one. */
@Composable
internal fun DrawerFoldersRow(s: LauncherSettings, onChange: (((LauncherSettings) -> LauncherSettings)) -> Unit) {
    val count = s.drawerFolders.size
    if (count > 0) {
        ActionRow("Remove all folders", "Their apps go back to the list", { onChange { it.copy(drawerFolders = emptyList()) } }, value = "$count folder${if (count == 1) "" else "s"}", danger = true)
    }
}

private fun appsCount(n: Int) = if (n == 1) "1 app" else "$n apps"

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
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
                Text(tab.name.ifBlank { "Tab" }, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink))
                Text(
                    "${appsCount(tab.apps.size)} · tab ${index + 1} of $count",
                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                ActionRow("Apps", "", { choosing = true }, value = appsCount(tab.apps.size), icon = GlyphApp)
                ActionRow("Rename", "", { renaming = true })
                if (index > 0) ActionRow("Move left", "", { onMove(-1) })
                if (index < count - 1) ActionRow("Move right", "", { onMove(1) })
                ActionRow("Delete tab", "", onDelete, danger = true)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                    TextAction("Done", onDismiss)
                }
            }
        }
    }
    if (renaming) {
        NameDialog("Rename tab", tab.name, onDone = { name -> onChange { it.copy(name = name.ifBlank { it.name }) } }, onDismiss = { renaming = false })
    }
    if (choosing) {
        AppSwitchDialog(
            title = "Apps in ${tab.name.ifBlank { "this tab" }}",
            description = "Apps can be in several tabs; they stay in All too.",
            apps = apps,
            chosen = tab.apps.toSet(),
            onText = "In tab",
            offText = "",
            onToggle = { app, on -> onChange { it.copy(apps = if (on) (it.apps - app.key) + app.key else it.apps - app.key) } },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    // Starts with the old name selected, so typing replaces it.
    var name by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val colors = KirieTheme.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val finish = {
        onDone(name.text.trim())
        onDismiss()
    }
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
                Text(title, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = if (it.text.length <= 24) it else it.copy(text = it.text.take(24)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { finish() }),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 8.dp).focusRequester(focus),
                )
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Spacer(Modifier.weight(1f))
                    TextAction("Cancel", onDismiss)
                    TextAction("Save") { finish() }
                }
            }
        }
    }
}
