package dev.kirie.launcher.ui.settings

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.wallpaper.RotationConfig
import dev.kirie.launcher.wallpaper.RotationPicker
import dev.kirie.launcher.wallpaper.RotationSource
import dev.kirie.launcher.wallpaper.RotationStatus
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.wallpaper.RotationTarget
import dev.kirie.launcher.wallpaper.WallpaperRotation
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** How often the wallpaper changes by itself, for the row that leads here. */
@Composable
internal fun rotationSummary(): String {
    val context = LocalContext.current
    val store = remember { RotationStore(context.applicationContext) }
    val state by remember { store.changes() }.collectAsState(initial = store.config() to store.status())
    val config = state.first
    return if (config.enabled && config.hasSource) "Every " + intervalName(config.intervalMinutes).removePrefix("1 ") else "Off"
}

/**
 * Settings for changing the wallpaper on a timer: a folder on the phone or a web link, how often,
 * which screens, and how each photo is framed. Every change saves at once and updates the timer.
 */
@Composable
internal fun WallpaperRotationTopic() {
    val context = LocalContext.current
    val store = remember { RotationStore(context.applicationContext) }
    val state by remember { store.changes() }.collectAsState(initial = store.config() to store.status())
    val (config, status) = state
    val working by remember {
        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWorkFlow(WallpaperRotation.NOW)
            .map { infos -> infos.firstOrNull { !it.state.isFinished }?.state }
    }.collectAsState(initial = null)

    fun save(next: RotationConfig, changeNow: Boolean = false) {
        store.saveConfig(next)
        WallpaperRotation.reschedule(context)
        if (changeNow && next.enabled && next.hasSource) WallpaperRotation.changeNow(context)
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = runCatching { WallpaperRotation.takeFolder(context, uri, config.folderUri) }.getOrNull()
            ?: return@rememberLauncherForActivityResult
        save(config.copy(folderUri = uri.toString(), folderName = name, source = RotationSource.FOLDER, enabled = true), changeNow = true)
    }
    var editingLink by remember { mutableStateOf(false) }

    val folder = config.source == RotationSource.FOLDER
    val running = config.enabled && config.hasSource
    val fromWeb = WALLPAPER_SOURCES.firstOrNull { it.link == config.link }?.title ?: shortLink(config.link)
    val searching = LocalSettingsQuery.current.isNotBlank()
    Section("Changing wallpaper", keywords = "rotation automatic photos") {
        // Without photos to change to there is nothing to switch on.
        if (config.hasSource) {
            SwitchRow("Change automatically", "", running) { on -> save(config.copy(enabled = on), changeNow = on) }
        }
        // A source that was set up before only needs a tap to come back; the one in use opens to change it.
        SourceRow("A folder of photos", config.folderName.ifEmpty { "Choose a folder on this phone" }, folder && running) {
            if (folder || config.folderUri.isEmpty()) pickFolder.launch(null) else save(config.copy(source = RotationSource.FOLDER, enabled = true), changeNow = true)
        }
        SourceRow("Photos from the web", if (config.link.isBlank()) "Choose a source" else fromWeb, !folder && running) {
            if (!folder || config.link.isBlank()) editingLink = true else save(config.copy(source = RotationSource.LINK, enabled = true), changeNow = true)
        }
        // How and when only matter while it runs; a search still finds them.
        if (running || searching) {
            PickerRow("Every", RotationConfig.INTERVALS, config.intervalMinutes, ::intervalName, { save(config.copy(intervalMinutes = it)) })
            PickerRow("Show on", RotationTarget.entries, config.target, ::targetName, { save(config.copy(target = it)) })
            SwitchRow("Shuffle", "", config.shuffle) { save(config.copy(shuffle = it)) }
            SwitchRow("Show the whole photo", "", config.wholePhoto) { save(config.copy(wholePhoto = it)) }
            if (!folder) SwitchRow("Only on Wi-Fi", "", config.wifiOnly) { save(config.copy(wifiOnly = it)) }
        }
        if (config.hasSource) ActionRow("Change now", onClick = { WallpaperRotation.changeNow(context) })
    }
    if (!searching && config.hasSource) {
        val note = when {
            working == WorkInfo.State.ENQUEUED && !folder -> "Waiting for a connection…"
            working != null -> "Changing…"
            status.error.isNotEmpty() -> status.error
            else -> lastChange(status)
        }
        if (note.isNotEmpty()) NoteText(note)
    }

    if (editingLink) {
        LinkDialog(
            initial = config.link,
            onSave = { link ->
                editingLink = false
                save(config.copy(link = link, source = RotationSource.LINK, enabled = link.isNotBlank()), changeNow = link.isNotBlank())
            },
            onDismiss = { editingLink = false },
        )
    }
}

/** Where the photos come from; the one in use has a check mark. */
@Composable
private fun SourceRow(label: String, now: String, inUse: Boolean, onClick: () -> Unit) {
    SettingRow(label, now, Modifier.clickable(role = Role.Button, onClick = onClick)) {
        if (inUse) Icon(Icons.Outlined.Check, contentDescription = "In use", tint = KirieTheme.colors.accent, modifier = Modifier.size(25.dp)) else RowValue("")
    }
}

/** "128 photos · changed 5 minutes ago", or as much of it as is known. */
private fun lastChange(status: RotationStatus): String {
    val parts = mutableListOf<String>()
    if (status.photoCount > 1) parts += "${status.photoCount} photos"
    if (status.lastChangedAt > 0) {
        val now = System.currentTimeMillis()
        parts += if (now - status.lastChangedAt < DateUtils.MINUTE_IN_MILLIS) "changed just now"
        else "changed " + DateUtils.getRelativeTimeSpanString(status.lastChangedAt, now, DateUtils.MINUTE_IN_MILLIS).toString().lowercase()
    }
    return parts.joinToString(" · ")
}

private fun targetName(target: RotationTarget) = when (target) {
    RotationTarget.HOME -> "Home"; RotationTarget.LOCK -> "Lock"; RotationTarget.BOTH -> "Both"
}

private fun intervalName(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes == 60 -> "1 hour"
    minutes < 1440 -> "${minutes / 60} hours"
    else -> "1 day"
}

private fun shortLink(link: String): String =
    link.removePrefix("https://").removePrefix("http://").removePrefix("www.").let { if (it.length > 38) it.take(37) + "…" else it }

/** A ready-made link for the wallpaper rotation, shown under the link field. */
private class WallpaperSource(val title: String, val description: String, val link: String)

/**
 * Free, keyless sources that Kirie's link reader already understands: an image service that
 * answers each request with a new photo, a feed, and a gallery page of large photos.
 */
private val WALLPAPER_SOURCES = listOf(
    WallpaperSource("Random photo", "A new one from Unsplash each time", "https://picsum.photos/1440/3200.jpg"),
    WallpaperSource("Picture of the day", "From Wikimedia Commons", "https://commons.wikimedia.org/w/api.php?action=featuredfeed&feed=potd&feedformat=atom&language=en"),
    WallpaperSource("Featured landscapes", "The best of Wikimedia Commons", "https://commons.wikimedia.org/wiki/Category:Featured_pictures_of_landscapes"),
)

/** Asks for the wallpaper link, or one of the ready-made ones. Adds https:// when it's left out. */
@Composable
private fun LinkDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    var text by remember { mutableStateOf(TextFieldValue(initial)) }
    var invalid by remember { mutableStateOf(false) }
    val save: () -> Unit = {
        val t = text.text.trim()
        val link = if (t.isEmpty() || t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
        if (link.isEmpty() || RotationPicker.isWebLink(link)) onSave(link) else invalid = true
    }
    SheetDialog(
        "Photos from the web",
        "Pick a source, or paste a link to an image, page or feed.",
        onDismiss = onDismiss,
        buttons = {
            TextAction("Cancel", onDismiss)
            PillButton("Save", save)
        },
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            WALLPAPER_SOURCES.forEach { source ->
                val isSelected = text.text.trim() == source.link
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KirieShapes.Inner)
                        .background(if (isSelected) colors.accentSoft else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton) { text = TextFieldValue(source.link); invalid = false }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    RowText(source.title, source.description, Modifier.weight(1f))
                    if (isSelected) Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.padding(start = 12.dp).size(22.dp))
                }
            }
            // A web-address keyboard without autocorrect, which split "featuredfeed" and capitalised "api.php".
            EntryField(
                text,
                { text = it; invalid = false },
                label = "https://…",
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                onDone = save,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
            )
            if (invalid) {
                Text(
                    "That isn't a web address. It should look like https://site.com/…",
                    style = supportingStyle().copy(color = colors.accent),
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                )
            }
        }
    }
}
