package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ImportPreview
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.BackupProblem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SECOND_DOCK
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.settings.NoteText
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/** Shows the imported grid before any changes are made. */
@Composable
fun ImportPreviewDialog(
    preview: ImportPreview,
    layout: HomeLayout,
    settings: LauncherSettings,
    appsByKey: Map<String, AppInfo>,
    work: Work,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (preview) {
        is ImportPreview.FromLauncher -> {
            val r = preview.result
            ImportDialog(
                title = "Import from ${r.source}?",
                counts = listOf("page" to r.layout.usedPageCount, "app" to r.apps, "folder" to r.folders, "widget" to r.widgets, "shortcut" to r.shortcuts),
                notes = listOfNotNull(
                    "Your home screen will be replaced. The grid becomes ${r.columns} × ${r.rows}.",
                    if (r.missing > 0) "${count(r.missing, "app")} not installed here will be left out." else null,
                    WIDGET_NOTE.takeIf { r.widgets > 0 },
                ),
                confirm = "Apply layout",
                work = work,
                onConfirm = onConfirm,
                picture = { ImportLayoutPicture(layout, settings, appsByKey) },
                onDismiss = onDismiss,
            )
        }
        is ImportPreview.KirieBackup -> {
            val widgets = layout.widgetCount()
            ImportDialog(
                title = "Restore backup?",
                counts = listOf(
                    "page" to layout.usedPageCount,
                    "app" to layout.appCount(),
                    "folder" to layout.items.count { it is HomeItem.Folder },
                    "widget" to widgets,
                ),
                notes = listOfNotNull(
                    "Your home screen, settings and app edits will be replaced.",
                    WIDGET_NOTE.takeIf { widgets > 0 },
                    "Photo widget pictures aren't in the backup. You may need to pick them again."
                        .takeIf { layout.hasPhotoWidget() },
                ),
                picture = { ImportLayoutPicture(layout, settings, appsByKey) },
                confirm = "Restore",
                work = work,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }
}

private fun HomeLayout.hasPhotoWidget(): Boolean = items
    .flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }
    .any { it is HomeItem.Builtin && it.kind == dev.kirie.launcher.data.KirieWidget.PHOTO }

private const val WIDGET_NOTE = "Some widgets may need a tap to add them again. Android asks first."

/** Widgets in a stack count one by one. */
private fun HomeLayout.widgetCount(): Int = items.sumOf { item ->
    val n: Int = when (item) {
        is HomeItem.Widget, is HomeItem.Builtin -> 1
        is HomeItem.Stack -> item.widgets.size
        else -> 0
    }
    n
}

/** Apps inside folders count too, as in the preview of other launchers' backups. */
private fun HomeLayout.appCount(): Int = items.sumOf { item ->
    val n: Int = when (item) {
        is HomeItem.App, is HomeItem.Shortcut -> 1
        is HomeItem.Folder -> item.appKeys.size
        else -> 0
    }
    n
}

/** Says why a backup couldn't be saved or read. The small line is what to pass on when asking for help. */
@Composable
fun BackupProblemDialog(title: String, error: Throwable, onDismiss: () -> Unit) {
    FormDialog(title, onDismiss, done = "OK") {
        NoteText((error as? BackupProblem)?.message ?: "Something went wrong. Try again.")
        val detail = if (error is BackupProblem) error.detail else "${error.javaClass.simpleName}: ${error.message.orEmpty()}".take(200)
        detail?.let { NoteText("Details: $it") }
    }
}

@Composable
private fun ImportDialog(
    title: String,
    counts: List<Pair<String, Int>>,
    notes: List<String>,
    confirm: String,
    work: Work,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    picture: @Composable () -> Unit,
) {
    FormDialog(title, onDismiss, done = confirm, onDone = onConfirm, side = { if (work == Work.IDLE) TextAction("Cancel", onDismiss) }, work = work) {
        picture()
        // Four in one row, more in threes; what the file doesn't have isn't shown.
        val shown = counts.filter { it.second > 0 }
        shown.chunked(if (shown.size == 4) 4 else 3).forEach { row ->
            Row { row.forEach { (noun, n) -> CountTile(n, noun, Modifier.weight(1f)) } }
        }
        notes.forEach { NoteText(it) }
    }
}

/** One big number with what it counts, read out as one thing. */
@Composable
private fun CountTile(n: Int, noun: String, modifier: Modifier) {
    val colors = KirieTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Text("$n", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = colors.ink))
        Text(if (n == 1) noun else "${noun}s", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.muted))
    }
}

private fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"

/** Read-only preview of the actual item positions, including widget spans and the dock. */
@Composable
private fun ImportLayoutPicture(layout: HomeLayout, settings: LauncherSettings, apps: Map<String, AppInfo>) {
    val colors = KirieTheme.colors
    val pageCount = layout.usedPageCount
    var page by rememberSaveable { mutableIntStateOf(settings.homePage.coerceIn(0, pageCount - 1)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier.widthIn(max = 300.dp).fillMaxWidth()
                .clip(KirieShapes.Card).background(colors.accentSoft).padding(10.dp),
        ) {
            val width = maxWidth / settings.gridColumns
            val height = minOf(43.dp, 248.dp / settings.gridRows)
            val dockWidth = if (settings.dockSlots > 0) maxWidth / settings.dockSlots else 0.dp
            Column {
                Box(Modifier.fillMaxWidth().height(height * settings.gridRows)) {
                    layout.homeItems.forEach { item ->
                        val slot = item.slot as Slot.Home
                        if (slot.page == page) {
                            Box(
                                Modifier.offset(width * (slot.x + item.dx), height * (slot.y + item.dy))
                                    .size(width * item.spanX, height * item.spanY).padding(2.dp),
                            ) {
                                ImportItemPicture(item, apps, minOf(width, height))
                            }
                        }
                    }
                }
                if (settings.dockSlots > 0 && layout.dockItems.isNotEmpty()) {
                    val dockRows = if (layout.dockItems.any { (it.slot as Slot.Dock).index >= SECOND_DOCK }) 2 else 1
                    Box(Modifier.fillMaxWidth().clip(KirieShapes.Inner).background(colors.sheet).height(height * dockRows)) {
                        layout.dockItems.forEach { item ->
                            val slot = (item.slot as Slot.Dock).index
                            Box(Modifier.offset(dockWidth * (slot % SECOND_DOCK), height * (slot / SECOND_DOCK)).size(dockWidth, height).padding(2.dp)) {
                                ImportItemPicture(item, apps, minOf(dockWidth, height))
                            }
                        }
                    }
                }
            }
        }
        if (pageCount > 1) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KirieButton("Previous", { page-- }, enabled = page > 0)
                NoteText((page + 1).toString() + " / " + pageCount)
                KirieButton("Next", { page++ }, enabled = page < pageCount - 1)
            }
        }
    }
}

@Composable
private fun ImportItemPicture(item: HomeItem, apps: Map<String, AppInfo>, cell: Dp) {
    val colors = KirieTheme.colors
    val app = (item as? HomeItem.App)?.let { apps[it.appKey] }
    val label = when (item) {
        is HomeItem.App -> app?.label ?: return
        is HomeItem.Folder -> item.name.ifBlank { "Folder" }
        is HomeItem.Shortcut -> item.label
        is HomeItem.Builtin -> item.kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }
        is HomeItem.Stack -> "Widget stack"
        is HomeItem.Widget -> "Widget"
    }
    if (item is HomeItem.Widget || item is HomeItem.Builtin || item is HomeItem.Stack) {
        Box(Modifier.fillMaxWidth().height(cell * item.spanY).clip(KirieShapes.Inner).background(colors.sheet), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Widgets, label, Modifier.size(minOf(22.dp, cell / 2)), tint = colors.accent)
        }
    } else {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
            val size = Modifier.size(minOf(22.dp, cell / 2))
            if (app != null) Image(app.icon, null, size)
            else Icon(if (item is HomeItem.Folder) Icons.Rounded.Folder else Icons.Rounded.Apps, null, size, tint = colors.accent)
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontSize = 12.sp, color = colors.onAccentSoft))
        }
    }
}
