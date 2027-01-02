package dev.kirie.launcher.voice

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How Kirie's own voice search behaves. All of it is Kirie Ultimate. */
data class VoicePrefs(
    val mode: VoiceLanguageMode = VoiceLanguageMode.ENGLISH,
    /** Downloads wait for Wi-Fi (or another network that isn't charged by the megabyte). */
    val wifiOnly: Boolean = true,
    /** The home search bar's mic listens with Kirie, not the phone's voice input. */
    val barMic: Boolean = true,
    /** A mic in the drawer's search field. */
    val drawerMic: Boolean = true,
    /** "Open WhatsApp" opens it, without showing the results first. */
    val openApps: Boolean = true,
    /** The language of the last dictation, to start the next one in. */
    val last: VoiceLanguage? = null,
)

/**
 * Kept apart from LauncherSettings on purpose: it goes with the language files, which stay on this
 * phone and are not in backups.
 */
class VoiceSettings private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("voice", Context.MODE_PRIVATE)
    private val _prefs = MutableStateFlow(read())
    val state: StateFlow<VoicePrefs> = _prefs.asStateFlow()
    val value: VoicePrefs get() = _prefs.value

    private fun read() = VoicePrefs(
        mode = runCatching { VoiceLanguageMode.valueOf(prefs.getString(MODE, null) ?: "") }.getOrDefault(VoiceLanguageMode.ENGLISH),
        wifiOnly = prefs.getBoolean(WIFI_ONLY, true),
        barMic = prefs.getBoolean(BAR_MIC, true),
        drawerMic = prefs.getBoolean(DRAWER_MIC, true),
        openApps = prefs.getBoolean(OPEN_APPS, true),
        last = runCatching { VoiceLanguage.valueOf(prefs.getString(LAST, null) ?: "") }.getOrNull(),
    )

    fun update(change: (VoicePrefs) -> VoicePrefs) {
        val next = change(_prefs.value)
        prefs.edit {
            putString(MODE, next.mode.name)
            putBoolean(WIFI_ONLY, next.wifiOnly)
            putBoolean(BAR_MIC, next.barMic)
            putBoolean(DRAWER_MIC, next.drawerMic)
            putBoolean(OPEN_APPS, next.openApps)
            if (next.last == null) remove(LAST) else putString(LAST, next.last.name)
        }
        _prefs.value = next
    }

    companion object {
        private const val MODE = "mode"
        private const val WIFI_ONLY = "wifi_only"
        private const val BAR_MIC = "bar_mic"
        private const val DRAWER_MIC = "drawer_mic"
        private const val OPEN_APPS = "open_apps"
        private const val LAST = "last_language"

        @Volatile private var instance: VoiceSettings? = null

        fun get(context: Context): VoiceSettings = instance ?: synchronized(this) {
            instance ?: VoiceSettings(context).also { instance = it }
        }
    }
}
