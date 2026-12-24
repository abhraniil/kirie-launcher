package dev.kirie.launcher.ui.home

import androidx.compose.runtime.Composable
import dev.kirie.launcher.ImportPreview
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.importer.ImportSummary
import dev.kirie.launcher.ui.settings.ConfirmDialog

/** Shows what an import holds and asks before the home screen is replaced. */
@Composable
fun ImportPreviewDialog(preview: ImportPreview, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    when (preview) {
        is ImportPreview.FromLauncher -> ConfirmDialog(
            title = "Import from ${preview.result.source}?",
            message = ImportSummary.describe(preview.result),
            confirm = "Import",
            onConfirm = onConfirm,
            onDismiss = onDismiss,
        )
        is ImportPreview.KirieBackup -> {
            val layout = preview.contents.layout
            val widgets = layout.items.sumOf { item ->
                when (item) {
                    is HomeItem.Widget, is HomeItem.Builtin -> 1
                    is HomeItem.Stack -> item.widgets.size
                    else -> 0
                }.toInt()
            }
            // Apps inside folders count too, as in the preview of other launchers' backups.
            val apps = layout.items.sumOf { item ->
                when (item) {
                    is HomeItem.App, is HomeItem.Shortcut -> 1
                    is HomeItem.Folder -> item.appKeys.size
                    else -> 0
                }
            }
            val folders = layout.items.count { it is HomeItem.Folder }
            val pages = layout.usedPageCount
            ConfirmDialog(
                title = "Restore this backup?",
                message = buildString {
                    // What's inside, as the import page promises, then what restoring does.
                    append("It holds ${count(apps, "app")}, ${count(folders, "folder")} and ${count(widgets, "widget")}")
                    append(" on ${count(pages, "home page")}. ")
                    append("Your settings, home screen and app edits will be replaced by the ones in the file.")
                    if (widgets > 0) append(" Widgets come back in their places; any that show “Tap to add” need one tap (Android asks first).")
                },
                confirm = "Restore",
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }
}

private fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"
