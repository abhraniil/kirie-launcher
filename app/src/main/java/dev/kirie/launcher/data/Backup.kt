package dev.kirie.launcher.data

import org.json.JSONObject

/**
 * Kirie's backup file: settings, home layout and per-app edits in one JSON document.
 *
 * Android widgets are saved by what they are (their provider, place and size), not by their
 * widget id, which only this install can use. After a restore they come back as "tap to add"
 * placeholders in the same spot ([HomeItem.Widget.isPending]); Kirie binds them straight away
 * where Android allows it. Everything else (apps, folders, Kirie's own widgets, pinned
 * shortcuts, dock, pages, the text of notes, World clock cities, lists and counters) comes back as it was. The pictures
 * of Photo widgets are not in the file; they have to be chosen again.
 *
 * Version 1 files (before widgets were saved) still restore.
 */
object Backup {
    const val VERSION = 2
    private const val MAGIC = "kirie_backup"

    fun build(
        settings: JSONObject,
        layout: HomeLayout,
        overrides: Map<String, AppOverride>,
        notes: Map<String, String> = emptyMap(),
        clocks: Map<String, String> = emptyMap(),
        widgets: Map<String, String> = emptyMap(),
    ): JSONObject =
        JSONObject()
            .put(MAGIC, VERSION)
            .put("settings", settings)
            .put("layout", LayoutCodec.toJson(widgetsAsPending(layout)))
            .put("overrides", OverridesRepository.encode(overrides))
            .put("notes", JSONObject(notes))
            .put("clocks", JSONObject(clocks))
            .put("widgets", JSONObject(widgets))

    /** What a backup holds, ready to apply. */
    data class Contents(
        val settings: JSONObject,
        val layout: HomeLayout,
        val overrides: Map<String, AppOverride>,
        /** Text of the Note widgets, by widget id. Empty in files from before notes were saved. */
        val notes: Map<String, String> = emptyMap(),
        /** Cities of the World clock widgets, by widget id. */
        val clocks: Map<String, String> = emptyMap(),
        /** What the to-do, habit, countdown and people widgets hold (see [WidgetStore]), by widget id. */
        val widgets: Map<String, String> = emptyMap(),
    )

    /** Reads a backup, or returns null if [text] isn't one. Throws a [BackupProblem] if only a newer Kirie can read it. */
    fun parse(text: String): Contents? {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            return null
        }
        val version = root.optInt(MAGIC, 0)
        if (version > VERSION) throw BackupProblem("This backup is from a newer Kirie. Update Kirie, then import it again.")
        if (version < 1) return null
        val settings = root.optJSONObject("settings") ?: return null
        // Restoring replaces the home screen, so a file without one is not a backup.
        val layout = withoutStrayPages(LayoutCodec.fromJson(root.optJSONObject("layout") ?: return null))
        return Contents(
            settings = settings,
            layout = widgetsAsPending(layout).copy(initialized = true),
            overrides = OverridesRepository.decode(root.optString("overrides", "")),
            notes = textById(root, "notes"),
            clocks = textById(root, "clocks"),
            widgets = textById(root, "widgets"),
        )
    }

    /**
     * Drops items on pages no home screen has: a damaged or hand-edited page number would otherwise
     * make Kirie build millions of pages. Only for files being imported, never for the saved layout.
     */
    private fun withoutStrayPages(layout: HomeLayout) = layout.copy(
        items = layout.items.filter { item -> (item.slot as? Slot.Home)?.let { it.page in 0 until LayoutCodec.MAX_PAGES } != false },
    )

    private fun textById(root: JSONObject, name: String): Map<String, String> =
        root.optJSONObject(name)?.let { n -> n.keys().asSequence().associateWith { n.optString(it) } }.orEmpty()

    /** Widget ids belong to one install, so a backup keeps only what each widget is and where. */
    private fun widgetsAsPending(layout: HomeLayout) =
        layout.mapAppWidgets { it.copy(appWidgetId = HomeItem.Widget.PENDING) }
}
