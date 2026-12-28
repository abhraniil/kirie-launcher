package dev.kirie.launcher.ui.settings

import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.edit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

/**
 * Where settings was left: the tab, each tab's open topic and how far its list was scrolled. Kept on disk, so
 * settings opens there again after Home, after a restart and after an update. It is not a setting:
 * backups leave it out.
 */
class SettingsPlace(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings_place", Context.MODE_PRIVATE)

    var tab: Int
        get() = prefs.getInt(TAB, 0)
        set(value) = prefs.edit { putInt(TAB, value) }

    /** The id of the topic last shown on [tab], or null when its list was closed. */
    internal fun topicOf(tab: Int): String? = prefs.getString(TOPIC + tab, null)

    internal fun saveTopic(tab: Int, id: String?) = prefs.edit { putString(TOPIC + tab, id) }

    internal fun scrollOf(key: String): Int = prefs.getInt(SCROLL + key, 0)

    internal fun saveScroll(key: String, value: Int) = prefs.edit { putInt(SCROLL + key, value) }

    /** The topic that [goTo] or the settings search asked for, until its list has brought it into view. */
    internal var wanted: String? = null

    /** Makes settings open at [topic] of [tab] next time. */
    fun goTo(tab: Int, topic: String) {
        wanted = topic
        prefs.edit {
            putInt(TAB, tab)
            putString(TOPIC + tab, topic)
        }
    }

    private companion object {
        const val TAB = "tab"
        const val TOPIC = "topic_"
        const val SCROLL = "scroll_"
    }
}

/** A scroll position that starts where [place] says [key] was left, and keeps that up to date. */
@Composable
internal fun rememberKeptScroll(place: SettingsPlace, key: String): ScrollState {
    val scroll = remember(place, key) { ScrollState(place.scrollOf(key)) }
    // Saved when the finger rests, in case Android ends Kirie while settings is open.
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.value }.drop(1).collectLatest {
            delay(250)
            place.saveScroll(key, it)
        }
    }
    DisposableEffect(scroll) { onDispose { place.saveScroll(key, scroll.value) } }
    return scroll
}
