package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemeMode
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.PaperSheet
import kotlin.math.roundToInt

/** Kirie settings. Each control writes straight to [LauncherSettings] via [onChange]. */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    PaperSheet(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Kirie settings", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Done") }
            }

            Section("Home screen")
            IntSlider("Columns", settings.gridColumns, LauncherSettings.COLUMNS_RANGE) { v -> onChange { it.copy(gridColumns = v) } }
            IntSlider("Rows", settings.gridRows, LauncherSettings.ROWS_RANGE) { v -> onChange { it.copy(gridRows = v) } }
            IntSlider("Dock icons", settings.dockSlots, LauncherSettings.DOCK_RANGE) { v -> onChange { it.copy(dockSlots = v) } }

            Section("Icons")
            IntSlider("Icon size (dp)", settings.iconSizeDp, LauncherSettings.ICON_SIZE_RANGE, step = 4) { v -> onChange { it.copy(iconSizeDp = v) } }
            SwitchRow("Show labels on home screen", settings.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } }

            Section("App drawer")
            IntSlider("Columns", settings.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE) { v -> onChange { it.copy(drawerColumns = v) } }

            Section("Look")
            ChoiceRow(
                label = "Theme",
                options = ThemeMode.entries,
                selected = settings.themeMode,
                name = { when (it) { ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" } },
            ) { v -> onChange { it.copy(themeMode = v) } }

            Section("Gestures")
            ChoiceRow("Swipe up", GestureAction.entries, settings.swipeUpAction, ::gestureName) { v -> onChange { it.copy(swipeUpAction = v) } }
            ChoiceRow("Swipe down", GestureAction.entries, settings.swipeDownAction, ::gestureName) { v -> onChange { it.copy(swipeDownAction = v) } }

            Section("System")
            OutlinedButton(onClick = { SystemActions.pickWallpaper(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Change wallpaper")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { SystemActions.openDefaultHomeSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Set Kirie as default home app")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun gestureName(action: GestureAction): String = when (action) {
    GestureAction.NONE -> "Nothing"
    GestureAction.OPEN_DRAWER -> "App drawer"
    GestureAction.NOTIFICATIONS -> "Notifications"
    GestureAction.KIRIE_SETTINGS -> "Kirie settings"
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(20.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 4.dp))
}

/** Integer slider that saves only when the finger lifts, so storage isn't written on every frame. */
@Composable
private fun IntSlider(label: String, value: Int, range: IntRange, step: Int = 1, onCommit: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val stepsBetween = ((range.last - range.first) / step) - 1
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, modifier = Modifier.weight(1f))
            Text(local.roundToInt().toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = {
                val v = (((local - range.first) / step).roundToInt() * step + range.first).coerceIn(range)
                if (v != value) onCommit(v)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = stepsBetween.coerceAtLeast(0),
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(label: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(name(option)) },
                )
            }
        }
    }
}
