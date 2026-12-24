package dev.kirie.launcher.ui.home

import dev.kirie.launcher.ui.common.menuGlyphFor
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Canvas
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
    startRenaming: Boolean = false,
    onAddApps: (() -> Unit)? = null,
    origin: Offset? = null,
    progress: () -> Float = { 1f },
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
    startRenaming = startRenaming,
    onAddApps = onAddApps,
    origin = origin,
    progress = progress,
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
    /** Opens with the name ready to be typed (the folder menu's Rename). */
    startRenaming: Boolean = false,
    /** Shows "Add apps" under the name. */
    onAddApps: (() -> Unit)? = null,
    /** The centre of the folder's icon: the card grows out of it as [progress] goes from 0 to 1. */
    origin: Offset? = null,
    progress: () -> Float = { 1f },
) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
    val columns = folderColumns(apps.size)
    var area by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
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
                .graphicsLayer {
                    val p = progress()
                    val scale = if (origin == null) 0.94f + 0.06f * p else 0.35f + 0.65f * p
                    scaleX = scale
                    scaleY = scale
                    if (origin != null) {
                        // The card rests in the middle of the screen.
                        translationX = (origin.x - area.width / 2f) * (1f - p)
                        translationY = (origin.y - area.height / 2f) * (1f - p)
                    }
                }
                // Swallow taps on the card itself so they don't close the folder.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { focus.clearFocus() },
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(Modifier.padding(top = 18.dp, bottom = 14.dp, start = 10.dp, end = 10.dp)) {
                var name by remember(folderId) { mutableStateOf(folderName) }
                var editing by remember(folderId) { mutableStateOf(startRenaming) }
                // Save a name still being typed when the folder closes.
                val latestName by rememberUpdatedState(name)
                val savedName by rememberUpdatedState(folderName)
                val rename by rememberUpdatedState(onRename)
                DisposableEffect(folderId) {
                    onDispose { if (latestName.trim() != savedName) rename(latestName) }
                }
                val nameStyle = TextStyle(
                    fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp,
                    color = colors.ink, textAlign = TextAlign.Center,
                )
                if (editing) {
                    val field = remember { FocusRequester() }
                    var focused by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { field.requestFocus() }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        singleLine = true,
                        cursorBrush = SolidColor(colors.accent),
                        textStyle = nameStyle,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .focusRequester(field)
                            .onFocusChanged {
                                // Also called once before the field has the focus.
                                if (focused && !it.isFocused) {
                                    if (name.trim() != folderName) onRename(name)
                                    editing = false
                                }
                                focused = it.isFocused
                            },
                    )
                } else {
                    // The name with a pencil beside it: tapping either starts typing.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Rename folder") { editing = true }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            name.ifBlank { "Folder" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = nameStyle,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        Canvas(Modifier.size(15.dp)) { menuGlyphFor("rename")(colors.muted) }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    val small = TextStyle(fontFamily = Gothic, fontSize = 12.sp, letterSpacing = 0.4.sp, color = colors.muted)
                    Text(if (editing) "Type a name" else if (apps.size == 1) "1 app" else "${apps.size} apps", style = small)
                    if (onAddApps != null && !editing) {
                        Text(
                            "Add apps",
                            style = small.copy(color = colors.accent, fontWeight = FontWeight.Medium),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Button, onClick = onAddApps)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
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
