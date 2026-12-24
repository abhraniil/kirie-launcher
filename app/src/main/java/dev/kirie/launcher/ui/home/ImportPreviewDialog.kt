package dev.kirie.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.ImportPreview
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.ui.common.ButtonTone
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** Shows what an import holds, in big numbers, and asks before the home screen is replaced. */
@Composable
fun ImportPreviewDialog(preview: ImportPreview, onConfirm: () -> Unit, onDismiss: () -> Unit) {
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
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
        is ImportPreview.KirieBackup -> {
            val layout = preview.contents.layout
            val widgets = layout.widgetCount()
            ImportDialog(
                title = "Restore this backup?",
                counts = listOf(
                    "page" to layout.usedPageCount,
                    "app" to layout.appCount(),
                    "folder" to layout.items.count { it is HomeItem.Folder },
                    "widget" to widgets,
                ),
                notes = listOfNotNull(
                    "Your home screen, settings and app edits will be replaced.",
                    WIDGET_NOTE.takeIf { widgets > 0 },
                ),
                confirm = "Restore",
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }
}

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

@Composable
private fun ImportDialog(
    title: String,
    counts: List<Pair<String, Int>>,
    notes: List<String>,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DismissOnHome(onDismiss)
        KirieSheet(Modifier.padding(horizontal = 20.dp).widthIn(max = 440.dp).fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
                Text(
                    title,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp, color = colors.ink),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                // Three to a row; what the file doesn't have isn't shown.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 18.dp)) {
                    counts.filter { it.second > 0 }.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (noun, n) -> CountTile(n, noun, Modifier.weight(1f)) }
                        }
                    }
                }
                notes.forEach {
                    Text(
                        it,
                        style = TextStyle(fontFamily = Brand, fontSize = 14.5.sp, lineHeight = 20.sp, color = colors.muted),
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                ) {
                    KirieButton("Cancel", onDismiss, tone = ButtonTone.PLAIN)
                    KirieButton(confirm, onConfirm, tone = ButtonTone.FILLED)
                }
            }
        }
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
            .background(colors.card, KirieShapes.Inner)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
        Text("$n", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = colors.accent))
        Text(if (n == 1) noun else "${noun}s", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.ink))
    }
}

private fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"
