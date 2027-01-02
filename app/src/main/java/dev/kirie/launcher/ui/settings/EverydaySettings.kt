package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.mutableIntStateOf
import java.util.Date
import java.text.DateFormat
import dev.kirie.launcher.data.SavedScreens
import dev.kirie.launcher.data.AutoBackup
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.ui.legal.LegalActivity
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.common.WorkButton
import dev.kirie.launcher.ui.common.holdToConfirm
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where a search in the drawer looks besides the apps. */
private enum class Place(val title: String, val isOn: (LauncherSettings) -> Boolean, val set: (LauncherSettings, Boolean) -> LauncherSettings) {
    CONTACTS("Contacts", { it.searchContacts }, { s, v -> s.copy(searchContacts = v) }),
    CALENDAR("Calendar", { it.searchCalendar }, { s, v -> s.copy(searchCalendar = v) }),
    WEB("The web", { it.webSearchFallback }, { s, v -> s.copy(webSearchFallback = v) }),
    WIKIPEDIA("Wikipedia", { it.searchWikipedia }, { s, v -> s.copy(searchWikipedia = v) }),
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
        PillsRow(
            "Also search in", Place.entries, { it.isOn(s) }, { it.title },
            { place ->
                val on = !place.isOn(s)
                when {
                    on && place == Place.CONTACTS && !SearchProviders.hasContactsPermission(context) -> askContacts.launch(Manifest.permission.READ_CONTACTS)
                    on && place == Place.CALENDAR && !SearchProviders.hasCalendarPermission(context) -> askCalendar.launch(Manifest.permission.READ_CALENDAR)
                    else -> onChange { place.set(it, on) }
                }
            },
            columns = 2,
        )
        PillRow("Search the web with", WebEngine.entries, s.webEngine, { if (it == WebEngine.SYSTEM) "Phone's own" else it.label }, { v -> onChange { it.copy(webEngine = v) } })
        SwitchRow("Open the keyboard", "", s.autoOpenKeyboard && !hidden, enabled = !hidden) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
        SwitchRow("Remember searches", if (s.searchHistory) "Turning this off clears them" else "", s.searchHistory) { v ->
            onChange { it.copy(searchHistory = v) }
            if (!v) actions.clearSearchHistory()
        }
    }
    VoiceTopic(actions)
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

/** Extras > Privacy and licences. */
@Composable
internal fun LegalTopic() {
    val context = LocalContext.current
    Section("Privacy and licences", keywords = "policy data open source about") {
        LinkRow("Privacy policy") { LegalActivity.open(context, licences = false) }
        LinkRow("Open-source licences") { LegalActivity.open(context, licences = true) }
    }
}

/** Extras > Home app and backup: the default home app, saving everything, moving in from another launcher, and starting over. */
/** Weekly backup files, and home screens put aside (Ultimate). */
@Composable
private fun UltimateBackupRows(actions: SettingsActions) {
    val context = LocalContext.current
    if (AutoBackup.supported) {
        var on by remember { mutableStateOf(AutoBackup.isOn(context)) }
        SwitchRow("Back up every week", "Writes one file to Downloads", on) {
            on = it
            AutoBackup.setOn(context, it)
        }
    }
    // Counted up after a save or a delete, so the list is read again.
    var changes by remember { mutableIntStateOf(0) }
    val screens = remember(changes) { SavedScreens.list(context) }
    var open by remember { mutableStateOf<Long?>(null) }
    val full = screens.size >= SavedScreens.MOST
    ActionRow("Save this home screen", if (full) "All ${SavedScreens.MOST} are used. Delete one first" else "Keep it to switch back to", { actions.saveScreen { changes++ } })
    screens.asReversed().forEach { screen ->
        val name = "Saved " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(screen.id))
        ActionRow(name, if (open == screen.id) "Replaces what is on home now" else "", { open = if (open == screen.id) null else screen.id })
        if (open == screen.id) Row(Modifier.padding(horizontal = 4.dp)) {
            TextAction("Use it") {
                actions.useScreen(screen)
                open = null
            }
            TextAction("Delete") {
                actions.removeSavedScreen(screen.id) { changes++ }
            }
        }
    }
}

@Composable
internal fun BackupTopic(actions: SettingsActions) {
    Section("Home app and backup", keywords = "restore home screen default launcher", expandSearchMatch = false) {
        DefaultHomeRow()
        if (inSearch()) {
            val state = when (actions.backupWork) {
                Work.IDLE -> ""
                Work.WORKING -> "Saving…"
                Work.DONE -> actions.backupDone
            }
            ActionRow("Back up now", state.ifEmpty { "Create a backup file" }, onClick = { if (actions.backupWork == Work.IDLE) actions.backup() })
        } else {
            Column(Modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 10.dp)) {
                Text("Keeps your home screen, settings and app names in one file.", style = supportingStyle())
                WorkButton("Back up now", actions.backupWork, actions.backup, Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 48.dp), doneLabel = actions.backupDone)
            }
        }
        ActionRow("Import a backup", "Restore from Kirie, Nova, Lawnchair and others", actions.restore)
        if (actions.ultimate) UltimateBackupRows(actions)
        ActionRow("Add my most-used apps", "Fills free spots on the dock and first page", actions.fillMostUsed)
        val danger = KirieTheme.colors.danger
        // Nothing on this page shows the home screen, so the row says that it is done.
        var cleared by remember { mutableStateOf(false) }
        LaunchedEffect(cleared) {
            if (cleared) {
                delay(4_000)
                cleared = false
            }
        }
        SettingRow(
            "Reset home screen",
            if (cleared) "Your home screen is empty now. Your apps are in the drawer." else "Hold to clear every icon, folder and widget. Your apps stay installed.",
            Modifier.holdToConfirm("Reset home screen", danger.copy(alpha = 0.18f)) {
                actions.resetLayout { cleared = true }
                // Air round the words, as the red runs behind them.
            }.padding(vertical = 8.dp),
            labelColor = danger,
        )
    }
}
