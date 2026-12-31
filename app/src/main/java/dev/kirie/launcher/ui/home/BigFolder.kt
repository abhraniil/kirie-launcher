package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.SortingFolders
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.common.IconLabel
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LiveBounds
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.dragPreview
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.longPressDrag
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.settings.PillRow
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * A 2 × 2 folder (Ultimate): a tap on one of its first apps opens that app, a tap beside them opens
 * the folder. With more than four, the last place shows the rest, and opens the folder too.
 */
@Composable
internal fun BigFolder(
    folder: HomeItem.Folder,
    apps: List<AppInfo>,
    drag: DragController,
    draggable: Boolean,
    onOpen: (Rect) -> Unit,
    onOpenApp: (AppInfo, Rect) -> Unit,
    menuActions: List<IconMenuAction>,
    showLabel: Boolean,
    labelSize: TextUnit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val card = rememberLiveBounds()
    val plate = rememberGraphicsLayer()
    val beingDragged = drag.isDragging(DragSource.Placed(folder.id))
    val style = LocalIconStyle.current
    val colors = KirieTheme.colors
    val fill = when (style.folderFill) {
        FolderFill.FROSTED, FolderFill.CLEAR -> lerp(Color.White, colors.accent, 0.12f).copy(alpha = 0.30f)
        FolderFill.PAPER -> colors.sheet.copy(alpha = 0.95f)
        FolderFill.ACCENT -> colors.accent.copy(alpha = 0.85f)
        FolderFill.INK -> (if (colors.dark) colors.ground else colors.ink).copy(alpha = 0.68f)
    }

    // A tap runs [click]; holding anywhere on the card, on an app too, picks the whole folder up.
    @Composable
    fun Modifier.pressable(own: LiveBounds, label: String, click: () -> Unit): Modifier = clickable(role = Role.Button, onClickLabel = label, onClick = click)
        .liveBounds(own)
        .longPressDrag(
            drag = drag,
            bounds = { own.current() },
            payload = { grab ->
                val offset: Offset = own.current().topLeft - card.current().topLeft + grab
                if (draggable) DragPayload(DragSource.Placed(folder.id), spanX = 2, spanY = 2, grab = offset, preview = plate) else null
            },
            onLongPress = { menuOpen = true },
            onDragStarted = { menuOpen = false },
        )

    Column(
        Modifier.fillMaxSize().padding(6.dp).alpha(if (beingDragged) 0.3f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            val icon = side * 0.34f
            Box(
                Modifier
                    .size(side)
                    .liveBounds(card)
                    .dragPreview(plate, beingDragged)
                    .clip(RoundedCornerShape(side * 0.18f))
                    .background(fill),
                contentAlignment = Alignment.Center,
            ) {
                val own = rememberLiveBounds()
                Box(Modifier.fillMaxSize().pressable(own, "Open folder") { onOpen(card.current()) })
                Column(verticalArrangement = Arrangement.spacedBy(side * 0.08f)) {
                    val more = apps.size > 4
                    val shown = apps.take(if (more) 3 else 4)
                    (shown.map<AppInfo, AppInfo?> { it } + if (more) listOf(null) else emptyList()).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(side * 0.08f)) {
                            row.forEach { app ->
                                val here = rememberLiveBounds()
                                if (app != null) {
                                    Image(
                                        app.homeIcon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(icon).pressable(here, "Open ${app.label}") { onOpenApp(app, here.current()) },
                                    )
                                } else {
                                    Box(Modifier.size(icon).pressable(here, "Open folder") { onOpen(card.current()) }) {
                                        FolderPreview(apps.drop(3), icon, onWallpaper = true)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showLabel) IconLabel(folder.displayName(), labelSize, true, Modifier.fillMaxWidth().padding(top = 4.dp))
        ItemMenu(folder.displayName(), menuOpen, menuActions) { menuOpen = false }
    }
}

/** Which kind of app a folder should fill itself with. */
@Composable
internal fun SortFolderDialog(onChoose: (Int) -> Unit, onDismiss: () -> Unit) {
    FormDialog("Sort itself", onDismiss, done = null) {
        PillRow("Fills with", SortingFolders.KINDS, null, { it.second }, { onChoose(it.first) }, columns = 2)
    }
}
