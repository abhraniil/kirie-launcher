package dev.kirie.launcher.ui.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RestartAlt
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
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.ShortcutRepository
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.system.SystemActions

@Composable
internal fun SearchTopic(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchContacts = granted) }
        if (!granted) Toast.makeText(context, "Kirie can't search contacts without permission", Toast.LENGTH_SHORT).show()
    }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchCalendar = granted) }
        if (!granted) Toast.makeText(context, "Kirie can't search your calendar without permission", Toast.LENGTH_SHORT).show()
    }
    val hidden = s.searchBarPosition == SearchBarPosition.HIDDEN
    Section("Search", keywords = "drawer field") {
        EnumSegments("Field", s.searchBarPosition, ::searchPositionName) { v -> onChange { it.copy(searchBarPosition = v) } }
    }
    Choices(
        "Search in",
        listOfNotNull(
            Toggle("Contacts", Icons.Rounded.Contacts, s.searchContacts) { v ->
                if (v && !SearchProviders.hasContactsPermission(context)) askContacts.launch(Manifest.permission.READ_CONTACTS)
                else onChange { it.copy(searchContacts = v) }
            },
            Toggle("Calendar", Icons.Rounded.Event, s.searchCalendar) { v ->
                if (v && !SearchProviders.hasCalendarPermission(context)) askCalendar.launch(Manifest.permission.READ_CALENDAR)
                else onChange { it.copy(searchCalendar = v) }
            },
            Toggle("The web", Icons.Rounded.Language, s.webSearchFallback, note = "When you tap it") { v -> onChange { it.copy(webSearchFallback = v) } },
            Toggle("Wikipedia", Icons.AutoMirrored.Rounded.MenuBook, s.searchWikipedia, note = "Sees what you type") { v -> onChange { it.copy(searchWikipedia = v) } },
            // Also under Home > Search bar; the settings search needs it only once.
            enginePick(s, onChange).takeIf { LocalSettingsQuery.current.isBlank() || !s.homeSearchBar },
            Toggle("Open keyboard", Icons.Rounded.Keyboard, s.autoOpenKeyboard && !hidden, enabled = !hidden) { v -> onChange { it.copy(autoOpenKeyboard = v) } },
            Toggle("History", Icons.Rounded.History, s.searchHistory) { v -> onChange { it.copy(searchHistory = v) } },
            Action("Clear history", Icons.Rounded.Delete) {
                actions.clearSearchHistory()
                Toast.makeText(context, "Search history cleared", Toast.LENGTH_SHORT).show()
            },
        ),
        keywords = "internet search",
    )
}

@Composable
internal fun WallpaperTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    Section("Wallpaper") {
        LinkRow("Change wallpaper", icon = Icons.Rounded.Wallpaper) { SystemActions.pickWallpaper(context) }
        SliderRow(
            "Dim", s.wallpaperDim, LauncherSettings.WALLPAPER_DIMS.first()..LauncherSettings.WALLPAPER_DIMS.last(), step = 5, unit = "%",
            onValue = { v -> onChange { it.copy(wallpaperDim = v) } },
            valueText = { if (it == 0) "Off" else "$it%" },
        )
    }
    WallpaperRotationSection()
}

/** Notification dots, as rows of the Icons section. */
@Composable
internal fun DotsRows(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationStore.isAccessGranted(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationStore.isAccessGranted(context)
        onPauseOrDispose { }
    }
    EnumSegments("Notification dots", s.notificationDots, ::dotStyleName) { v -> onChange { it.copy(notificationDots = v) } }
    if (s.notificationDots != DotStyle.OFF && !allowed) {
        LinkRow("Allow notification access", "", warn = true, icon = Icons.Rounded.Notifications) { SystemActions.openNotificationAccess(context) }
    }
}

/** Extras > Backup: saving everything, moving in from another launcher, and starting over. */
@Composable
internal fun BackupTopic(actions: SettingsActions) {
    val context = LocalContext.current
    Section("Backup", keywords = "restore") {
        ActionRow("Back up now", "Settings, home screen and app edits", actions.backup, icon = Icons.Rounded.FileUpload)
        ActionRow("Import a backup", "From Kirie, Nova, Lawnchair and others", actions.restore, icon = Icons.Rounded.FileDownload)
    }
    // Android only shares app shortcuts with the home app.
    var shortcutsAllowed by remember { mutableStateOf(ShortcutRepository(context).hasPermission()) }
    LifecycleResumeEffect(Unit) {
        shortcutsAllowed = ShortcutRepository(context).hasPermission()
        onPauseOrDispose { }
    }
    var confirmReset by remember { mutableStateOf(false) }
    Section("Home screen", keywords = "default launcher app shortcuts") {
        LinkRow("Default home app", if (shortcutsAllowed) "" else "Choose Kirie to get app shortcuts on a long press", warn = !shortcutsAllowed, icon = Icons.Rounded.Home) {
            SystemActions.openDefaultHomeSettings(context)
        }
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed, icon = Icons.Rounded.Apps)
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
