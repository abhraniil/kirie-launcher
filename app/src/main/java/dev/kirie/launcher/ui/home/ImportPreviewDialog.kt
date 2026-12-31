package dev.kirie.launcher.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ImportPreview
import dev.kirie.launcher.data.BackupProblem
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.settings.NoteText
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/** Shows what an import holds, in big numbers, and asks before the home screen is replaced. */
@Composable
fun ImportPreviewDialog(preview: ImportPreview, work: Work, onConfirm: () -> Unit, onDismiss: () -> Unit) {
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
                confirm = "Import",
                work = work,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
        is ImportPreview.KirieBackup -> {
            val layout = preview.contents.layout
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
) {
    FormDialog(title, onDismiss, done = confirm, onDone = onConfirm, side = { if (work == Work.IDLE) TextAction("Cancel", onDismiss) }, work = work) {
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
