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
 * Where settings was left: the tab, the open page and how far each was scrolled. Kept on disk, so
 * settings opens there again after Home, after a restart and after an update. It is not a setting:
 * backups leave it out.
 */
class SettingsPlace(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings_place", Context.MODE_PRIVATE)

    var tab: Int
        get() = prefs.getInt(TAB, 0)
        set(value) = prefs.edit { putInt(TAB, value) }

    /** The open page's id, or null when only the tabs showed. */
    var page: String?
        get() = prefs.getString(PAGE, null)
        set(value) = prefs.edit { putString(PAGE, value) }

    internal fun scrollOf(key: String): Int = prefs.getInt(SCROLL + key, 0)

    internal fun saveScroll(key: String, value: Int) = prefs.edit { putInt(SCROLL + key, value) }

    /** Makes settings open at the top of [tab] next time. */
    fun goToTab(tab: Int) = prefs.edit {
        putInt(TAB, tab)
        remove(PAGE)
        remove(SCROLL + tabKey(tab))
    }

    internal companion object {
        private const val TAB = "tab"
        private const val PAGE = "page"
        private const val SCROLL = "scroll_"

        fun tabKey(tab: Int) = "tab_$tab"
        fun pageKey(id: String) = "page_$id"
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
