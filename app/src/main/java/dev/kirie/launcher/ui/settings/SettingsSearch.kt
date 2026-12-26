package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What's typed in the settings search; empty when not searching. Rows whose words don't contain
 * it draw nothing.
 */
internal val LocalSettingsQuery = compositionLocalOf { "" }

/** The section around a row, so "dock background" finds the Background row in the Dock section. */
internal val LocalSectionTitle = compositionLocalOf { "" }

/** The tab a search result comes from, over its section's name. */
internal val LocalTabTitle = compositionLocalOf { "" }

/** Counts what each section found, so the search can say when nothing matched. Null when not searching. */
internal val LocalSearchHits = staticCompositionLocalOf<SearchHits?> { null }

internal class SearchHits {
    private val rows = mutableStateMapOf<Any, Int>()

    /** True once every section has reported and none of them had a match. */
    val nothingFound: Boolean get() = rows.isNotEmpty() && rows.values.all { it == 0 }

    fun report(section: Any, found: Int) { rows[section] = found }

    fun forget(section: Any) { rows.remove(section) }
}

/** Whether this is drawn as a search result, where every row needs its name. */
@Composable
@ReadOnlyComposable
internal fun inSearch(): Boolean = LocalSearchHits.current != null
