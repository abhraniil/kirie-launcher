package dev.kirie.launcher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.MyTheme
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.settings.PillButton
import dev.kirie.launcher.ui.settings.PillRow
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.settings.accentName
import dev.kirie.launcher.ui.settings.dockBackgroundName
import dev.kirie.launcher.ui.settings.folderFillName
import dev.kirie.launcher.ui.settings.iconLookName
import dev.kirie.launcher.ui.settings.iconShapeName
import dev.kirie.launcher.ui.settings.labelColorName

/** Under the ready themes: the person's own, and the way to make one. */
@Composable
internal fun MyThemes(settings: LauncherSettings, onChange: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    var making by rememberSaveable { mutableStateOf(false) }
    val inUse = settings.myThemes.firstOrNull { it.matches(settings) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (settings.myThemes.isNotEmpty()) {
            PillRow(
                "Your themes", settings.myThemes, inUse, { it.name },
                { theme -> onChange { theme.apply(it) } },
                columns = 2,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            PillButton("Make a theme", { making = true }, primary = false)
            if (inUse != null) TextAction("Delete ${inUse.name}") { onChange { it.copy(myThemes = it.myThemes - inUse) } }
        }
    }
    if (making) ThemeMaker(settings, onChange) { making = false }
}

/** Each choice shows on the home screen at once; Save keeps them together under a name. */
@Composable
private fun ThemeMaker(settings: LauncherSettings, onChange: ((LauncherSettings) -> LauncherSettings) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf("Theme ${settings.myThemes.size + 1}") }
    FormDialog(
        "Make a theme",
        onClose,
        done = "Save",
        onDone = {
            onChange {
                val made = MyTheme.of(name.ifBlank { "My theme" }, it)
                it.copy(myThemes = (it.myThemes.filterNot { old -> old.name == made.name } + made).takeLast(MyTheme.MAX))
            }
            onClose()
        },
    ) {
        PaperField(name, { name = it.take(24) }, placeholder = "Name", modifier = Modifier.padding(bottom = 8.dp))
        PillRow("Accent colour", Accent.entries, settings.accent, { if (it == Accent.WALLPAPER) "Auto" else accentName(it) }, { v -> onChange { it.copy(accent = v) } })
        PillRow("Icon shape", IconShape.entries, settings.iconShape, ::iconShapeName, { v -> onChange { it.copy(iconShape = v) } })
        PillRow("Icon style", IconLook.entries, settings.iconLook, ::iconLookName, { v -> onChange { it.copy(iconLook = v) } })
        PillRow("App names", LabelColor.entries, settings.labelColor, ::labelColorName, { v -> onChange { it.copy(labelColor = v) } })
        PillRow("Folders", FolderFill.entries, settings.folderFill, ::folderFillName, { v -> onChange { it.copy(folderFill = v) } })
        PillRow("Dock", DockBackground.entries, settings.dockBackground, ::dockBackgroundName, { v -> onChange { it.copy(dockBackground = v) } })
    }
}
