package dev.kirie.launcher.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.data.AppGroup
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.IconLabel
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.pressScaleOf
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.home.FolderPreview
import dev.kirie.launcher.ui.home.ItemMenu
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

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
    val colors = KirieTheme.colors
    var name by remember { mutableStateOf("") }
    val create = {
        onNew(name)
        onDismiss()
    }
    Dialog(onDismissRequest = onDismiss) {
        DismissOnHome(onDismiss)
        KirieSheet {
            Column(Modifier.padding(20.dp)) {
                Text("Add ${app.label} to a folder", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink))
                if (folders.isNotEmpty()) {
                    Column(Modifier.padding(top = 16.dp).heightIn(max = 320.dp).clip(KirieShapes.Card).verticalScroll(rememberScrollState())) {
                        folders.forEachIndexed { i, folder ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (i == 0) 0.dp else 2.dp)
                                    .clip(tileShape(first = i == 0, last = i == folders.lastIndex))
                                    .background(colors.card)
                                    .clickable(role = Role.Button) {
                                        onPick(folder.id)
                                        onDismiss()
                                    }
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                IconPlate(Icons.Rounded.Folder)
                                Text(
                                    folder.name.ifBlank { "Folder" },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink),
                                )
                                Text("${folder.apps.size}", style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted))
                            }
                        }
                    }
                }
                val fieldStyle = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink)
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    singleLine = true,
                    cursorBrush = SolidColor(colors.accent),
                    textStyle = fieldStyle,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { create() }),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    decorationBox = { inner ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .clip(KirieShapes.Pill)
                                .background(colors.well)
                                .padding(start = 20.dp, end = 4.dp),
                        ) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (name.isEmpty()) Text("New folder", maxLines = 1, style = fieldStyle.copy(color = colors.muted))
                                inner()
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(colors.accent).clickable(role = Role.Button, onClick = create),
                            ) { Icon(Icons.Rounded.Add, contentDescription = "Create folder", tint = colors.onAccent, modifier = Modifier.size(24.dp)) }
                        }
                    },
                )
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(top = 8.dp)) { Text("Cancel") }
            }
        }
    }
}
