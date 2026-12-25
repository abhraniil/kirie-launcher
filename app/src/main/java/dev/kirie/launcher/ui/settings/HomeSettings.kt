package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.PageEffect

/** The Home tab: everything about the home screen but the search bar, which has a page of its own. */
@Composable
internal fun HomeTab(s: LauncherSettings, onChange: Change, actions: SettingsActions, searchBar: @Composable () -> Unit) {
    Section("Grid", keywords = "home screen size layout") {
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
        SwitchRow("App names", "", s.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } }
        EnumSegments("Side space", s.edgePadding, ::edgePaddingName) { v -> onChange { it.copy(edgePadding = v) } }
    }
    searchBar()
    Section("Dock") {
        StepperRow("Icons", s.dockSlots, LauncherSettings.DOCK_RANGE, { v -> onChange { it.copy(dockSlots = v) } }, description = if (s.dockSlots == 0) "Dock hidden" else "")
        if (s.dockSlots > 0) {
            EnumSegments("Background", s.dockBackground, ::dockBackgroundName) { v -> onChange { it.copy(dockBackground = v) } }
            SwitchRow("App names", "", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
            SwitchRow("Line above", "", s.dockDivider) { v -> onChange { it.copy(dockDivider = v) } }
        }
    }
    Section("Pages", keywords = "home screen swipe") {
        SwitchRow("Page dots", "", s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } }
        SwitchRow("Endless pages", "The last page leads back to the first", s.loopPages) { v -> onChange { it.copy(loopPages = v) } }
        PickerRow("Swipe effect", PageEffect.entries, s.pageEffect, ::pageEffectName, { v -> onChange { it.copy(pageEffect = v) } })
        SwitchRow("Lock layout", "Nothing moves by accident", s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } }
    }
    HomeWidgetsSection(actions)
}

@Composable
private fun HomeWidgetsSection(actions: SettingsActions) {
    var confirmReset by remember { mutableStateOf(false) }
    Section("Widgets & reset") {
        ActionRow("Add a widget", "From Kirie or your apps", actions.openWidgets, icon = Icons.Rounded.Add)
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
