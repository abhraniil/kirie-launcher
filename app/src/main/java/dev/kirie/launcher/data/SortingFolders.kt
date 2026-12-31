package dev.kirie.launcher.data

import android.content.pm.ApplicationInfo

/** Folders that fill themselves with every app of one of Android's kinds (Ultimate). */
object SortingFolders {
    /** The kinds to choose from, as (ApplicationInfo.CATEGORY_*, name). */
    val KINDS: List<Pair<Int, String>> = listOf(
        ApplicationInfo.CATEGORY_SOCIAL to "Social",
        ApplicationInfo.CATEGORY_GAME to "Games",
        ApplicationInfo.CATEGORY_AUDIO to "Music",
        ApplicationInfo.CATEGORY_VIDEO to "Video",
        ApplicationInfo.CATEGORY_IMAGE to "Photos",
        ApplicationInfo.CATEGORY_NEWS to "News",
        ApplicationInfo.CATEGORY_MAPS to "Maps",
        ApplicationInfo.CATEGORY_PRODUCTIVITY to "Work",
    )

    fun name(kind: Int): String = KINDS.firstOrNull { it.first == kind }?.second ?: "Folder"

    /** A sorting folder, as far as this needs to know an app. */
    data class App(val key: String, val label: String, val category: Int)

    /**
     * [layout] with every sorting folder holding the apps of its kind, by name. The apps it held keep
     * their order, so one the person moved to the front stays there. A kind with no app at all leaves
     * the folder as it was.
     */
    fun sort(layout: HomeLayout, apps: List<App>): HomeLayout {
        if (layout.items.none { it is HomeItem.Folder && it.auto >= 0 }) return layout
        val byKind = apps.sortedBy { it.label.lowercase() }.groupBy({ it.category }, { it.key })
        var changed = false
        val items = layout.items.map { item ->
            if (item !is HomeItem.Folder || item.auto < 0) return@map item
            val all = byKind[item.auto] ?: return@map item
            val kept = item.appKeys.filter { it in all }
            val next = kept + (all - kept.toSet())
            if (next == item.appKeys) item else item.copy(appKeys = next).also { changed = true }
        }
        return if (changed) layout.copy(items = items) else layout
    }
}
