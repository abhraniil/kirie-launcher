package dev.kirie.launcher.ui.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.system.SystemActions
import kotlinx.coroutines.launch

/** Where a search in the drawer looks besides the apps. */
private enum class Place(val title: String, val icon: ImageVector, val hue: Hue, val isOn: (LauncherSettings) -> Boolean, val set: (LauncherSettings, Boolean) -> LauncherSettings) {
    CONTACTS("Contacts", Icons.Outlined.Contacts, Hue.GREEN, { it.searchContacts }, { s, v -> s.copy(searchContacts = v) }),
    CALENDAR("Calendar", Icons.Outlined.CalendarMonth, Hue.BLUE, { it.searchCalendar }, { s, v -> s.copy(searchCalendar = v) }),
    WEB("The web", Icons.Outlined.Language, Hue.BLUE, { it.webSearchFallback }, { s, v -> s.copy(webSearchFallback = v) }),
    WIKIPEDIA("Wikipedia", Icons.AutoMirrored.Outlined.MenuBook, Hue.TEAL, { it.searchWikipedia }, { s, v -> s.copy(searchWikipedia = v) }),
}

/** Drawer > Search: the field, where it looks, and which engine the web is searched with. */
@Composable
internal fun SearchTopic(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    fun ask(place: Place, refused: String): (Boolean) -> Unit = { granted ->
        onChange { place.set(it, granted) }
        if (!granted) Toast.makeText(context, refused, Toast.LENGTH_SHORT).show()
    }
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), ask(Place.CONTACTS, "Kirie can't search contacts without permission"))
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), ask(Place.CALENDAR, "Kirie can't search your calendar without permission"))
    val hidden = s.searchBarPosition == SearchBarPosition.HIDDEN
    Section("Search", keywords = "drawer field internet") {
        EnumSegments("Position", s.searchBarPosition, ::searchPositionName, labelled = false) { v -> onChange { it.copy(searchBarPosition = v) } }
        IconRow(
            "Also search in", Place.entries, { it.isOn(s) }, { it.title },
            { place ->
                val on = !place.isOn(s)
                when {
                    on && place == Place.CONTACTS && !SearchProviders.hasContactsPermission(context) -> askContacts.launch(Manifest.permission.READ_CONTACTS)
                    on && place == Place.CALENDAR && !SearchProviders.hasCalendarPermission(context) -> askCalendar.launch(Manifest.permission.READ_CALENDAR)
                    else -> onChange { place.set(it, on) }
                }
            },
        ) { place, on -> HueIcon(place.icon, place.hue, on) }
        PillRow("Search the web with", WebEngine.entries, s.webEngine, { if (it == WebEngine.SYSTEM) "Phone's own" else it.label }, { v -> onChange { it.copy(webEngine = v) } })
        SwitchRow("Open the keyboard", "", s.autoOpenKeyboard && !hidden, enabled = !hidden) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
        SwitchRow("Remember searches", if (s.searchHistory) "Turning this off clears them" else "", s.searchHistory) { v ->
            onChange { it.copy(searchHistory = v) }
            if (!v) actions.clearSearchHistory()
        }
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
    EnumSegments("Notification dots", s.notificationDots, ::dotStyleName) { v -> onChange { it.copy(notificationDots = v) } }
    if (s.notificationDots != DotStyle.OFF && !allowed) {
        LinkRow("Allow notification access", "", warn = true) { SystemActions.openNotificationAccess(context) }
    }
}

/** More > Backup: saving everything, moving in from another launcher, and starting over. */
@Composable
internal fun BackupTopic(actions: SettingsActions, open: (String) -> Unit) {
    var confirmReset by remember { mutableStateOf(false) }
    val searching = inSearch()
    Section("Backup", keywords = "restore home screen") {
        if (inSearch()) {
            ActionRow("Back up now", onClick = actions.backup)
        } else {
            Column(Modifier.padding(horizontal = 4.dp).padding(bottom = 18.dp)) {
                Text("Keeps your home screen, settings and app names in one file.", style = supportingStyle())
                PillButton("Back up now", actions.backup, Modifier.padding(top = 22.dp).fillMaxWidth().heightIn(min = 56.dp))
            }
        }
        ActionRow("Import a backup", "From Kirie, Nova, Lawnchair and others", actions.restore)
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed)
        ActionRow("Reset home screen", if (confirmReset) RESET_NOTE else "", onClick = { if (searching) open("backup") else confirmReset = !confirmReset }, danger = true)
        if (confirmReset && !inSearch()) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Reset", onClick = {
                    confirmReset = false
                    actions.resetLayout()
                }, danger = true)
                TextAction("Keep it") { confirmReset = false }
            }
        }
    }
}

private const val RESET_NOTE = "Every icon, folder and widget leaves the home screen and dock. Your apps stay installed."
