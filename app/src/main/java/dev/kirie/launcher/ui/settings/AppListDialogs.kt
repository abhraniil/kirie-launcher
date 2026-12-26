package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.FormDialog

/** The person's apps in a grid on a sheet, the ones already chosen first. A tap adds or takes away. */
@Composable
internal fun AppSwitchDialog(
    title: String,
    apps: List<AppInfo>,
    chosen: Set<String>,
    onText: String,
    offText: String,
    onToggle: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit,
) = FormDialog(title, onDismiss) {
    AppGrid(apps, chosen, { onToggle(it, it.key !in chosen) }, onText, offText)
}
