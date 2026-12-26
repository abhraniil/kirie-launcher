package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.system.ScreenLock
import dev.kirie.launcher.ui.theme.accentColor

/** Drawer > Layout. A list has one app per row and always its name, so the rest only counts for the grids. */
@Composable
internal fun DrawerLayoutTopic(s: LauncherSettings, onChange: Change) {
    Section("Layout", keywords = "app drawer sorting order grid list") {
        EnumSegments("Style", s.drawerStyle, ::drawerStyleName, labelled = false) { v -> onChange { it.copy(drawerStyle = v) } }
        if (s.drawerStyle != DrawerStyle.LIST) {
            StepperRow("Columns", s.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE, { v -> onChange { it.copy(drawerColumns = v) } })
        }
        PillRow("Order", DrawerSort.entries, s.drawerSort, ::drawerSortName, { v -> onChange { it.copy(drawerSort = v) } })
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
    val accent = launcherAccent(s)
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
                    DrawerTint.NONE -> Color.Black
                    else -> if ((if (tint == DrawerTint.ACCENT) accent else Color(tint.color)).luminance() > 0.36f) Color.Black else Color.White
                }
            },
            labelled = false,
        ) { tint, _ ->
            when (tint) {
                DrawerTint.NONE -> disc(SolidColor(Color(0xFFF3F4F6)), rim = true)
                DrawerTint.ACCENT -> disc(SolidColor(accent))
                else -> disc(SolidColor(Color(tint.color)), rim = tint == DrawerTint.SUMI)
            }
        }
    }
}

/** The launcher's own accent, for what shows it. Settings itself never takes it. */
@Composable
internal fun launcherAccent(s: LauncherSettings): Color {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    return remember(s.accent, dark) { accentColor(context, s.accent, dark) }
}

/** Drawer > Hidden: tap an app to hide it, tap it again to bring it back. */
@Composable
internal fun HiddenAppsTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>, open: (String) -> Unit) {
    val context = LocalContext.current
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    Section("Hidden", keywords = "private apps") {
        if (inSearch()) ActionRow("Hidden apps", onClick = { open("drawer-hidden") }, value = "$hiddenCount hidden")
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
        if (s.pinnedApps.isNotEmpty()) {
            ActionRow("Unpin all apps", "", { onChange { it.copy(pinnedApps = emptyList()) } }, value = "${s.pinnedApps.size} pinned")
        }
        if (s.drawerFolders.isNotEmpty()) {
            ActionRow(
                "Remove all folders", "Their apps go back to the list", { onChange { it.copy(drawerFolders = emptyList()) } },
                value = counted(s.drawerFolders.size, "folder"), danger = true,
            )
        }
        if (!inSearch()) {
            NoteText(if (hiddenCount == 0) "Tap an app to hide it from the drawer and from search." else "$hiddenCount hidden from the drawer and from search. Tap one to bring it back.")
        }
        AppGrid(
            apps, s.hiddenApps,
            onTap = { app -> onChange { it.copy(hiddenApps = if (app.key in it.hiddenApps) it.hiddenApps - app.key else it.hiddenApps + app.key) } },
            onText = "Hidden", offText = "Shown", mark = AppMark.HIDDEN,
        )
    }
}
