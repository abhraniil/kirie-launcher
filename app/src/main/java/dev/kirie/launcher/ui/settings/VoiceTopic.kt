package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.voice.VoiceEngine
import dev.kirie.launcher.voice.VoiceLanguage
import dev.kirie.launcher.voice.VoiceLanguageMode
import dev.kirie.launcher.voice.VoicePackManager
import dev.kirie.launcher.voice.VoicePacks
import dev.kirie.launcher.voice.VoiceSettings

/**
 * Drawer > Search, under the search settings: Kirie's own speech recognition (tinyasr), all of it Kirie Ultimate. Without it, one
 * row says what it is and leads to Ultimate; nothing can be downloaded.
 */
@Composable
internal fun VoiceTopic(actions: SettingsActions) {
    val context = LocalContext.current
    if (!actions.ultimate) {
        Section("Offline voice", note = "Speak to search, open apps, set timers and do sums. It listens on your phone, in English and Hindi, and works without a connection.", keywords = "voice speech mic microphone speak dictation hindi") {
            ActionRow("Offline voice", "Part of Kirie Ultimate", onClick = actions.openUltimate, value = "Ultimate")
        }
        return
    }
    val packs = remember { VoicePackManager.get(context) }
    val store = remember { VoiceSettings.get(context) }
    val state by packs.state.collectAsStateWithLifecycle()
    val prefs by store.state.collectAsStateWithLifecycle()
    val busy = state.busy
    fun tell(why: String?) {
        if (why != null) Toast.makeText(context, why, Toast.LENGTH_LONG).show()
    }

    Section(
        "Offline voice",
        note = "Kirie listens on your phone with TinyASR. What you say never leaves the phone and isn't kept. Each language is a one-time download.",
        keywords = "voice speech mic microphone speak dictation hindi english download tinyasr offline",
    ) {
        if (!VoiceEngine.available) NoteText("Offline voice doesn't work on this phone's processor.")
        VoiceLanguage.entries.forEach { language ->
            val have = state.has(language)
            val size = VoicePackManager.megabytes(VoicePacks.toDownload(setOf(language), state.files))
            DownloadRow(
                language.label,
                size,
                have = have,
                outdated = state.needsUpdate(language),
                progress = if (language in state.downloading) percent(state.done, state.total) else null,
                onDownload = { tell(if (busy) "One download at a time" else packs.download(language)) },
                onStop = packs::cancel,
                onRemove = { packs.delete(language) },
            )
        }
        state.error?.let { NoteText(it) }
        SwitchRow("Download on Wi-Fi only", "Each language is about 32 MB", prefs.wifiOnly) { v -> store.update { it.copy(wifiOnly = v) } }
    }

    if (state.installed.isEmpty()) return

    Section("Voice search", keywords = "voice speech mic hindi english language detect") {
        if (state.installed.size > 1) {
            SegmentedRow(
                "Language",
                VoiceLanguageMode.entries,
                prefs.mode,
                { when (it) { VoiceLanguageMode.ENGLISH -> "English"; VoiceLanguageMode.HINDI -> "Hindi"; VoiceLanguageMode.BOTH -> "Both" } },
                { mode -> store.update { it.copy(mode = mode) } },
                description = when {
                    prefs.mode != VoiceLanguageMode.BOTH -> ""
                    state.hasFinder -> "Kirie hears which one you speak"
                    else -> "To hear which one you speak, Kirie needs the language finder below"
                },
            )
            if (prefs.mode == VoiceLanguageMode.BOTH) {
                DownloadRow(
                    "Language finder",
                    VoicePackManager.megabytes(VoicePacks.LID.bytes),
                    have = state.hasFinder,
                    outdated = VoicePacks.LID.id in state.outdated,
                    progress = if (state.gettingFinder) percent(state.done, state.total) else null,
                    onDownload = { tell(if (busy) "One download at a time" else packs.downloadFinder()) },
                    onStop = packs::cancel,
                )
            }
        }
        SwitchRow("Search bar's mic", "Listens with Kirie instead of the phone's voice input", prefs.barMic) { v -> store.update { it.copy(barMic = v) } }
        SwitchRow("Mic in the drawer's search", "A mic in the search field", prefs.drawerMic) { v -> store.update { it.copy(drawerMic = v) } }
        SwitchRow("Say \"open\" to open an app", "\"Open WhatsApp\" or \"व्हाट्सएप खोलो\" opens it straight away", prefs.openApps) { v -> store.update { it.copy(openApps = v) } }
        NoteText("You can also give voice search to a gesture, under Gestures.")
    }
}

/** One file to download: what it is, how big, and a button to get, stop or remove it. */
@Composable
private fun DownloadRow(
    label: String,
    size: String,
    have: Boolean,
    outdated: Boolean,
    progress: Int?,
    onDownload: () -> Unit,
    onStop: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val description = when {
        progress != null -> "Downloading, $progress%"
        have -> "On the phone"
        outdated -> "New version, $size"
        else -> "$size, not downloaded"
    }
    SettingRow(label, description) {
        when {
            progress != null -> PillButton("Stop", onStop, primary = false)
            !have -> PillButton(if (outdated) "Update" else "Download", onDownload)
            onRemove != null -> PillButton("Remove", onRemove, primary = false)
        }
    }
}

private fun percent(done: Long, total: Long) = if (total <= 0) 0 else (done * 100 / total).toInt()
