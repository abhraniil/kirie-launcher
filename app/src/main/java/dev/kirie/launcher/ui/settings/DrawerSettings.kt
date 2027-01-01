package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.system.ScreenLock
import dev.kirie.launcher.system.rememberScreenLockGate
import dev.kirie.launcher.ui.common.holdToConfirm
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.PaleGrey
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
    Section("Suggested apps", keywords = "app drawer recent most used") {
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
                DrawerTint.NONE -> disc(SolidColor(PaleGrey), rim = true)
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
    // With "Ask to unlock" on, bringing an app back or switching the lock off takes the same unlock
    // as opening the Private tab. Once per visit. A phone with no screen lock isn't asked anything.
    val gate = rememberScreenLockGate()
    var unlocked by remember { mutableStateOf(false) }
    fun guarded(title: String, action: () -> Unit) {
        if (unlocked || !s.privateLock) action()
        else gate.confirm(title) {
            unlocked = true
            action()
        }
    }
    Section("Hidden apps", keywords = "private") {
        if (inSearch()) ActionRow("Hidden apps", onClick = { open("drawer-hidden") }, value = "$hiddenCount hidden")
        SwitchRow("Private tab", "Hidden apps in a tab of their own", s.privateTab) { v -> onChange { it.copy(privateTab = v) } }
        if (s.privateTab) {
            val secure = remember { ScreenLock.isSecure(context) }
            SwitchRow(
                "Ask to unlock",
                if (secure) "Fingerprint, face or screen lock" else "Set a screen lock in Android settings first",
                s.privateLock && secure,
                enabled = secure,
            ) { v ->
                if (v) onChange { it.copy(privateLock = true) }
                else guarded("Turn off Ask to unlock") { onChange { it.copy(privateLock = false) } }
            }
        }
        if (s.pinnedApps.isNotEmpty()) {
            SettingRow(
                "Unpin all apps", "Hold to unpin",
                Modifier.holdToConfirm("Unpin all apps", KirieTheme.colors.well) { onChange { it.copy(pinnedApps = emptyList()) } },
            ) { RowValue("${s.pinnedApps.size} pinned") }
        }
        if (s.drawerFolders.isNotEmpty()) {
            val danger = KirieTheme.colors.danger
            SettingRow(
                "Remove all folders", "Hold to remove. Their apps go back to the list.",
                Modifier.holdToConfirm("Remove all folders", danger.copy(alpha = 0.18f)) { onChange { it.copy(drawerFolders = emptyList()) } },
                labelColor = danger,
            ) { RowValue(counted(s.drawerFolders.size, "folder")) }
        }
        // The list itself shows which apps are hidden, so with "Ask to unlock" it waits for the unlock too.
        if (s.privateLock && !unlocked && ScreenLock.isSecure(context)) {
            if (!inSearch()) ActionRow("Show hidden apps", value = "$hiddenCount hidden", onClick = { guarded("Show hidden apps") {} })
            return@Section
        }
        if (!inSearch()) {
            NoteText(if (hiddenCount == 0) "Tap an app to hide it. Its icons on the home screen stay." else "$hiddenCount hidden. Tap one to bring it back.")
        }
        AppGrid(
            apps, s.hiddenApps,
            onTap = { app ->
                if (app.key in s.hiddenApps) guarded("Show ${app.label}") { onChange { it.copy(hiddenApps = it.hiddenApps - app.key) } }
                else onChange { it.copy(hiddenApps = it.hiddenApps + app.key) }
            },
            onText = "Hidden", offText = "Shown", mark = AppMark.HIDDEN,
        )
    }
}
