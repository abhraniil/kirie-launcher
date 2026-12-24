package dev.kirie.launcher.data

import org.json.JSONObject

/**
 * Kirie's backup file: settings, home layout and per-app edits in one JSON document.
 *
 * Android widgets are saved by what they are (their provider, place and size), not by their
 * widget id, which only this install can use. After a restore they come back as "tap to add"
 * placeholders in the same spot ([HomeItem.Widget.isPending]); Kirie binds them straight away
 * where Android allows it. Everything else (apps, folders, Kirie's own widgets, pinned
 * shortcuts, dock, pages, the text of notes, World clock cities) comes back as it was.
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
    ): JSONObject =
        JSONObject()
            .put(MAGIC, VERSION)
            .put("settings", settings)
            .put("layout", LayoutCodec.toJson(widgetsAsPending(layout)))
            .put("overrides", OverridesRepository.encode(overrides))
            .put("notes", JSONObject(notes))
            .put("clocks", JSONObject(clocks))

    /** What a backup holds, ready to apply. */
    data class Contents(
        val settings: JSONObject,
        val layout: HomeLayout,
        val overrides: Map<String, AppOverride>,
        /** Text of the Note widgets, by widget id. Empty in files from before notes were saved. */
        val notes: Map<String, String> = emptyMap(),
        /** Cities of the World clock widgets, by widget id. */
        val clocks: Map<String, String> = emptyMap(),
    )

    /** Reads a backup, or returns null if [text] isn't one Kirie can restore. */
    fun parse(text: String): Contents? {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            return null
        }
        val version = root.optInt(MAGIC, 0)
        if (version < 1 || version > VERSION) return null
        val settings = root.optJSONObject("settings") ?: return null
        val layout = root.optJSONObject("layout")?.let { LayoutCodec.fromJson(it) } ?: HomeLayout()
        return Contents(
            settings = settings,
            layout = widgetsAsPending(layout).copy(initialized = true),
            overrides = OverridesRepository.decode(root.optString("overrides", "")),
            notes = textById(root, "notes"),
            clocks = textById(root, "clocks"),
        )
    }

    private fun textById(root: JSONObject, name: String): Map<String, String> =
        root.optJSONObject(name)?.let { n -> n.keys().asSequence().associateWith { n.optString(it) } }.orEmpty()

    /** Widget ids belong to one install, so a backup keeps only what each widget is and where. */
    private fun widgetsAsPending(layout: HomeLayout) =
        layout.mapAppWidgets { it.copy(appWidgetId = HomeItem.Widget.PENDING) }
}
