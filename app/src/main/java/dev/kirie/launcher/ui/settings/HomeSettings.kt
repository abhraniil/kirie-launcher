package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.KirieTheme

/** The Home tab: a little phone with the grid on it beside its steppers, and the names switch. */
@Composable
internal fun HomeEssentials(s: LauncherSettings, onChange: Change) {
    val columns: (Int) -> Unit = { v -> onChange { it.copy(gridColumns = v) } }
    val rows: (Int) -> Unit = { v -> onChange { it.copy(gridRows = v) } }
    val dock: (Int) -> Unit = { v -> onChange { it.copy(dockSlots = v) } }
    val names: @Composable () -> Unit = {
        SwitchRow("App names", "", s.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } }
    }
    if (LocalSettingsQuery.current.isNotBlank()) {
        Section("Home screen grid", keywords = "size layout") {
            StepperRow("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, columns)
            StepperRow("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, rows)
            StepperRow("Dock icons", s.dockSlots, LauncherSettings.DOCK_RANGE, dock, description = if (s.dockSlots == 0) "Hidden" else "")
            names()
        }
        return
    }
    Tiles(Modifier.padding(top = 20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(KirieTheme.colors.card)
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            GridPreview(s, Modifier.width(104.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GridStepper("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, columns)
                GridStepper("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, rows)
                GridStepper("Dock icons", s.dockSlots, LauncherSettings.DOCK_RANGE, dock)
            }
        }
        names()
    }
}

/** A stepper for a narrow column: the name over its − value + buttons. */
@Composable
private fun GridStepper(label: String, value: Int, range: IntRange, onValue: (Int) -> Unit) {
    Column {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = supportingStyle(), modifier = Modifier.padding(start = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepButton(label, -1, value, range, onValue)
            StepperNumber(value, Modifier.weight(1f))
            StepButton(label, 1, value, range, onValue)
        }
    }
}

@Composable
internal fun HomeLayoutPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    HomePreview(s, apps)
    Section("Layout", keywords = "grid pages") {
        EnumSegments("Space at the sides", s.edgePadding, ::edgePaddingName) { v -> onChange { it.copy(edgePadding = v) } }
        SwitchRow("Page dots", "", s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } }
        SwitchRow("Endless pages", "The last page leads back to the first", s.loopPages) { v -> onChange { it.copy(loopPages = v) } }
        SwitchRow("Lock layout", "Nothing moves by accident", s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } }
    }
}

@Composable
internal fun HomeDockPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    HomePreview(s, apps)
    Section("Dock") {
        StepperRow("Icons", s.dockSlots, LauncherSettings.DOCK_RANGE, { v -> onChange { it.copy(dockSlots = v) } }, description = if (s.dockSlots == 0) "Dock hidden" else "")
        EnumSegments("Background", s.dockBackground, ::dockBackgroundName) { v -> onChange { it.copy(dockBackground = v) } }
        SwitchRow("App names", "", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
        SwitchRow("Line above", "", s.dockDivider) { v -> onChange { it.copy(dockDivider = v) } }
    }
}

@Composable
internal fun HomeWidgetsPage(actions: SettingsActions) {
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
