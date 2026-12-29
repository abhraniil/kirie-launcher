package dev.kirie.launcher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.edit
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme

/** The longest tab name that still fits a chip. */
private const val NAME_LENGTH = 24

/**
 * The drawer's own tabs. A tap on one opens it in place, with its name, its order and its apps; the
 * field under them adds another. The tabs Kirie sorts apps into itself are a separate switch.
 */
@Composable
internal fun DrawerTabsTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>, open: (String) -> Unit) {
    val colors = KirieTheme.colors
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf(TextFieldValue()) }
    val focus = LocalFocusManager.current
    val add = {
        val name = newName.text.trim()
        if (name.isNotEmpty()) {
            val tab = AppGroup(AppGroup.newId(), name, emptyList())
            onChange { it.copy(drawerTabs = it.drawerTabs + tab) }
            newName = TextFieldValue()
            opened = tab.id
        }
        focus.clearFocus()
    }
    Section("Tabs", keywords = "drawer categories") {
        SwitchRow("Sort apps into tabs", "Social, Games, Work and more", s.drawerCategories) { v -> onChange { it.copy(drawerCategories = v) } }
        if (inSearch()) {
            ActionRow("Your own tabs", onClick = { open("drawer-tabs") }, value = if (s.drawerTabs.isEmpty()) "None" else "${s.drawerTabs.size}")
            return@Section
        }
        s.drawerTabs.forEachIndexed { i, tab ->
            key(tab.id) {
                val isOpen = opened == tab.id
                val turn = animateFloatAsState(if (isOpen) 180f else 0f, KirieMotion.effects(), label = "arrow")
                SettingRow(tab.name.ifBlank { "Tab" }, "", Modifier.clickable(role = Role.Button, onClickLabel = if (isOpen) "Close" else "Open") { opened = if (isOpen) null else tab.id }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RowValue(counted(tab.apps.size, "app"))
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = turn.value })
                    }
                }
                AnimatedVisibility(
                    isOpen,
                    enter = expandVertically(unfolding<IntSize>(), Alignment.Top) + fadeIn(KirieMotion.effects()),
                    exit = shrinkVertically(unfolding<IntSize>(), Alignment.Top) + fadeOut(KirieMotion.effects()),
                ) {
                    OpenTab(
                        tab, first = i == 0, last = i == s.drawerTabs.lastIndex, apps,
                        onChange = { change -> onChange { it.copy(drawerTabs = it.drawerTabs.edit(tab.id, change)) } },
                        onMove = { by -> onChange { it.copy(drawerTabs = it.drawerTabs.moved(tab.id, by)) } },
                        onDelete = {
                            opened = null
                            onChange { it.copy(drawerTabs = it.drawerTabs.filter { t -> t.id != tab.id }) }
                        },
                    )
                }
            }
        }
        EntryField(
            newName, { newName = it.short() }, label = "Name of a new tab",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            onDone = add,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            trailing = {
                IconButton(add, enabled = newName.text.isNotBlank()) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add the tab", tint = if (newName.text.isNotBlank()) colors.ink else colors.muted, modifier = Modifier.size(25.dp))
                }
            },
        )
    }
}

/** One tab, opened in the list: its name to change, its place, and the apps in it. */
@Composable
private fun OpenTab(
    tab: AppGroup,
    first: Boolean,
    last: Boolean,
    apps: List<AppInfo>,
    onChange: ((AppGroup) -> AppGroup) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
    // Its own copy: what is stored comes back a moment later, which would move the cursor.
    var name by remember { mutableStateOf(TextFieldValue(tab.name)) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 12.dp)) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            EntryField(
                name,
                { next ->
                    name = next.short()
                    val typed = name.text.trim()
                    if (typed.isNotEmpty()) onChange { it.copy(name = typed) }
                },
                label = "Name of the tab",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onDone = { focus.clearFocus() },
                modifier = Modifier.weight(1f),
            )
            IconButton({ onMove(-1) }, enabled = !first) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", tint = colors.ink, modifier = Modifier.size(24.dp).alpha(if (first) 0.35f else 1f)) }
            IconButton({ onMove(1) }, enabled = !last) { Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", tint = colors.ink, modifier = Modifier.size(24.dp).alpha(if (last) 0.35f else 1f)) }
            IconButton({ if (tab.apps.isEmpty()) onDelete() else confirmDelete = !confirmDelete }) { Icon(Icons.Outlined.Delete, contentDescription = "Delete tab", tint = colors.danger, modifier = Modifier.size(24.dp)) }
        }
        if (confirmDelete) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldButton("Hold to delete this tab", "Delete this tab", onDelete)
                TextAction("Keep it") { confirmDelete = false }
            }
        }
        AppGrid(
            apps, tab.apps.toSet(),
            onTap = { app -> onChange { it.copy(apps = if (app.key in it.apps) it.apps - app.key else it.apps + app.key) } },
            onText = "In this tab", offText = "Not in this tab", columns = 5, firstRows = 3,
        )
    }
}

private fun TextFieldValue.short() = if (text.length <= NAME_LENGTH) this else copy(text = text.take(NAME_LENGTH))

/** The list with the group [id] moved [by] places, as far as there is room. */
internal fun List<AppGroup>.moved(id: String, by: Int): List<AppGroup> {
    val from = indexOfFirst { it.id == id }
    if (from < 0) return this
    val to = (from + by).coerceIn(0, lastIndex)
    return toMutableList().apply { add(to, removeAt(from)) }
}
