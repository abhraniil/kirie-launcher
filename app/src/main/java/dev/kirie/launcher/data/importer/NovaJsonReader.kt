package dev.kirie.launcher.data.importer

import dev.kirie.launcher.data.Slot
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads Nova's home layout as JSON ("nova-home-layout.json"), which holds the home screen alone,
 * without the settings and widgets of a full `.novabackup`:
 *
 * ```
 * {"kind": "home", "version": 1, "columns": 9, "rows": 12, "subgrid": true, "dockColumns": 7, "items": [
 *   {"placement": {"kind": "desktop", "page": 0, "x": 16, "y": 19},
 *    "content": {"kind": "app", "app": {"component": "pkg/class", "profile": "personal"}}},
 *   {"placement": {"kind": "dock", "page": 0, "column": 0},
 *    "content": {"kind": "folder", "title": "Games", "apps": [{"component": "pkg/class"}]}}]}
 * ```
 *
 * With `subgrid` on, x and y count half cells: 16 is the last of nine columns.
 */
internal object NovaJsonReader {
    /** Null when [text] isn't such a layout. */
    fun read(text: String): ForeignLayout? {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (root.optString("kind") != "home") return null
        val entries = root.optJSONArray("items")?.objects() ?: return null
        val dockColumns = root.optInt("dockColumns").takeIf { it > 0 }
        val hasDock = root.optBoolean("dockEnabled", true)
        val items = entries.mapNotNull { entry ->
            val placement = entry.optJSONObject("placement") ?: return@mapNotNull null
            val slot = when (placement.optString("kind")) {
                "desktop" -> Slot.Home(placement.optInt("page").coerceAtLeast(0), placement.optInt("x").coerceAtLeast(0), placement.optInt("y").coerceAtLeast(0))
                "dock" -> if (hasDock) Slot.Dock(placement.optInt("page") * (dockColumns ?: 0) + placement.optInt("column")) else return@mapNotNull null
                else -> return@mapNotNull null
            }
            val content = entry.optJSONObject("content") ?: return@mapNotNull null
            when (content.optString("kind")) {
                "app" -> content.optJSONObject("app")?.let { app(it, slot) }
                "folder" -> ForeignItem.Folder(content.optString("title"), content.optJSONArray("apps")?.objects().orEmpty().mapNotNull { app(it, slot) }, slot)
                // The files seen so far hold only apps and folders.
                else -> null
            }
        }
        return ForeignLayout(
            source = "Nova Launcher",
            items = items,
            columns = root.optInt("columns").takeIf { it > 0 },
            rows = root.optInt("rows").takeIf { it > 0 },
            dockSlots = dockColumns.takeIf { hasDock },
            stepsPerCell = if (root.optBoolean("subgrid")) 2 else 1,
        )
    }

    private fun app(o: JSONObject, slot: Slot): ForeignItem.App? {
        val component = o.optString("component")
        val pkg = component.substringBefore('/').ifEmpty { return null }
        return ForeignItem.App(pkg, component.substringAfter('/', "").ifEmpty { null }, slot)
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull(::optJSONObject)
}
