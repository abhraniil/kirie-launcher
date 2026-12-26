package dev.kirie.launcher.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.common.IconLabel
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.pressScaleOf
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.home.FolderPreview
import dev.kirie.launcher.ui.home.ItemMenu
import dev.kirie.launcher.ui.settings.ActionRow
import dev.kirie.launcher.ui.settings.EntryField
import dev.kirie.launcher.ui.settings.Hue

/** A drawer folder: the preview of its apps and its name, laid out like an app. Tap opens it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DrawerFolderIcon(
    folder: AppGroup,
    apps: List<AppInfo>,
    iconSize: Dp,
    showLabel: Boolean,
    inRow: Boolean,
    onWallpaper: Boolean,
    labelSize: TextUnit,
    /** Called with where the folder is, so its card can grow out of it. */
    onOpen: (Rect) -> Unit,
    menuActions: List<IconMenuAction>,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val name = folder.name.ifBlank { "Folder" }
    val bounds = rememberLiveBounds()
    val press = remember { MutableInteractionSource() }
    val pressScale = pressScaleOf(press)
    Box(modifier) {
        val gestures = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = press,
                indication = null,
                onClickLabel = "Open folder",
                onClick = { onOpen(bounds.current()) },
                onLongClickLabel = "Folder menu",
                onLongClick = { menuOpen = true },
            )
            .semantics { contentDescription = "Folder $name, ${apps.size} apps" }
        val preview = @Composable {
            Box(
                Modifier
                    .graphicsLayer {
                        scaleX = pressScale.value
                        scaleY = pressScale.value
                    }
                    .liveBounds(bounds),
            ) { FolderPreview(apps, iconSize, onWallpaper) }
        }
        if (inRow) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = gestures.padding(horizontal = 12.dp, vertical = 6.dp)) {
                preview()
                Spacer(Modifier.width(16.dp))
                IconLabel(name, labelSize * 1.3f, onWallpaper, Modifier.weight(1f), inRow = true)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = gestures.padding(vertical = 4.dp)) {
                preview()
                if (showLabel) {
                    Spacer(Modifier.height(4.dp))
                    IconLabel(name, labelSize, onWallpaper, Modifier.fillMaxWidth().padding(horizontal = 2.dp))
                }
            }
        }
        ItemMenu(name, menuOpen, menuActions) { menuOpen = false }
    }
}

/** "Add to folder": the drawer's folders, or a new one with a typed name. */
@Composable
internal fun FolderChoiceDialog(
    app: AppInfo,
    folders: List<AppGroup>,
    onPick: (String) -> Unit,
    onNew: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(TextFieldValue()) }
    val create = {
        onNew(name.text)
        onDismiss()
    }
    // Without a name there is nothing to make, so the button only leaves.
    val typed = name.text.isNotBlank()
    FormDialog("Add ${app.label} to", onDismiss, done = if (typed) "Create" else "Cancel", onDone = if (typed) create else onDismiss) {
        EntryField(
            name, { name = it.copy(text = it.text.take(30)) }, "New folder",
            KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            onDone = { if (typed) create() },
            modifier = Modifier.padding(bottom = 8.dp),
        )
        folders.forEach { folder ->
            ActionRow(folder.name.ifBlank { "Folder" }, icon = Icons.Outlined.Folder, hue = Hue.AMBER, value = "${folder.apps.size} ${if (folder.apps.size == 1) "app" else "apps"}", onClick = {
                onPick(folder.id)
                onDismiss()
            })
        }
    }
}
