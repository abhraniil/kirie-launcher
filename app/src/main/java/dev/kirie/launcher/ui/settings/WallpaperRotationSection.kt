package dev.kirie.launcher.ui.settings

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.wallpaper.RotationConfig
import dev.kirie.launcher.wallpaper.RotationPicker
import dev.kirie.launcher.wallpaper.RotationSource
import dev.kirie.launcher.wallpaper.RotationStatus
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.wallpaper.RotationTarget
import dev.kirie.launcher.wallpaper.WallpaperRotation
import kotlinx.coroutines.flow.map

/**
 * Settings for changing the wallpaper on a timer: a folder on the phone or a web link, how often,
 * which screens, and how each photo is framed. Every change saves at once and updates the timer.
 */
@Composable
internal fun WallpaperRotationSection(numeral: String) {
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

    val note = if (config.source == RotationSource.LINK) {
        "A link can be one image (a site that serves a random photo gives a new one each time), or a page, feed or JSON list of images. Photos are framed to your screen so they don't zoom."
    } else {
        "Photos in the folder and its subfolders are used. Each is framed to your screen so it doesn't zoom. Android may run a change a few minutes late to save battery."
    }

    Section(numeral, "Wallpaper rotation", note = note, icon = GlyphWallpaper) {
        SwitchRow(
            "Change wallpaper automatically",
            if (!config.hasSource) "Choose a folder or add a link first" else summary(config, status),
            checked = config.enabled && config.hasSource,
            enabled = config.hasSource,
            icon = GlyphRotate,
        ) { on -> save(config.copy(enabled = on), changeNow = on) }
        SegmentedRow(
            "Photos from",
            RotationSource.entries,
            config.source,
            { if (it == RotationSource.FOLDER) "Folder" else "Link" },
            { save(config.copy(source = it), changeNow = true) },
        )
        if (config.source == RotationSource.FOLDER) {
            ActionRow(
                "Folder",
                if (config.folderUri.isEmpty()) "Pick a folder of photos on your phone" else "",
                onClick = { pickFolder.launch(null) },
                value = config.folderName.ifEmpty { "Choose" },
                icon = GlyphFolder,
            )
        } else {
            ActionRow(
                "Link",
                config.link.ifBlank { "An image, page or feed on the web" }.let { if (config.link.isBlank()) it else shortLink(it) },
                onClick = { editingLink = true },
                value = if (config.link.isBlank()) "Add" else "Edit",
                icon = GlyphLink,
            )
            SwitchRow("Only on Wi-Fi", "Timed changes skip mobile data", config.wifiOnly) { v -> save(config.copy(wifiOnly = v)) }
        }
        PickerRow(
            "Change every",
            RotationConfig.INTERVALS,
            config.intervalMinutes,
            ::intervalName,
            { save(config.copy(intervalMinutes = it)) },
        )
        SegmentedRow(
            "Show on",
            RotationTarget.entries,
            config.target,
            { when (it) { RotationTarget.HOME -> "Home"; RotationTarget.LOCK -> "Lock"; RotationTarget.BOTH -> "Both" } },
            { save(config.copy(target = it)) },
        )
        SegmentedRow("Order", listOf(true, false), config.shuffle, { if (it) "Shuffle" else "In order" }, { save(config.copy(shuffle = it)) })
        SegmentedRow("Framing", listOf(false, true), config.wholePhoto, { if (it) "Whole photo" else "Fill" }, { save(config.copy(wholePhoto = it)) },
            description = if (config.wholePhoto) "On a soft blur of itself" else "Centred, edges trimmed")
        ActionRow(
            "Change now",
            when {
                working == WorkInfo.State.RUNNING -> "Changing…"
                working == WorkInfo.State.ENQUEUED && config.source == RotationSource.LINK -> "Waiting for a connection…"
                working != null -> "Changing…"
                status.error.isNotEmpty() -> status.error
                else -> ""
            },
            onClick = { WallpaperRotation.changeNow(context) },
            danger = status.error.isNotEmpty() && working == null,
            icon = GlyphReset,
        )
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

private fun summary(config: RotationConfig, status: RotationStatus): String {
    if (!config.enabled) return "Off"
    val parts = mutableListOf("Every ${intervalName(config.intervalMinutes).lowercase()}")
    if (status.photoCount > 1) parts += "${status.photoCount} photos"
    if (status.lastChangedAt > 0) {
        val now = System.currentTimeMillis()
        parts += if (now - status.lastChangedAt < DateUtils.MINUTE_IN_MILLIS) "changed just now"
        else "changed " + DateUtils.getRelativeTimeSpanString(status.lastChangedAt, now, DateUtils.MINUTE_IN_MILLIS).toString().lowercase()
    }
    return parts.joinToString(" · ")
}

private fun intervalName(minutes: Int) = when {
    minutes < 60 -> "$minutes min"
    minutes == 60 -> "1 hour"
    minutes < 1440 -> "${minutes / 60} hours"
    else -> "Day"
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
    WallpaperSource("Random photo", "A new Unsplash photo each time (Lorem Picsum)", "https://picsum.photos/1440/3200.jpg"),
    WallpaperSource("Picture of the day", "Wikimedia Commons' daily picture, last few days", "https://commons.wikimedia.org/w/api.php?action=featuredfeed&feed=potd&feedformat=atom&language=en"),
    WallpaperSource("Featured landscapes", "Wikimedia Commons' best landscape photos", "https://commons.wikimedia.org/wiki/Category:Featured_pictures_of_landscapes"),
)

/** Asks for the wallpaper link. Adds https:// when it's left out. */
@Composable
private fun LinkDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    var text by remember { mutableStateOf(initial) }
    var invalid by remember { mutableStateOf(false) }
    SettingsDialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 22.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
                Text("Wallpaper link", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                Text(
                    "Paste a link to an image, or to a page, feed or JSON list of images.",
                    style = TextStyle(fontFamily = Gothic, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 8.dp, end = 10.dp, bottom = 14.dp),
                )
                // A web-address keyboard without autocorrect, which split "featuredfeed" and capitalised "api.php".
                PaperField(
                    text, { text = it; invalid = false }, "https://…", Modifier.padding(end = 10.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                    ),
                )
                Text(
                    "Or start with one of these:",
                    style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(end = 10.dp)) {
                    WALLPAPER_SOURCES.forEach { source ->
                        val selected = text.trim() == source.link
                        val shape = RoundedCornerShape(12.dp)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.well)
                                .border(1.dp, if (selected) colors.accent else androidx.compose.ui.graphics.Color.Transparent, shape)
                                .clickable(role = Role.RadioButton) { text = source.link; invalid = false }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(source.title, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.ink))
                            Text(source.description, style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.muted))
                        }
                    }
                }
                if (invalid) {
                    Text(
                        "That isn't a web address. It should look like https://site.com/…",
                        style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.accent),
                        modifier = Modifier.padding(top = 6.dp, end = 10.dp),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    TextAction("Cancel", onDismiss)
                    TextAction("Save", color = colors.accent) {
                        val t = text.trim()
                        val link = if (t.isEmpty() || t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
                        if (link.isEmpty() || RotationPicker.isWebLink(link)) onSave(link) else invalid = true
                    }
                }
            }
        }
    }
}

// Row glyphs for this section, in the same 1.3dp line hand as SettingsGlyphs.

private fun androidx.compose.ui.graphics.drawscope.DrawScope.hairline() =
    androidx.compose.ui.graphics.drawscope.Stroke(1.3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.path(c: androidx.compose.ui.graphics.Color, vararg pts: Float) {
    val w = size.width
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(w * pts[0], w * pts[1])
        var i = 2
        while (i < pts.size) { lineTo(w * pts[i], w * pts[i + 1]); i += 2 }
    }
    drawPath(p, c, style = hairline())
}

/** Two arrows chasing each other round a frame: rotating wallpapers. */
private val GlyphRotate: Glyph = { c ->
    val r = size.width * 0.36f
    val tl = androidx.compose.ui.geometry.Offset(center.x - r, center.y - r)
    val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
    drawArc(c, 200f, 130f, useCenter = false, topLeft = tl, size = sz, style = hairline())
    drawArc(c, 20f, 130f, useCenter = false, topLeft = tl, size = sz, style = hairline())
    path(c, 0.7f, 0.08f, 0.8f, 0.2f, 0.66f, 0.26f)
    path(c, 0.3f, 0.92f, 0.2f, 0.8f, 0.34f, 0.74f)
}

/** A folder with a tab. */
private val GlyphFolder: Glyph = { c ->
    path(c, 0.08f, 0.24f, 0.38f, 0.24f, 0.46f, 0.34f, 0.92f, 0.34f, 0.92f, 0.82f, 0.08f, 0.82f, 0.08f, 0.24f)
}

/** Two chain links: a web link. */
private val GlyphLink: Glyph = { c ->
    val s = size.width
    val cr = androidx.compose.ui.geometry.CornerRadius(s * 0.16f)
    rotate(-45f) {
        drawRoundRect(c, androidx.compose.ui.geometry.Offset(s * 0.04f, s * 0.36f), androidx.compose.ui.geometry.Size(s * 0.5f, s * 0.28f), cr, style = hairline())
        drawRoundRect(c, androidx.compose.ui.geometry.Offset(s * 0.46f, s * 0.36f), androidx.compose.ui.geometry.Size(s * 0.5f, s * 0.28f), cr, style = hairline())
    }
}
