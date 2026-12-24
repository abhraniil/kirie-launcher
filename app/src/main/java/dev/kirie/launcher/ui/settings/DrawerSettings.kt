package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Modifier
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
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.system.ScreenLock
import dev.kirie.launcher.ui.theme.KirieTheme

/** The Drawer tab: how the apps are laid out and in which order. */
@Composable
internal fun DrawerEssentials(s: LauncherSettings, onChange: Change) {
    val rows: @Composable () -> Unit = {
        EnumSegments("Style", s.drawerStyle, ::drawerStyleName) { v -> onChange { it.copy(drawerStyle = v) } }
        EnumSegments("Sort by", s.drawerSort, ::drawerSortName) { v -> onChange { it.copy(drawerSort = v) } }
        // A list has one app per row, so columns only count for the grid styles.
        if (s.drawerStyle != DrawerStyle.LIST || LocalSettingsQuery.current.isNotBlank()) {
            StepperRow("Columns", s.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE, { v -> onChange { it.copy(drawerColumns = v) } })
        }
    }
    if (LocalSettingsQuery.current.isNotBlank()) {
        Section("App drawer", keywords = "sorting order grid list", rows = rows)
    } else {
        Spacer(Modifier.height(20.dp))
        Tiles(rows = rows)
    }
}

@Composable
internal fun DrawerLookPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val colors = KirieTheme.colors
    DrawerPreview(s, apps)
    Section("Drawer background") {
        EnumSegments("Background", s.drawerBackground, ::drawerBackgroundName) { v -> onChange { it.copy(drawerBackground = v) } }
        if (s.drawerBackground != DrawerBackground.PAPER) {
            SliderRow(
                if (s.drawerBackground == DrawerBackground.CLEAR) "Dim" else "Opacity",
                s.drawerOpacity, LauncherSettings.DRAWER_OPACITY_RANGE, step = 5, unit = "%",
                onValue = { v -> onChange { it.copy(drawerOpacity = v) } },
            )
            val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            SwitchRow("Blur the wallpaper", if (canBlur) "" else "Needs Android 12", s.drawerBlur && canBlur, enabled = canBlur) { v ->
                onChange { it.copy(drawerBlur = v) }
            }
        }
        if (s.drawerBackground != DrawerBackground.CLEAR) {
            EnumSegments("Corners", s.drawerCorners, ::drawerCornersName) { v -> onChange { it.copy(drawerCorners = v) } }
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
    Section("Drawer apps") {
        if (s.drawerStyle != DrawerStyle.LIST) {
            EnumSegments("Icon size", s.drawerIconSize, ::drawerIconSizeName) { v -> onChange { it.copy(drawerIconSize = v) } }
            EnumSegments("Row spacing", s.drawerSpacing, ::drawerSpacingName) { v -> onChange { it.copy(drawerSpacing = v) } }
            SwitchRow("App names", "", s.drawerLabels) { v -> onChange { it.copy(drawerLabels = v) } }
        }
        EnumSegments("Opening animation", s.drawerAnimation, ::drawerAnimationName) { v -> onChange { it.copy(drawerAnimation = v) } }
    }
}

@Composable
internal fun DrawerListPage(s: LauncherSettings, onChange: Change) {
    Section("App list") {
        EnumSegments("Suggested apps", s.drawerSuggested, ::suggestedName, description = "A row above the list") { v -> onChange { it.copy(drawerSuggested = v) } }
        SwitchRow("Mark new apps", "A dot until you first open them", s.drawerNewDot) { v -> onChange { it.copy(drawerNewDot = v) } }
        if (s.drawerSort == DrawerSort.A_TO_Z && s.drawerStyle != DrawerStyle.PAGED) {
            SwitchRow("A–Z scrubber", "Slide along the letters to jump", s.drawerScrubber) { v -> onChange { it.copy(drawerScrubber = v) } }
        }
        if (s.drawerSort == DrawerSort.A_TO_Z && s.drawerStyle == DrawerStyle.LIST) {
            SwitchRow("Letter headings", "", s.drawerLetterHeaders) { v -> onChange { it.copy(drawerLetterHeaders = v) } }
        }
    }
}

@Composable
internal fun DrawerAppsPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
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

@Composable
internal fun DrawerSearchPage(s: LauncherSettings, onChange: Change) {
    Section("Search field", keywords = "drawer bar") {
        EnumSegments(
            "Position", s.searchBarPosition, ::searchPositionName,
            description = if (s.searchBarPosition == SearchBarPosition.HIDDEN) "Shows only when you search from home" else "",
        ) { v -> onChange { it.copy(searchBarPosition = v) } }
        if (s.searchBarPosition != SearchBarPosition.HIDDEN) {
            SwitchRow("Open the keyboard", "Type as soon as the drawer opens", s.autoOpenKeyboard) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
        }
    }
}
