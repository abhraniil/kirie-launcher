package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.PageEffect

/** Home > Grid: how many apps fit, and how pages behave. */
@Composable
internal fun GridTopic(s: LauncherSettings, onChange: Change) {
    Section("Grid", keywords = "home screen size layout pages") {
        val columns: (Int) -> Unit = { v -> onChange { it.copy(gridColumns = v) } }
        val rows: (Int) -> Unit = { v -> onChange { it.copy(gridRows = v) } }
        if (LocalSettingsQuery.current.isNotBlank()) {
            StepperRow("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, columns)
            StepperRow("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, rows)
        } else {
            StepperPairRow(
                "Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, columns,
                "Rows", s.gridRows, LauncherSettings.ROWS_RANGE, rows,
            )
        }
        EnumSegments("Side space", s.edgePadding, ::edgePaddingName) { v -> onChange { it.copy(edgePadding = v) } }
        PickerRow("Page swipe", PageEffect.entries, s.pageEffect, ::pageEffectName, { v -> onChange { it.copy(pageEffect = v) } })
    }
    Toggles(
        "Home screen",
        Toggle("App names", Icons.Rounded.TextFields, s.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } },
        Toggle("Page dots", Icons.Rounded.MoreHoriz, s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } },
        Toggle("Endless pages", Icons.Rounded.AllInclusive, s.loopPages) { v -> onChange { it.copy(loopPages = v) } },
        Toggle("Lock layout", Icons.Rounded.Lock, s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } },
        keywords = "pages",
    )
}

@Composable
internal fun DockTopic(s: LauncherSettings, onChange: Change) {
    Section("Dock") {
        StepperRow("Icons", s.dockSlots, LauncherSettings.DOCK_RANGE, { v -> onChange { it.copy(dockSlots = v) } }, description = if (s.dockSlots == 0) "Dock hidden" else "")
        if (s.dockSlots > 0) {
            EnumSegments("Background", s.dockBackground, ::dockBackgroundName) { v -> onChange { it.copy(dockBackground = v) } }
            SwitchRow("App names", "", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
        }
    }
}

/** Home > Widgets: what fills the home screen, and starting over. */
@Composable
internal fun WidgetsTopic(actions: SettingsActions) {
    var confirmReset by remember { mutableStateOf(false) }
    Section("Widgets", keywords = "home screen") {
        ActionRow("Add a widget", "From Kirie or your apps", actions.openWidgets, icon = Icons.Rounded.Add)
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed, icon = Icons.Rounded.Apps)
        ActionRow("Reset home screen", "Removes every icon, folder and widget", { confirmReset = true }, danger = true, icon = Icons.Rounded.RestartAlt)
    }
    if (confirmReset) {
        ConfirmDialog(
            title = "Reset home screen?",
            message = "Every icon, folder and widget leaves the home screen and dock. Your apps stay installed.",
            confirm = "Reset",
            onConfirm = {
                confirmReset = false
                actions.resetLayout()
            },
            onDismiss = { confirmReset = false },
        )
    }
}
