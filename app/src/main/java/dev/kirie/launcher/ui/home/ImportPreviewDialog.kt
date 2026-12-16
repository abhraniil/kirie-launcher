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
            val widgets = preview.contents.layout.items.count { it is HomeItem.Widget }
            ConfirmDialog(
                title = "Restore this backup?",
                message = buildString {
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
