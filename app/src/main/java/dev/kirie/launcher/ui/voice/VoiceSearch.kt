package dev.kirie.launcher.ui.voice

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.voice.Heard
import dev.kirie.launcher.voice.Listening
import dev.kirie.launcher.voice.SpokenQueries
import dev.kirie.launcher.voice.SpokenQuery
import dev.kirie.launcher.voice.VoiceEngine
import dev.kirie.launcher.voice.VoiceLanguage
import dev.kirie.launcher.voice.VoiceLanguageMode
import dev.kirie.launcher.voice.VoicePackManager
import dev.kirie.launcher.voice.VoicePacks
import dev.kirie.launcher.voice.VoicePhase
import dev.kirie.launcher.voice.VoicePrefs
import dev.kirie.launcher.voice.VoiceSettings

/**
 * Kirie's own voice search, for the home bar's mic, the drawer's mic and the voice gesture. Kirie
 * Ultimate only: without it [usable] is false and [start] offers Ultimate instead.
 */
@Stable
class VoiceSearch internal constructor(
    private val begin: (VoiceLanguage?) -> Unit,
    private val end: (keep: Boolean) -> Unit,
) {
    /** The dictation on screen, or null. */
    var heard by mutableStateOf<Heard?>(null)
        internal set

    /** Ultimate, a language downloaded (even one that now needs updating) and the library on this phone. */
    var usable by mutableStateOf(false)
        internal set

    var prefs by mutableStateOf(VoicePrefs())
        internal set

    /** Both languages are on the phone, so a dictation can be switched to the other. */
    var twoLanguages by mutableStateOf(false)
        internal set

    val listening: Boolean get() = heard != null

    /** Listens, after asking for the microphone the first time. [language] overrides the settings. */
    fun start(language: VoiceLanguage? = null) = begin(language)

    /** Ends the dictation and searches for what was heard. */
    fun stop() = end(true)

    /** Drops the dictation: nothing more of it reaches the search, from this moment. */
    fun cancel() {
        end(false)
        heard = null
    }

    /** Starts again in the other language. */
    fun switchLanguage() {
        val now = heard?.language ?: return
        val other = VoiceLanguage.entries.firstOrNull { it != now } ?: return
        end(false)
        begin(other)
    }
}

/**
 * [onBegin] opens the place the words go (the drawer), [onText] gets them as they are heard, and
 * [onDone] the finished query. [expect] lists the names worth listening for (apps), the most used first.
 */
@Composable
fun rememberVoiceSearch(
    ultimate: Boolean,
    expect: () -> List<String>,
    onBegin: () -> Unit,
    onText: (String) -> Unit,
    onDone: (SpokenQuery) -> Unit,
    onNeedsSetup: () -> Unit,
    onNeedsUltimate: () -> Unit,
): VoiceSearch {
    val context = LocalContext.current
    val packs = remember { VoicePackManager.get(context) }
    val settings = remember { VoiceSettings.get(context) }
    val packState by packs.state.collectAsStateWithLifecycle()
    val prefs by settings.state.collectAsStateWithLifecycle()
    var listening by remember { mutableStateOf<Listening?>(null) }
    var forced by remember { mutableStateOf<VoiceLanguage?>(null) }
    val latest = rememberUpdatedState(Callbacks(expect, onBegin, onText, onDone, onNeedsSetup, onNeedsUltimate))

    fun listenNow(language: VoiceLanguage?) {
        val installed = packs.state.value.installed
        val now = settings.value
        val start = language?.takeIf { it in installed } ?: VoicePacks.startLanguage(now.mode, installed, now.last) ?: return
        val detect = language == null && VoicePacks.detects(now.mode, installed, packs.state.value.hasFinder)
        latest.value.onBegin()
        listening?.cancel()
        listening = VoiceEngine.listen(context, start, detect, latest.value.expect())
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listenNow(forced)
        else Toast.makeText(context, "Kirie needs the microphone to hear you. You can allow it in Android's settings for Kirie.", Toast.LENGTH_LONG).show()
    }

    val voice = remember {
        VoiceSearch(
            begin = { language ->
                when {
                    !ultimateNow(context) -> latest.value.onNeedsUltimate()
                    !VoiceEngine.available -> Toast.makeText(context, "Offline voice doesn't work on this phone", Toast.LENGTH_SHORT).show()
                    packs.state.value.installed.isEmpty() -> latest.value.onNeedsSetup()
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> listenNow(language)
                    else -> {
                        forced = language
                        askMic.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            end = { keep ->
                val now = listening
                if (keep) {
                    now?.stop()
                } else {
                    now?.cancel()
                    listening = null
                }
            },
        )
    }
    voice.prefs = prefs
    // After an update Kirie still takes the mic and asks for the new file, rather than quietly
    // handing speech to the phone's voice input.
    voice.usable = ultimate && VoiceEngine.available && (packState.installed.isNotEmpty() || packState.outdatedLanguages.isNotEmpty())
    voice.twoLanguages = packState.installed.size > 1

    LaunchedEffect(listening) {
        val now = listening ?: return@LaunchedEffect
        now.state.collect { h ->
            // Dropped or replaced, but this collector hasn't been stopped yet.
            if (listening !== now) return@collect
            when (h.phase) {
                VoicePhase.STARTING, VoicePhase.LISTENING -> {
                    voice.heard = h
                    if (h.text.isNotBlank()) latest.value.onText(SpokenQueries.tidy(h.text))
                }
                VoicePhase.DONE -> {
                    voice.heard = null
                    listening = null
                    val query = SpokenQueries.read(h.text)
                    if (query.text.isEmpty()) Toast.makeText(context, "Kirie didn't hear anything", Toast.LENGTH_SHORT).show()
                    else latest.value.onDone(query)
                }
                VoicePhase.CANCELLED -> {
                    voice.heard = null
                    if (listening === now) listening = null
                }
                VoicePhase.FAILED -> {
                    voice.heard = null
                    listening = null
                    Toast.makeText(context, h.error ?: "Kirie couldn't listen", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    // Ultimate gone (a refund): the mic goes off.
    LaunchedEffect(ultimate) { if (!ultimate) voice.cancel() }
    // Out of sight (another app, the screen off): the mic goes off and nothing is searched or opened.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.cancel() }
    DisposableEffect(Unit) { onDispose { listening?.cancel() } }
    return voice
}

private class Callbacks(
    val expect: () -> List<String>,
    val onBegin: () -> Unit,
    val onText: (String) -> Unit,
    val onDone: (SpokenQuery) -> Unit,
    val onNeedsSetup: () -> Unit,
    val onNeedsUltimate: () -> Unit,
)

private fun ultimateNow(context: android.content.Context) = dev.kirie.launcher.billing.Ultimate.get(context).owned

/** Under the drawer's search field while Kirie listens: the mic, what it is doing, the language and Done. */
@Composable
fun ListeningStrip(voice: VoiceSearch, modifier: Modifier = Modifier) {
    val heard = voice.heard ?: return
    val colors = KirieTheme.colors
    val ring by animateFloatAsState(1f + heard.level * 0.6f, spring(stiffness = 900f), label = "mic level")
    val language = heard.language
    val status = when {
        heard.phase == VoicePhase.STARTING -> "Getting ready…"
        heard.text.isBlank() -> "Listening" + (language?.let { " in ${it.label}" } ?: "")
        else -> "Listening…"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Stop listening", onClick = voice::stop),
        ) {
            Box(Modifier.size(40.dp).scale(ring).clip(CircleShape).background(colors.accentSoft))
            Box(Modifier.size(36.dp).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                status,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                "On your phone, nothing is sent",
                style = TextStyle(fontFamily = Brand, fontSize = 13.sp, color = colors.muted),
            )
        }
        if (voice.twoLanguages && language != null) {
            val other = VoiceLanguage.entries.first { it != language }
            Chip(if (language == VoiceLanguage.HINDI) "हिन्दी" else "EN", "Listen in ${other.label} instead", voice::switchLanguage)
        }
        Chip("Done", "Search for what was heard", voice::stop, primary = true)
    }
}

@Composable
private fun Chip(label: String, description: String, onClick: () -> Unit, primary: Boolean = false) {
    val colors = KirieTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(KirieShapes.Pill)
            .background(if (primary) colors.accent else colors.well)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (primary) colors.onAccent else colors.ink))
    }
}

/** Whether Kirie answers the home bar's mic itself, or hands it to the phone's voice input as before. */
fun VoiceSearch.takesBarMic(): Boolean = usable && prefs.barMic

/** Whether the drawer's search field shows a mic. */
fun VoiceSearch.inDrawer(): Boolean = usable && prefs.drawerMic

/** The language a dictation would start in, for settings. */
internal fun VoiceLanguageMode.label(): String = when (this) {
    VoiceLanguageMode.ENGLISH -> "English"
    VoiceLanguageMode.HINDI -> "Hindi"
    VoiceLanguageMode.BOTH -> "Both"
}
