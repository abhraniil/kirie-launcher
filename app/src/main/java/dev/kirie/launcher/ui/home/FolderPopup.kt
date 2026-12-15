package dev.kirie.launcher.ui.home

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/**
 * An open folder: a paper card over a dimmed home screen. Tap the name to rename it.
 * Long-press an app for its menu, or drag it out onto the home screen.
 */
@Composable
fun FolderPopup(
    folder: HomeItem.Folder,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    drag: DragController,
    onOpenApp: (AppInfo, androidx.compose.ui.geometry.Rect) -> Unit,
    menuFor: (AppInfo) -> List<IconMenuAction>,
    onRename: (String) -> Unit,
    onDragStarted: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) = FolderPopup(
    folderId = folder.id,
    folderName = folder.name,
    apps = apps,
    settings = settings,
    drag = drag,
    dragSource = DragSource.InFolder(folder.id),
    onOpenApp = onOpenApp,
    menuFor = menuFor,
    onRename = onRename,
    onDragStarted = onDragStarted,
    onDismiss = onDismiss,
    modifier = modifier,
)

/** The same card for any named set of apps (home folders and drawer folders). */
@Composable
fun FolderPopup(
    folderId: String,
    folderName: String,
    apps: List<AppInfo>,
    dragSource: DragSource,
    settings: LauncherSettings,
    drag: DragController,
    onOpenApp: (AppInfo, androidx.compose.ui.geometry.Rect) -> Unit,
    menuFor: (AppInfo) -> List<IconMenuAction>,
    onRename: (String) -> Unit,
    onDragStarted: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
    val columns = folderColumns(apps.size)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        PaperSheet(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                // Small folders get a snug card (2 or 3 columns), as on Pixel, instead of one
                // wide card with empty space.
                .widthIn(max = (CELL_WIDTH * columns + 20).dp)
                .fillMaxWidth()
                // Swallow taps on the card itself so they don't close the folder.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focus.clearFocus() },
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(Modifier.padding(top = 18.dp, bottom = 14.dp, start = 10.dp, end = 10.dp)) {
                var name by remember(folderId) { mutableStateOf(folderName) }
                var editing by remember { mutableStateOf(false) }
                // Save a name still being typed when the folder closes.
                val latestName by rememberUpdatedState(name)
                val savedName by rememberUpdatedState(folderName)
                val rename by rememberUpdatedState(onRename)
                DisposableEffect(folderId) {
                    onDispose { if (latestName.trim() != savedName) rename(latestName) }
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    cursorBrush = SolidColor(colors.accent),
                    textStyle = TextStyle(
                        fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp,
                        color = colors.ink, textAlign = TextAlign.Center,
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                            if (name.isEmpty() && !editing) {
                                Text("Folder", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .onFocusChanged {
                            if (editing && !it.isFocused && name.trim() != folderName) onRename(name)
                            editing = it.isFocused
                        },
                )
                // Under the name: how many apps, and a pencil that says the name can be changed.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 12.dp),
                ) {
                    if (!editing) {
                        androidx.compose.foundation.Canvas(Modifier.size(11.dp)) {
                            val w = size.width
                            val stroke = 1.2.dp.toPx()
                            drawLine(colors.muted, androidx.compose.ui.geometry.Offset(w * 0.15f, w * 0.85f), androidx.compose.ui.geometry.Offset(w * 0.85f, w * 0.15f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(colors.muted, androidx.compose.ui.geometry.Offset(w * 0.1f, w * 0.9f), androidx.compose.ui.geometry.Offset(w * 0.32f, w * 0.9f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        if (editing) "Type a name" else if (apps.size == 1) "1 app" else "${apps.size} apps",
                        style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, letterSpacing = 0.4.sp, color = colors.muted),
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    apps.chunked(columns).forEach { row ->
                        Row {
                            row.forEach { app ->
                                AppIcon(
                                    app = app,
                                    iconSize = settings.iconSizeDp.dp,
                                    showLabel = true,
                                    onWallpaper = false,
                                    drag = drag,
                                    dragSource = dragSource,
                                    onOpen = { onOpenApp(app, it) },
                                    menuActions = menuFor(app),
                                    labelSize = settings.labelSize.sp.sp,
                                    draggable = !settings.lockLayout,
                                    onDragStarted = onDragStarted,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/** Width given to each app in the open folder, in dp. */
private const val CELL_WIDTH = 88

/** Pixel-style sizing: 2 columns up to 4 apps, 3 up to 9, then 4. */
internal fun folderColumns(count: Int): Int = when {
    count <= 4 -> 2
    count <= 9 -> 3
    else -> 4
}
