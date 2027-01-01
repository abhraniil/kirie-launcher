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

/** The topic's value in the Extras list. */
@Composable
internal fun voiceValue(ultimate: Boolean): String {
    if (!ultimate) return "Ultimate"
    val context = LocalContext.current
    val packs by remember { VoicePackManager.get(context) }.state.collectAsStateWithLifecycle()
    return when {
        packs.downloading.isNotEmpty() -> "Downloading"
        packs.installed.isEmpty() -> "Off"
        packs.installed.size > 1 -> "English, Hindi"
        else -> packs.installed.first().name.lowercase().replaceFirstChar { it.uppercase() }
    }
}

/**
 * Extras > Voice: Kirie's own speech recognition (tinyasr), all of it Kirie Ultimate. Without it, one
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
    val busy = state.downloading.isNotEmpty()

    Section(
        "Languages",
        note = "Kirie listens on your phone with TinyASR. What you say never leaves the phone and isn't kept. Each language is a one-time download.",
        keywords = "voice speech mic microphone speak dictation hindi english download tinyasr offline",
    ) {
        if (!VoiceEngine.available) NoteText("Offline voice doesn't work on this phone's processor.")
        VoiceLanguage.entries.forEach { language ->
            val have = state.has(language)
            val size = VoicePackManager.megabytes(VoicePacks.toDownload(setOf(language), state.files))
            val value = when {
                language in state.downloading -> "${percent(state.done, state.total)}%"
                have -> "On the phone"
                else -> size
            }
            ActionRow(
                language.label,
                when {
                    language in state.downloading -> "Tap to stop"
                    have -> "Tap to remove"
                    else -> "Tap to download"
                },
                onClick = {
                    when {
                        language in state.downloading -> packs.cancel()
                        have -> packs.delete(language)
                        busy -> Toast.makeText(context, "One download at a time", Toast.LENGTH_SHORT).show()
                        else -> packs.download(setOf(language))?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                    }
                },
                value = value,
            )
        }
        state.error?.let { NoteText(it) }
        SwitchRow("Download on Wi-Fi only", "Each language is about 32 MB", prefs.wifiOnly) { v -> store.update { it.copy(wifiOnly = v) } }
    }

    if (state.installed.isEmpty()) return

    Section("Listening", keywords = "voice speech mic hindi english language detect") {
        if (state.installed.size > 1) {
            SegmentedRow(
                "Language",
                VoiceLanguageMode.entries,
                prefs.mode,
                { when (it) { VoiceLanguageMode.ENGLISH -> "English"; VoiceLanguageMode.HINDI -> "Hindi"; VoiceLanguageMode.BOTH -> "Both" } },
                { mode ->
                    store.update { it.copy(mode = mode) }
                    // Telling the two apart needs the small language finder.
                    if (mode == VoiceLanguageMode.BOTH && !state.hasFinder) {
                        packs.download(state.installed)?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                    }
                },
                description = if (prefs.mode == VoiceLanguageMode.BOTH) "Kirie hears which one you speak, with a 4 MB language finder" else "",
            )
        }
        SwitchRow("Search bar's mic", "Listens with Kirie instead of the phone's voice input", prefs.barMic) { v -> store.update { it.copy(barMic = v) } }
        SwitchRow("Mic in the drawer's search", "A mic in the search field", prefs.drawerMic) { v -> store.update { it.copy(drawerMic = v) } }
        SwitchRow("Say \"open\" to open an app", "\"Open WhatsApp\" or \"व्हाट्सएप खोलो\" opens it straight away", prefs.openApps) { v -> store.update { it.copy(openApps = v) } }
        NoteText("You can also give voice search to a gesture, under Gestures.")
    }
}

private fun percent(done: Long, total: Long) = if (total <= 0) 0 else (done * 100 / total).toInt()
