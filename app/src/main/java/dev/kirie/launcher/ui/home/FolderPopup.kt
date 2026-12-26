package dev.kirie.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconLabel
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.KirieIconButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.homeLabelSize
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * An open folder: a solid card over a dimmed home screen. Tap the name to rename it.
 * Long-press an app for its menu, or drag it out onto the home screen.
 */
@Composable
fun FolderPopup(
    folder: HomeItem.Folder,
    apps: List<AppInfo>,
    settings: LauncherSettings,
    drag: DragController,
    onOpenApp: (AppInfo, Rect) -> Unit,
    menuFor: (AppInfo) -> List<IconMenuAction>,
    onRename: (String) -> Unit,
    onDragStarted: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    startRenaming: Boolean = false,
    onAddApps: (() -> Unit)? = null,
    origin: Offset? = null,
    progress: () -> Float = { 1f },
    /** False while it closes: touches beside the card go to the home screen again. */
    interactive: Boolean = true,
    /** Moves an app to the place of another one: (app, the one that is there). */
    onReorder: ((String, String) -> Unit)? = null,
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
    interactive = interactive,
    onReorder = onReorder,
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
    onOpenApp: (AppInfo, Rect) -> Unit,
    menuFor: (AppInfo) -> List<IconMenuAction>,
    onRename: (String) -> Unit,
    onDragStarted: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens with the name ready to be typed (the folder menu's Rename). */
    startRenaming: Boolean = false,
    /** Puts an "Add apps" tile after the last app. */
    onAddApps: (() -> Unit)? = null,
    /** The centre of the folder's icon: the card grows out of it as [progress] goes from 0 to 1. */
    origin: Offset? = null,
    progress: () -> Float = { 1f },
    /** False while it closes: touches beside the card go to the home screen again. */
    interactive: Boolean = true,
    /**
     * With this, an app dragged over the card changes places with the others, and [onDragStarted]
     * is only called once it is dragged off the card. Without it, it is called straight away.
     */
    onReorder: ((String, String) -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    val columns = folderColumns(apps.size + if (onAddApps != null) 1 else 0)
    val labelSize = homeLabelSize(settings.labelSize.sp.sp)
    var area by remember { mutableStateOf(IntSize.Zero) }
    val card = rememberLiveBounds()
    val grid = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (onReorder != null) {
        val order by rememberUpdatedState(apps)
        val across by rememberUpdatedState(columns)
        val reorder by rememberUpdatedState(onReorder)
        val leave by rememberUpdatedState(onDragStarted)
        val slack = with(LocalDensity.current) { 16.dp.toPx() }
        LaunchedEffect(folderId) {
            // The app that was last moved out of the way: not again until the finger has left it.
            var over: String? = null
            // Off the card the folder is gone, also when the finger comes back to where it was.
            var left = false
            snapshotFlow { drag.payload?.takeIf { it.source == dragSource }?.appKey?.let { it to drag.position } }.collect { held ->
                if (held == null) {
                    over = null
                    left = false
                    return@collect
                }
                if (left) return@collect
                val (key, at) = held
                if (!card.current().inflate(slack).contains(at)) {
                    left = true
                    leave()
                    return@collect
                }
                // All of the grid, also what is scrolled out of sight.
                val room = grid[0]?.takeIf { it.isAttached }?.let { Rect(it.localToRoot(Offset.Zero), it.size.toSize()) } ?: return@collect
                val rows = (order.size + across - 1 + if (onAddApps != null) 1 else 0) / across
                if (room.isEmpty || rows == 0 || !room.contains(at)) return@collect
                val column = ((at.x - room.left) / (room.width / across)).toInt().coerceIn(0, across - 1)
                val row = ((at.y - room.top) / (room.height / rows)).toInt().coerceIn(0, rows - 1)
                val there = order.getOrNull(row * across + if (rtl) across - 1 - column else column)?.key
                if (there != null && there != key && there != over) reorder(key, there)
                over = there
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .background(Color.Black.copy(alpha = 0.32f))
            .then(
                if (!interactive) Modifier
                else Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            ),
        contentAlignment = Alignment.Center,
    ) {
        KirieSheet(
            modifier = Modifier
                // Moves up from under the keyboard while the folder is renamed.
                .imePadding()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = (CELL_WIDTH * columns + 24).dp)
                .fillMaxWidth()
                .liveBounds(card)
                .graphicsLayer {
                    val p = progress()
                    val scale = if (origin == null) 0.9f + 0.1f * p else 0.2f + 0.8f * p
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
        ) {
            Column(Modifier.heightIn(max = 620.dp).padding(horizontal = 12.dp, vertical = 16.dp)) {
                FolderTitle(folderId, folderName, apps.size, onRename, startRenaming)
                AppGrid(
                    columns = columns,
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .onPlaced { grid[0] = it },
                ) {
                    apps.forEachIndexed { i, app ->
                        // By key, so an app that changes places keeps its gesture and glides over.
                        key(app.key) {
                            AppIcon(
                                app = app,
                                iconSize = settings.iconSizeDp.dp,
                                showLabel = true,
                                onWallpaper = false,
                                drag = drag,
                                dragSource = dragSource,
                                onOpen = { onOpenApp(app, it) },
                                menuActions = menuFor(app),
                                labelSize = labelSize,
                                draggable = !settings.lockLayout,
                                onDragStarted = { if (onReorder == null) onDragStarted() },
                                modifier = Modifier.glideToCell(i % columns, i / columns),
                            )
                        }
                    }
                    if (onAddApps != null) key("add") {
                        AddAppsTile(settings.iconSizeDp.dp, labelSize, onAddApps, Modifier.glideToCell(apps.size % columns, apps.size / columns))
                    }
                }
            }
        }
    }
}

/** The folder's name, large, over its app count. The name or the pencil starts typing a new one. */
@Composable
private fun FolderTitle(folderId: String, folderName: String, count: Int, onRename: (String) -> Unit, startRenaming: Boolean) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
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
        fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp, color = colors.ink,
    )
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp)) {
        Column(Modifier.weight(1f)) {
            if (editing) {
                val field = remember { FocusRequester() }
                var focused by remember { mutableStateOf(false) }
                // The whole name starts out selected, so typing replaces it.
                var typed by remember { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
                LaunchedEffect(Unit) { field.requestFocus() }
                BasicTextField(
                    value = typed,
                    onValueChange = {
                        if (it.text.length <= 40) typed = it
                        name = typed.text
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(colors.accent),
                    textStyle = nameStyle,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) Text("Folder name", maxLines = 1, style = nameStyle.copy(color = colors.muted))
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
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
                Text(
                    name.ifBlank { "Folder" },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = nameStyle,
                    modifier = Modifier
                        .clip(KirieShapes.Inner)
                        .clickable(onClickLabel = "Rename folder") { editing = true },
                )
            }
            Text(
                if (count == 1) "1 app" else "$count apps",
                style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted),
            )
        }
        Spacer(Modifier.width(12.dp))
        KirieIconButton(
            icon = if (editing) Icons.Rounded.Check else Icons.Rounded.Edit,
            description = if (editing) "Save name" else "Rename folder",
            onClick = { if (editing) focus.clearFocus() else editing = true },
        )
    }
}

/** The last cell of a folder: a tonal "+" the size of an icon, named like one. */
@Composable
private fun AddAppsTile(iconSize: Dp, labelSize: TextUnit, onClick: () -> Unit, modifier: Modifier) {
    val colors = KirieTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(KirieShapes.Inner)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Box(Modifier.size(iconSize).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(iconSize * 0.46f))
        }
        Spacer(Modifier.height(4.dp))
        IconLabel("Add apps", labelSize, onWallpaper = false, modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp))
    }
}

/** Cells of equal size, [columns] across. They share one parent, so a cell can move to another row and stay itself. */
@Composable
private fun AppGrid(columns: Int, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = ROW_GAP.roundToPx()
        val width = constraints.maxWidth / columns
        val cells = measurables.map { it.measure(Constraints.fixedWidth(width)) }
        val height = cells.maxOfOrNull { it.height } ?: 0
        val rows = (cells.size + columns - 1) / columns
        layout(constraints.maxWidth, (rows * (height + gap) - gap).coerceAtLeast(0)) {
            cells.forEachIndexed { i, cell -> cell.placeRelative(i % columns * width, i / columns * (height + gap)) }
        }
    }
}

/** Glides from the cell it was in to [column] and [row] of an [AppGrid]. */
@Composable
private fun Modifier.glideToCell(column: Int, row: Int): Modifier {
    val target = Offset(column.toFloat(), row.toFloat())
    val at = remember { Animatable(target, Offset.VectorConverter) }
    LaunchedEffect(target) { if (at.targetValue != target) at.animateTo(target, KirieMotion.spatial()) }
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    return graphicsLayer {
        translationX = (at.value.x - column) * size.width * towardsEnd
        translationY = (at.value.y - row) * (size.height + ROW_GAP.toPx())
    }
}

private val ROW_GAP = 12.dp

/** Width given to each app in the open folder, in dp. */
private const val CELL_WIDTH = 104

/** Three across, and four once three rows are full. [cells] counts the "Add apps" tile too. */
internal fun folderColumns(cells: Int): Int = if (cells <= 9) 3 else 4
