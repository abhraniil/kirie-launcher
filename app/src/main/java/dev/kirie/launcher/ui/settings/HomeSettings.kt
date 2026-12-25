package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import dev.kirie.launcher.data.EdgePadding
import dev.kirie.launcher.data.LauncherSettings

/** Home > Grid: how many apps fit on a page. */
@Composable
internal fun GridTopic(s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    Section("Grid", keywords = "home screen size layout") {
        StepperRow("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, { v -> onChange { it.copy(gridColumns = v) } })
        StepperRow("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, { v -> onChange { it.copy(gridRows = v) } })
        PickerRow("Side space", EdgePadding.entries, s.edgePadding, ::edgePaddingName, { v -> onChange { it.copy(edgePadding = v) } })
        NavRow("More", "Page dots, lock layout") { open("grid/more") }
    }
}

/** Home > Grid > Pages: how the home screen's pages behave. */
@Composable
internal fun PagesTopic(s: LauncherSettings, onChange: Change) {
    Section("Pages", keywords = "home screen loop") {
        SwitchRow("Page dots", "", s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } }
        SwitchRow("Endless pages", "The first page follows the last", s.loopPages) { v -> onChange { it.copy(loopPages = v) } }
        SwitchRow("Lock layout", "Nothing moves by accident", s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } }
    }
}

@Composable
internal fun DockTopic(s: LauncherSettings, onChange: Change) {
    Section("Dock") {
        StepperRow("Apps", s.dockSlots, LauncherSettings.DOCK_RANGE, { v -> onChange { it.copy(dockSlots = v) } }, description = if (s.dockSlots == 0) "Dock hidden" else "")
        if (s.dockSlots > 0) {
            EnumSegments("Background", s.dockBackground, ::dockBackgroundName, labelled = false) { v -> onChange { it.copy(dockBackground = v) } }
            SwitchRow("App names", "", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
        }
    }
}
