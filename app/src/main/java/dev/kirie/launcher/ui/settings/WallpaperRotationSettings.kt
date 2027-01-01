package dev.kirie.launcher.ui.settings

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.LocalLookTools
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.wallpaper.RotationConfig
import dev.kirie.launcher.wallpaper.RotationPicker
import dev.kirie.launcher.wallpaper.RotationSource
import dev.kirie.launcher.wallpaper.RotationStatus
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.wallpaper.RotationTarget
import dev.kirie.launcher.wallpaper.WallpaperRotation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Source(val title: String) { PHOTO("One photo"), FOLDER("A folder"), WEB("From the web") }

/** Look > Wallpaper: one photo, or photos that change by themselves; how often, on which screens, and how dark. */
@Composable
internal fun WallpaperTopic(s: LauncherSettings, onChange: Change, ultimate: Boolean, onUpgrade: () -> Unit) {
    val context = LocalContext.current
    if (!ultimate) {
        Section("Wallpaper", keywords = "photo dim rotation") {
            KirieWallpapers(ultimate = false)
            ActionRow("Choose a photo", onClick = { SystemActions.pickWallpaper(context) })
            WallpaperDim(s, onChange)
            ActionRow("Wallpaper rotation", value = "Ultimate", onClick = onUpgrade)
        }
        return
    }
    val store = remember { RotationStore(context.applicationContext) }
    val state by remember { store.changes() }.collectAsState(initial = store.config() to store.status())
    val (config, status) = state
    val running = config.enabled && config.hasSource
    val folder = config.source == RotationSource.FOLDER

    fun save(next: RotationConfig, changeNow: Boolean = false) {
        store.saveConfig(next)
        WallpaperRotation.reschedule(context)
        if (changeNow && next.enabled && next.hasSource) WallpaperRotation.changeNow(context)
    }
    val scope = rememberCoroutineScope()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        // Off the main thread: asking a cloud folder for its name can take seconds. Once begun it
        // finishes even if the page closes, or the old folder is let go with the new one not saved.
        scope.launch {
            withContext(NonCancellable) {
                val name = withContext(Dispatchers.IO) {
                    runCatching { WallpaperRotation.takeFolder(context, uri, config.folderUri) }.getOrNull()
                } ?: return@withContext
                save(config.copy(folderUri = uri.toString(), folderName = name, source = RotationSource.FOLDER, enabled = true), changeNow = true)
            }
        }
    }
    // What the page shows. It may be ahead of what is stored: a web source still has to be chosen, say.
    // Kept, as Android starts the screen again when a new wallpaper changes its colours.
    var shown by rememberSaveable { mutableStateOf(if (!running) Source.PHOTO else if (folder) Source.FOLDER else Source.WEB) }

    Section("Wallpaper", keywords = "changing rotation automatic photos") {
        SegmentedRow("Photos", Source.entries, shown, { it.title }, { next ->
            shown = next
            // Looking at the others changes nothing yet: the wallpaper that is there stays until one is chosen.
            if (next == Source.PHOTO && config.enabled) save(config.copy(enabled = false))
        }, labelled = false)
        when (shown) {
            Source.PHOTO -> {
                if (!inSearch()) KirieWallpapers(ultimate = true)
                val pick = { SystemActions.pickWallpaper(context) }
                if (inSearch()) ActionRow("Choose a photo", onClick = pick)
                else PillButton("Choose a photo", pick, Modifier.padding(horizontal = 4.dp, vertical = 8.dp).fillMaxWidth(), primary = false)
            }
            Source.FOLDER -> {
                val inUse = running && folder
                if (config.folderUri.isNotEmpty() && !inUse) {
                    ActionRow("Use “${config.folderName}” again", onClick = { save(config.copy(source = RotationSource.FOLDER, enabled = true), changeNow = true) })
                }
                ActionRow(
                    if (config.folderUri.isEmpty()) "Choose a folder" else if (inUse) "Change the folder" else "Choose another folder", onClick = { pickFolder.launch(null) },
                    value = if (inUse) config.folderName else "",
                )
            }
            Source.WEB -> WebSource(config.link, inUse = running && !folder) { link -> save(config.copy(link = link, source = RotationSource.LINK, enabled = true), changeNow = true) }
        }
        // How and when only matter while it runs; a search still finds them.
        if ((running && shown == (if (folder) Source.FOLDER else Source.WEB)) || inSearch()) {
            PillRow("Changes every", RotationConfig.INTERVALS, config.intervalMinutes, ::intervalName, { save(config.copy(intervalMinutes = it)) }, columns = 4)
            EnumSegments("Shows on", config.target, ::targetName) { save(config.copy(target = it)) }
            PillsRow(
                "Photos", Extra.entries.filter { it != Extra.WIFI || !folder }, { it.isOn(config) }, { it.title }, { save(it.flip(config)) }, labelled = false,
            )
            ActionRow("Change now", if (inSearch()) "" else rotationNote(status, folder), onClick = { WallpaperRotation.changeNow(context) })
        }
        WallpaperDim(s, onChange)
    }
}

@Composable
private fun WallpaperDim(s: LauncherSettings, onChange: Change) {
    SliderRow(
        "Dim", s.wallpaperDim, LauncherSettings.WALLPAPER_DIMS.first()..LauncherSettings.WALLPAPER_DIMS.last(), step = 5, unit = "%",
        onValue = { v -> onChange { it.copy(wallpaperDim = v) } },
        valueText = { if (it == 0) "Off" else "$it%" },
    )
}

/** The wallpapers that belong to the themes, each set with a tap. */
@Composable
private fun KirieWallpapers(ultimate: Boolean) {
    val tools = LocalLookTools.current ?: return
    val job by tools.wallpaperWork.collectAsState()
    val colors = KirieTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ThemePreset.ALL.filter { ultimate || it.isFree }.forEach { preset ->
            val picture by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.Default) { preset.wallpaper.draw(150, 270).asImageBitmap() } }
            val chosen = job?.first == preset.wallpaper
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(0.58f)
                    .border(2.dp, if (chosen) colors.accent else Color.Transparent, RoundedCornerShape(16.dp))
                    .padding(4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.well)
                    .clickable(role = Role.Button) { tools.setWallpaper(preset.wallpaper) }
                    .semantics { contentDescription = "${preset.title} wallpaper" },
            ) { picture?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) } }
        }
    }
}

/** How the changing photos are shown, each on or off. */
private enum class Extra(val title: String, val isOn: (RotationConfig) -> Boolean, val flip: (RotationConfig) -> RotationConfig) {
    SHUFFLE("Shuffle", { it.shuffle }, { it.copy(shuffle = !it.shuffle) }),
    WHOLE("Whole photo", { it.wholePhoto }, { it.copy(wholePhoto = !it.wholePhoto) }),
    WIFI("Only on Wi-Fi", { it.wifiOnly }, { it.copy(wifiOnly = !it.wifiOnly) }),
}

/** What the last change did, or what the one under way waits for. */
@Composable
private fun rotationNote(status: RotationStatus, folder: Boolean): String {
    val context = LocalContext.current
    val working by remember {
        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWorkFlow(WallpaperRotation.NOW)
            .map { infos -> infos.firstOrNull { !it.state.isFinished }?.state }
    }.collectAsState(initial = null)
    return when {
        working == WorkInfo.State.ENQUEUED && !folder -> "Waiting for a connection…"
        working != null -> "Changing…"
        status.error.isNotEmpty() -> status.error
        else -> lastChange(status)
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

/** A ready-made link for the wallpaper rotation, offered as a choice. */
private class WallpaperSource(val title: String, val link: String)

/**
 * Free, keyless sources that Kirie's link reader already understands: an image service that
 * answers each request with a new photo, a feed, and a gallery page of large photos.
 */
private val WALLPAPER_SOURCES = listOf(
    WallpaperSource("Random photo", "https://picsum.photos/1440/3200.jpg"),
    WallpaperSource("Photo of the day", "https://commons.wikimedia.org/w/api.php?action=featuredfeed&feed=potd&feedformat=atom&language=en"),
    WallpaperSource("Landscapes", "https://commons.wikimedia.org/wiki/Category:Featured_pictures_of_landscapes"),
)

/** The ready-made sources, and a field for any other link. Adds https:// when it's left out. [link] is the last one used. */
@Composable
private fun WebSource(link: String, inUse: Boolean, onLink: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val known = WALLPAPER_SOURCES.firstOrNull { it.link == link }
    var typing by rememberSaveable { mutableStateOf(link.isNotBlank() && known == null) }
    PillRow("Photos from", WALLPAPER_SOURCES + null, if (typing) null else known?.takeIf { inUse } ?: NOT_CHOSEN, { it?.title ?: "Own link" }, { source ->
        typing = source == null
        if (source != null && !(inUse && source.link == link)) onLink(source.link)
    }, columns = 2, labelled = false)
    if (!typing || inSearch()) return
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(if (known == null) link else "")) }
    var invalid by remember { mutableStateOf(false) }
    val save: () -> Unit = {
        val t = text.text.trim()
        val full = if (t.isEmpty() || t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
        if (RotationPicker.isWebLink(full)) {
            onLink(full)
            focus.clearFocus()
        } else invalid = true
    }
    Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
        // A web-address keyboard without autocorrect, which split "featuredfeed" and capitalised "api.php".
        EntryField(
            text,
            { text = it; invalid = false },
            label = "Link to an image, page or feed",
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            onDone = save,
            trailing = { TextAction("Use", save) },
        )
        if (invalid) Text("That isn't a web address. It should look like https://site.com/…", style = supportingStyle().copy(color = KirieTheme.colors.danger), modifier = Modifier.padding(start = 4.dp, top = 6.dp))
    }
}

/** Stands for no source at all, so that none is marked before one is chosen. */
private val NOT_CHOSEN = WallpaperSource("", "")
