package dev.kirie.launcher.ui.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.system.SystemActions
import kotlinx.coroutines.launch

/** Drawer > Search: the drawer's search field. */
@Composable
internal fun SearchTopic(s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    val hidden = s.searchBarPosition == SearchBarPosition.HIDDEN
    Section("Search", keywords = "drawer field") {
        EnumSegments("Position", s.searchBarPosition, ::searchPositionName, labelled = false) { v -> onChange { it.copy(searchBarPosition = v) } }
        SwitchRow("Open the keyboard", "", s.autoOpenKeyboard && !hidden, enabled = !hidden) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
        val places = listOfNotNull("Apps", "contacts".takeIf { s.searchContacts }, "calendar".takeIf { s.searchCalendar }, "web".takeIf { s.webSearchFallback })
        NavRow("Search in", if (places.size > 3) "Everywhere" else places.joinToString(", ")) { open("drawer-search/in") }
        // With the home bar off its page is out of reach, and so is the engine there.
        if (!s.homeSearchBar) EngineRow(s, onChange)
    }
}

/** Drawer > Search > Search in: where it looks besides the apps. */
@Composable
internal fun SearchInTopic(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchContacts = granted) }
        if (!granted) Toast.makeText(context, "Kirie can't search contacts without permission", Toast.LENGTH_SHORT).show()
    }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchCalendar = granted) }
        if (!granted) Toast.makeText(context, "Kirie can't search your calendar without permission", Toast.LENGTH_SHORT).show()
    }
    Section("Search in", keywords = "drawer internet") {
        SwitchRow("Contacts", "", s.searchContacts) { v ->
            if (v && !SearchProviders.hasContactsPermission(context)) askContacts.launch(Manifest.permission.READ_CONTACTS)
            else onChange { it.copy(searchContacts = v) }
        }
        SwitchRow("Calendar", "", s.searchCalendar) { v ->
            if (v && !SearchProviders.hasCalendarPermission(context)) askCalendar.launch(Manifest.permission.READ_CALENDAR)
            else onChange { it.copy(searchCalendar = v) }
        }
        SwitchRow("The web", "Only when you tap it", s.webSearchFallback) { v -> onChange { it.copy(webSearchFallback = v) } }
        SwitchRow("Wikipedia", "Wikipedia sees what you type", s.searchWikipedia) { v -> onChange { it.copy(searchWikipedia = v) } }
        SwitchRow("Remember searches", "", s.searchHistory) { v -> onChange { it.copy(searchHistory = v) } }
        ActionRow("Clear past searches", onClick = {
            actions.clearSearchHistory()
            Toast.makeText(context, "Search history cleared", Toast.LENGTH_SHORT).show()
        })
    }
}

/** More > Wallpaper. */
@Composable
internal fun WallpaperTopic(s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    val context = LocalContext.current
    Section("Wallpaper") {
        ActionRow("Choose a photo", onClick = { SystemActions.pickWallpaper(context) })
        SliderRow(
            "Dim", s.wallpaperDim, LauncherSettings.WALLPAPER_DIMS.first()..LauncherSettings.WALLPAPER_DIMS.last(), step = 5, unit = "%",
            onValue = { v -> onChange { it.copy(wallpaperDim = v) } },
            valueText = { if (it == 0) "Off" else "$it%" },
        )
        NavRow("Change automatically", rotationSummary()) { open("wallpaper/auto") }
    }
}

/** Notification dots, and the access to notifications they need. */
@Composable
internal fun DotsRows(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationStore.isAccessGranted(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationStore.isAccessGranted(context)
        onPauseOrDispose { }
    }
    PickerRow("Notification dots", DotStyle.entries, s.notificationDots, ::dotStyleName, { v -> onChange { it.copy(notificationDots = v) } })
    if (s.notificationDots != DotStyle.OFF && !allowed) {
        LinkRow("Allow notification access", "", warn = true) { SystemActions.openNotificationAccess(context) }
    }
}

/** More > Backup: saving everything, moving in from another launcher, and starting over. */
@Composable
internal fun BackupTopic(actions: SettingsActions) {
    var confirmReset by remember { mutableStateOf(false) }
    Section("Backup", keywords = "restore home screen") {
        if (inSearch()) {
            ActionRow("Back up now", onClick = actions.backup)
        } else {
            Column(Modifier.padding(horizontal = 4.dp).padding(bottom = 18.dp)) {
                Text("Keeps your home screen, settings and app names in one file.", style = supportingStyle().copy(fontSize = 16.sp, lineHeight = 23.sp))
                PillButton("Back up now", actions.backup, Modifier.padding(top = 22.dp).fillMaxWidth().heightIn(min = 56.dp))
            }
        }
        ActionRow("Import a backup", "From Kirie, Nova, Lawnchair and others", actions.restore)
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed)
        ActionRow("Reset home screen", onClick = { confirmReset = true }, danger = true)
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
