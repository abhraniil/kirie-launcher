package dev.kirie.launcher.data

import org.json.JSONObject

/**
 * Kirie's backup file: settings, home layout and per-app edits in one JSON document.
 *
 * Home-screen widgets are left out on purpose: Android ties each widget to an id that only
 * this install can use, so a restored widget would be an empty box. Everything else (apps,
 * folders, Kirie's clock, pinned shortcuts, dock) comes back as it was.
 */
object Backup {
    const val VERSION = 1
    private const val MAGIC = "kirie_backup"

    fun build(settings: JSONObject, layout: HomeLayout, overrides: Map<String, AppOverride>): JSONObject =
        JSONObject()
            .put(MAGIC, VERSION)
            .put("settings", settings)
            .put("layout", LayoutCodec.toJson(withoutWidgets(layout)))
            .put("overrides", OverridesRepository.encode(overrides))

    /** What a backup holds, ready to apply. */
    data class Contents(
        val settings: JSONObject,
        val layout: HomeLayout,
        val overrides: Map<String, AppOverride>,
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
            layout = withoutWidgets(layout).copy(initialized = true),
            overrides = OverridesRepository.decode(root.optString("overrides", "")),
        )
    }

    private fun withoutWidgets(layout: HomeLayout) = layout.copy(items = layout.items.filterNot { it is HomeItem.Widget })
}
