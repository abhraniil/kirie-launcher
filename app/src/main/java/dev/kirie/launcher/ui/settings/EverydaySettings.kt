package dev.kirie.launcher.ui.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ShortcutRepository
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.system.SystemActions

/** How many places Kirie's search looks in besides the apps. */
internal fun searchSourceCount(s: LauncherSettings): Int = listOf(
    s.searchCalculator, s.searchContacts, s.searchCalendar, s.searchSettings,
    s.searchShortcuts, s.searchQuickActions, s.searchWikipedia, s.webSearchFallback,
).count { it }

@Composable
internal fun SearchPage(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchContacts = granted) }
        if (!granted) Toast.makeText(context, "Kirie can't search contacts without permission", Toast.LENGTH_SHORT).show()
    }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchCalendar = granted) }
        if (!granted) Toast.makeText(context, "Kirie can't search your calendar without permission", Toast.LENGTH_SHORT).show()
    }
    Section("On your phone", note = "Apps are always searched. All of this stays on your phone.", keywords = "search") {
        SwitchRow("Contacts", "", s.searchContacts, icon = Icons.Rounded.Contacts) { v ->
            if (v && !SearchProviders.hasContactsPermission(context)) askContacts.launch(Manifest.permission.READ_CONTACTS)
            else onChange { it.copy(searchContacts = v) }
        }
        SwitchRow("Calendar", "", s.searchCalendar, icon = Icons.Rounded.Event) { v ->
            if (v && !SearchProviders.hasCalendarPermission(context)) askCalendar.launch(Manifest.permission.READ_CALENDAR)
            else onChange { it.copy(searchCalendar = v) }
        }
        SwitchRow("App shortcuts", "", s.searchShortcuts, icon = Icons.Rounded.TouchApp) { v -> onChange { it.copy(searchShortcuts = v) } }
        SwitchRow("Android settings", "Wi‑Fi, Bluetooth, Battery…", s.searchSettings, icon = Icons.Rounded.Settings) { v -> onChange { it.copy(searchSettings = v) } }
        SwitchRow("Calculator & units", "12*7, 10 km to mi", s.searchCalculator, icon = Icons.Rounded.Calculate) { v -> onChange { it.copy(searchCalculator = v) } }
        SwitchRow("Quick actions", "Call, text, timers, alarms, links", s.searchQuickActions, icon = Icons.Rounded.Bolt) { v -> onChange { it.copy(searchQuickActions = v) } }
    }
    Section("Online", keywords = "web internet search") {
        SwitchRow("Search the web", "Only when you tap it", s.webSearchFallback, icon = Icons.Rounded.Language) { v -> onChange { it.copy(webSearchFallback = v) } }
        SwitchRow("Wikipedia", "Sends what you type to Wikipedia", s.searchWikipedia, icon = Icons.AutoMirrored.Rounded.MenuBook) { v -> onChange { it.copy(searchWikipedia = v) } }
        PickerRow("Search engine", WebEngine.entries, s.webEngine, { it.label }, { v -> onChange { it.copy(webEngine = v) } })
    }
    Section("History", keywords = "search") {
        SwitchRow("Remember searches", "", s.searchHistory, icon = Icons.Rounded.History) { v -> onChange { it.copy(searchHistory = v) } }
        ActionRow("Clear history", "", {
            actions.clearSearchHistory()
            Toast.makeText(context, "Search history cleared", Toast.LENGTH_SHORT).show()
        }, icon = Icons.Rounded.Delete)
    }
}

@Composable
internal fun WallpaperPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    Section("Wallpaper") {
        LinkRow("Change wallpaper", icon = Icons.Rounded.Wallpaper) { SystemActions.pickWallpaper(context) }
        SliderRow(
            "Dim", s.wallpaperDim, LauncherSettings.WALLPAPER_DIMS.first()..LauncherSettings.WALLPAPER_DIMS.last(), step = 5, unit = "%",
            onValue = { v -> onChange { it.copy(wallpaperDim = v) } },
            valueText = { if (it == 0) "Off" else "$it%" },
        )
        SwitchRow("Shade behind the status bar", "", s.topShade) { v -> onChange { it.copy(topShade = v) } }
    }
    WallpaperRotationSection()
}

@Composable
internal fun DotsSection(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationStore.isAccessGranted(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationStore.isAccessGranted(context)
        onPauseOrDispose { }
    }
    Section("Notification dots", keywords = "badges count") {
        EnumSegments("Show", s.notificationDots, ::dotStyleName) { v -> onChange { it.copy(notificationDots = v) } }
        if (s.notificationDots != DotStyle.OFF && !allowed) {
            LinkRow("Allow notification access", "So Kirie knows which apps have news", warn = true, icon = Icons.Rounded.Notifications) {
                SystemActions.openNotificationAccess(context)
            }
        }
    }
}

/** Extras, below the pages: backups, the status bar and the home app. */
@Composable
internal fun PhoneSections(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    Section("Backup & import", note = "Reads backups from Kirie, Nova, Lawnchair and others. You see what's inside before anything changes.") {
        ActionRow("Back up now", "", actions.backup, icon = Icons.Rounded.FileUpload)
        ActionRow("Import a backup", "", actions.restore, icon = Icons.Rounded.FileDownload)
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed, icon = Icons.Rounded.Apps)
    }
    val context = LocalContext.current
    // Android only shares app shortcuts with the home app.
    var shortcutsAllowed by remember { mutableStateOf(ShortcutRepository(context).hasPermission()) }
    LifecycleResumeEffect(Unit) {
        shortcutsAllowed = ShortcutRepository(context).hasPermission()
        onPauseOrDispose { }
    }
    Section("Phone", keywords = "system app shortcuts launcher") {
        SwitchRow("Hide the status bar", "Swipe down from the top to see it", s.hideStatusBar, icon = Icons.Rounded.Smartphone) { v -> onChange { it.copy(hideStatusBar = v) } }
        LinkRow("Default home app", if (shortcutsAllowed) "" else "Choose Kirie to get app shortcuts on a long press", warn = !shortcutsAllowed, icon = Icons.Rounded.Home) {
            SystemActions.openDefaultHomeSettings(context)
        }
    }
}
