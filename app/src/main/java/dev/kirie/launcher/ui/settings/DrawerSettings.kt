package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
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
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.system.ScreenLock
import dev.kirie.launcher.ui.theme.KirieTheme

/** The Drawer tab: how the apps are laid out, what is behind them and where the search field is. */
@Composable
internal fun DrawerTab(s: LauncherSettings, onChange: Change, pages: @Composable () -> Unit) {
    val colors = KirieTheme.colors
    Section("Layout", keywords = "app drawer sorting order grid list") {
        EnumSegments("Style", s.drawerStyle, ::drawerStyleName) { v -> onChange { it.copy(drawerStyle = v) } }
        EnumSegments("Sort by", s.drawerSort, ::drawerSortName) { v -> onChange { it.copy(drawerSort = v) } }
        // A list has one app per row and always its name, so the rest only counts for the grid styles.
        if (s.drawerStyle != DrawerStyle.LIST) {
            StepperRow("Columns", s.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE, { v -> onChange { it.copy(drawerColumns = v) } })
            EnumSegments("Icon size", s.drawerIconSize, ::drawerIconSizeName) { v -> onChange { it.copy(drawerIconSize = v) } }
            SwitchRow("App names", "", s.drawerLabels) { v -> onChange { it.copy(drawerLabels = v) } }
        }
        EnumSegments("Suggested apps", s.drawerSuggested, ::suggestedName) { v -> onChange { it.copy(drawerSuggested = v) } }
    }
    pages()
    Section("Background", keywords = "app drawer glass") {
        EnumSegments("Style", s.drawerBackground, ::drawerBackgroundName) { v -> onChange { it.copy(drawerBackground = v) } }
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
                    DrawerTint.ACCENT -> colors.onAccent
                    else -> if (Color(tint.color).luminance() > 0.36f) Color.Black else Color.White
                }
            },
        ) { tint, isSelected ->
            when (tint) {
                DrawerTint.NONE -> {
                    drawCircle(colors.well)
                    if (!isSelected) drawLine(colors.muted, Offset(size.width * 0.32f, size.height * 0.68f), Offset(size.width * 0.68f, size.height * 0.32f), 2.dp.toPx())
                }
                DrawerTint.ACCENT -> drawCircle(colors.accent)
                else -> drawCircle(Color(tint.color))
            }
        }
    }
    Section("Search field", keywords = "drawer bar") {
        EnumSegments("Position", s.searchBarPosition, ::searchPositionName) { v -> onChange { it.copy(searchBarPosition = v) } }
        if (s.searchBarPosition != SearchBarPosition.HIDDEN) {
            SwitchRow("Open the keyboard", "", s.autoOpenKeyboard) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
        }
    }
}

/** Which tabs the drawer has, and which apps stay out of it. */
@Composable
internal fun DrawerTabsAndHiddenPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    DrawerTabsSection(s, onChange, apps)
    HiddenAppsSection(s, onChange, apps)
}

@Composable
private fun HiddenAppsSection(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var editingHidden by remember { mutableStateOf(false) }
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    Section("Hidden & private", note = "Long-press an app in the drawer to hide it, pin it or put it in a folder.") {
        ActionRow("Hidden apps", "", { editingHidden = true }, value = if (hiddenCount == 0) "None" else counted(hiddenCount, "app"), icon = Icons.Rounded.VisibilityOff)
        SwitchRow("Private tab", "Hidden apps in a tab of their own", s.privateTab, icon = Icons.Rounded.Lock) { v -> onChange { it.copy(privateTab = v) } }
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
                ActionRow("Unpin all apps", "", { onChange { it.copy(pinnedApps = emptyList()) } }, value = "${s.pinnedApps.size} pinned", icon = Icons.Rounded.PushPin)
            }
            if (s.drawerFolders.isNotEmpty()) {
                ActionRow(
                    "Remove all folders", "Their apps go back to the list", { onChange { it.copy(drawerFolders = emptyList()) } },
                    value = counted(s.drawerFolders.size, "folder"), danger = true, icon = Icons.Rounded.Folder,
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
