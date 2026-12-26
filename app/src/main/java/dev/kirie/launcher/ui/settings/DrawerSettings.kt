package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.system.ScreenLock
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.accentColor

/** Drawer > Layout. A list has one app per row and always its name, so the rest only counts for the grids. */
@Composable
internal fun DrawerLayoutTopic(s: LauncherSettings, onChange: Change) {
    Section("Layout", keywords = "app drawer sorting order grid list") {
        EnumSegments("Style", s.drawerStyle, ::drawerStyleName, labelled = false) { v -> onChange { it.copy(drawerStyle = v) } }
        if (s.drawerStyle != DrawerStyle.LIST) {
            StepperRow("Columns", s.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE, { v -> onChange { it.copy(drawerColumns = v) } })
        }
        PickerRow("Order", DrawerSort.entries, s.drawerSort, ::drawerSortName, { v -> onChange { it.copy(drawerSort = v) } })
        if (s.drawerStyle != DrawerStyle.LIST) {
            SwitchRow("App names", "", s.drawerLabels) { v -> onChange { it.copy(drawerLabels = v) } }
        }
    }
}

/** Drawer > Suggested: the row of apps over all the others. */
@Composable
internal fun SuggestedTopic(s: LauncherSettings, onChange: Change) {
    Section("Suggested", keywords = "app drawer recent most used") {
        EnumSegments("Suggested apps", s.drawerSuggested, ::suggestedName, labelled = false) { v -> onChange { it.copy(drawerSuggested = v) } }
        NoteText(
            when (s.drawerSuggested) {
                SuggestedApps.OFF -> "A row of apps you may want next, at the top of the drawer."
                SuggestedApps.MOST_USED -> "The apps you open most."
                SuggestedApps.RECENT -> "The apps you opened last."
                SuggestedApps.FOR_NOW -> "The apps you usually open at this time of day."
            },
        )
    }
}

@Composable
internal fun DrawerBackgroundTopic(s: LauncherSettings, onChange: Change) {
    val colors = KirieTheme.colors
    // The launcher's accent, not the blue of settings.
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val accent = remember(s.accent, dark) { accentColor(context, s.accent, dark) }
    Section("Background", keywords = "app drawer glass") {
        EnumSegments("Style", s.drawerBackground, ::drawerBackgroundName, labelled = false) { v -> onChange { it.copy(drawerBackground = v) } }
        if (s.drawerBackground != DrawerBackground.PAPER) {
            SliderRow(
                if (s.drawerBackground == DrawerBackground.CLEAR) "Dim" else "Opacity",
                s.drawerOpacity, LauncherSettings.DRAWER_OPACITY_RANGE, step = 5, unit = "%",
                onValue = { v -> onChange { it.copy(drawerOpacity = v) } },
            )
        }
        SwatchRow(
            "Tint",
            DrawerTint.entries,
            s.drawerTint,
            ::drawerTintName,
            { v -> onChange { it.copy(drawerTint = v) } },
            checkColor = { tint ->
                when (tint) {
                    DrawerTint.NONE -> colors.ink
                    else -> if ((if (tint == DrawerTint.ACCENT) accent else Color(tint.color)).luminance() > 0.36f) Color.Black else Color.White
                }
            },
            labelled = false,
        ) { tint, isSelected ->
            when (tint) {
                DrawerTint.NONE -> {
                    drawCircle(colors.well)
                    if (!isSelected) drawLine(colors.muted, Offset(size.width * 0.32f, size.height * 0.68f), Offset(size.width * 0.68f, size.height * 0.32f), 2.dp.toPx())
                }
                DrawerTint.ACCENT -> drawCircle(accent)
                else -> drawCircle(Color(tint.color))
            }
        }
    }
}

@Composable
internal fun HiddenAppsTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var editingHidden by remember { mutableStateOf(false) }
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    Section("Hidden", keywords = "private apps") {
        ActionRow("Hidden apps", "", { editingHidden = true }, value = if (hiddenCount == 0) "None" else counted(hiddenCount, "app"))
        SwitchRow("Private tab", "Hidden apps in a tab of their own", s.privateTab) { v -> onChange { it.copy(privateTab = v) } }
        if (s.privateTab) {
            val secure = remember { ScreenLock.isSecure(context) }
            SwitchRow(
                "Ask to unlock",
                if (secure) "Fingerprint, face or screen lock" else "Set a screen lock in Android settings first",
                s.privateLock && secure,
                enabled = secure,
            ) { v -> onChange { it.copy(privateLock = v) } }
        }
    }
    if (s.pinnedApps.isNotEmpty() || s.drawerFolders.isNotEmpty()) {
        Section("Pins & folders") {
            if (s.pinnedApps.isNotEmpty()) {
                ActionRow("Unpin all apps", "", { onChange { it.copy(pinnedApps = emptyList()) } }, value = "${s.pinnedApps.size} pinned")
            }
            if (s.drawerFolders.isNotEmpty()) {
                ActionRow(
                    "Remove all folders", "Their apps go back to the list", { onChange { it.copy(drawerFolders = emptyList()) } },
                    value = counted(s.drawerFolders.size, "folder"), danger = true,
                )
            }
        }
    }
    if (editingHidden) {
        HiddenAppsDialog(apps, s.hiddenApps, onToggle = { app, hide ->
            onChange { it.copy(hiddenApps = if (hide) it.hiddenApps + app.key else it.hiddenApps - app.key) }
        }, onDismiss = { editingHidden = false })
    }
}
