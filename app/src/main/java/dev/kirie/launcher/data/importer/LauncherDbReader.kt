package dev.kirie.launcher.data.importer

import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import dev.kirie.launcher.data.Slot
import java.io.File
import kotlin.math.roundToInt

/**
 * Reads the home screen out of a Launcher3-style database: the `favorites` table that Nova
 * (nova.db), Lawnchair (launcher.db) and most launchers built on Android's own launcher keep.
 *
 * Each row is an app, folder, widget or shortcut. `container` says where it sits: -100 the home
 * screen, -101 the dock, and a folder's row id for apps inside that folder. Nova also keeps
 * "smart folders" (drawer groups shown as folders) under containers of -200 and below.
 */
internal object LauncherDbReader {
    private const val TAG = "KirieImport"

    private const val DESKTOP = -100L
    private const val HOTSEAT = -101L

    private const val TYPE_APP = 0
    private const val TYPE_SHORTCUT = 1
    private const val TYPE_FOLDER = 2
    private const val TYPE_WIDGET = 4
    private const val TYPE_DEEP_SHORTCUT = 6

    /** The extra Launcher3 (and Nova) put the shortcut id in, in a deep shortcut's intent. */
    private const val EXTRA_SHORTCUT_ID = "shortcut_id"

    private val COLUMNS = setOf(
        "_id", "container", "itemType", "intent", "title", "screen", "cellX", "cellY", "spanX", "spanY", "appWidgetProvider", "rank", "profileId",
    )

    private class Row(
        val id: Long,
        val container: Long,
        val type: Int,
        val intent: String?,
        val title: String?,
        val screen: Long,
        val cellX: Int,
        val cellY: Int,
        val spanX: Int,
        val spanY: Int,
        val provider: String?,
        val rank: Int?,
        val profile: Long?,
    )

    /** Returns null when [file] isn't a database with a `favorites` table. */
    fun read(file: File, source: String, nova: Boolean, config: NovaConfig? = null): ForeignLayout? {
        val db = try {
            // Kirie's own copy, opened for writing: what a "-wal" file beside it holds is only read then.
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
        } catch (e: Exception) {
            Log.w(TAG, "Not a database", e)
            return null
        }
        return db.use {
            if (!hasTable(it, "favorites")) return null
            // Only what is needed: rows also hold pictures of icons, and a large one can't be read at all.
            val present = it.rawQuery("SELECT * FROM favorites LIMIT 0", null).use { c -> c.columnNames.filter { name -> name in COLUMNS } }
            if (present.isEmpty()) return null
            val rows = it.rawQuery("SELECT ${present.joinToString { name -> "\"$name\"" }} FROM favorites", null).use { c -> readRows(c) }
            val screenOrder = if (hasTable(it, "workspaceScreens")) screenRanks(it) else null
            build(rows, source, nova, config, screenOrder)
        }
    }

    private fun hasTable(db: SQLiteDatabase, name: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name)).use { it.moveToFirst() }

    /** Older Launcher3 versions keep page order in workspaceScreens (screen id → rank). */
    private fun screenRanks(db: SQLiteDatabase): Map<Long, Int>? = try {
        db.rawQuery("SELECT _id FROM workspaceScreens ORDER BY screenRank", null).use { c ->
            buildMap { var i = 0; while (c.moveToNext()) put(c.getLong(0), i++) }
        }.takeIf { it.isNotEmpty() }
    } catch (e: Exception) {
        null
    }

    private fun readRows(c: Cursor): List<Row> {
        fun col(name: String) = c.getColumnIndex(name)
        val id = col("_id"); val container = col("container"); val type = col("itemType")
        val intent = col("intent"); val title = col("title"); val screen = col("screen")
        val cellX = col("cellX"); val cellY = col("cellY"); val spanX = col("spanX"); val spanY = col("spanY")
        val provider = col("appWidgetProvider"); val rank = col("rank"); val profile = col("profileId")
        if (id < 0 || container < 0 || type < 0) return emptyList()
        fun str(i: Int) = if (i < 0 || c.isNull(i)) null else c.getString(i)
        // Nova stores positions as decimals on its finer "subgrid"; Launcher3 as whole numbers.
        fun num(i: Int) = if (i < 0 || c.isNull(i)) 0 else c.getDouble(i).roundToInt()
        fun long(i: Int) = if (i < 0 || c.isNull(i)) null else c.getLong(i)
        val out = ArrayList<Row>()
        while (c.moveToNext()) {
            out += Row(
                id = c.getLong(id),
                container = c.getLong(container),
                type = c.getInt(type),
                intent = str(intent),
                title = str(title),
                screen = long(screen) ?: 0,
                cellX = num(cellX),
                cellY = num(cellY),
                spanX = num(spanX).coerceAtLeast(1),
                spanY = num(spanY).coerceAtLeast(1),
                provider = str(provider),
                rank = long(rank)?.toInt(),
                profile = long(profile),
            )
        }
        return out
    }

    private fun build(rows: List<Row>, source: String, nova: Boolean, config: NovaConfig?, screenOrder: Map<Long, Int>?): ForeignLayout {
        // Nova smart folders: the folder row's intent names its drawer group (…FOLDER%3A-208…),
        // and that group's apps sit in container -208.
        val smartFolders = HashMap<Long, Long>()
        rows.filter { it.type == TYPE_FOLDER && it.container == DESKTOP }.forEach { row ->
            val intent = row.intent ?: return@forEach
            val at = intent.indexOf("FOLDER%3A")
            if (at >= 0) {
                intent.substring(at + "FOLDER%3A".length).takeWhile { it == '-' || it.isDigit() }.toLongOrNull()?.let { smartFolders[it] = row.id }
            }
        }
        fun parent(row: Row): Long = smartFolders[row.container] ?: row.container

        val desktop = rows.filter { it.container == DESKTOP }
        val pages = screenOrder ?: ForeignLayouts.pageIndex(desktop.map { it.screen })
        // Dock order: Launcher3 keeps the position in `screen` (and `rank`), Nova in `cellX`.
        val dock = rows.filter { it.container == HOTSEAT }
            .sortedWith(if (nova) compareBy({ it.screen }, { it.cellX }) else compareBy({ it.rank ?: it.screen.toInt() }, { it.cellX }))
        // Keep empty dock spots where the position is clear (one-page dock); otherwise close up.
        val positions = dock.map { if (nova) it.cellX else it.rank ?: it.screen.toInt() }
        val keepGaps = (!nova || dock.all { it.screen == 0L }) && positions.all { it >= 0 } && positions.distinct().size == positions.size
        val dockIndex = dock.withIndex().associate { (i, row) -> row.id to if (keepGaps) positions[i] else i }

        val children = rows.filter { it.container >= 0 || it.container in smartFolders }.groupBy(::parent)

        fun slotOf(row: Row): Slot? = when (row.container) {
            DESKTOP -> pages[row.screen]?.let { Slot.Home(it, row.cellX.coerceAtLeast(0), row.cellY.coerceAtLeast(0)) }
            HOTSEAT -> dockIndex[row.id]?.let { Slot.Dock(it) }
            else -> null
        }

        val items = (desktop + dock).mapNotNull { row ->
            val slot = slotOf(row) ?: return@mapNotNull null
            when (row.type) {
                TYPE_APP, TYPE_SHORTCUT -> appFrom(row.intent, slot, row.profile)
                TYPE_DEEP_SHORTCUT -> deepShortcut(row.intent, row.title, slot)
                TYPE_FOLDER -> {
                    val members = children[row.id].orEmpty()
                    // Launcher3 orders a folder by `rank`; Nova (and old Launcher3) by its page and cell.
                    val byCell = nova || members.all { it.rank == null }
                    val apps = members
                        .sortedWith(if (byCell) compareBy({ it.screen }, { it.cellY }, { it.cellX }) else compareBy { it.rank ?: 0 })
                        .mapNotNull { appFrom(it.intent, slot, it.profile) }
                    ForeignItem.Folder(row.title.orEmpty(), apps, slot)
                }
                TYPE_WIDGET -> row.provider?.takeIf { '/' in it }?.let { ForeignItem.Widget(it, slot, row.spanX, row.spanY) }
                else -> null
            }
        }
        // Only Nova says how big its dock is; otherwise Kirie keeps its own unless more is needed.
        return ForeignLayout(source, items, config?.columns, config?.rows, config?.dockColumns, config?.iconPack)
    }

    private fun appFrom(intentUri: String?, slot: Slot, profile: Long?): ForeignItem.App? {
        val intent = parse(intentUri) ?: return null
        val component = intent.component
        val pkg = component?.packageName ?: intent.`package` ?: return null
        return ForeignItem.App(pkg, component?.className, slot, profile)
    }

    private fun deepShortcut(intentUri: String?, title: String?, slot: Slot): ForeignItem.Shortcut? {
        val intent = parse(intentUri) ?: return null
        val pkg = intent.`package` ?: intent.component?.packageName ?: return null
        val id = intent.getStringExtra(EXTRA_SHORTCUT_ID) ?: return null
        return ForeignItem.Shortcut(pkg, id, title.orEmpty(), slot)
    }

    private fun parse(uri: String?): Intent? = try {
        uri?.let { Intent.parseUri(it, 0) }
    } catch (e: Exception) {
        null
    }
}

/** The few Nova settings that matter for the layout, from nova.xml (Nova's preferences file). */
data class NovaConfig(val columns: Int?, val rows: Int?, val dockColumns: Int?, val iconPack: String?) {
    companion object {
        private val GRID = Regex("""<string name="desktop_grid">([^<]*)</string>""")
        private val DOCK = Regex("""<int name="dock_grid_cols" value="(\d+)"\s*/>""")
        private val ICON_PACK = Regex("""<string name="theme_icon_pack">([^<]*)</string>""")
        private val SIZE = Regex("""(\d+)x(\d+)""")

        /**
         * Nova writes the home grid as "rows x columns" (for example "6x5"), the dock's size
         * as an int, and the icon pack as "type:label:package".
         */
        fun parse(xml: String): NovaConfig {
            val grid = GRID.find(xml)?.groupValues?.get(1)?.let { SIZE.find(it) }
            val pack = ICON_PACK.find(xml)?.groupValues?.get(1)?.split(':')?.getOrNull(2)?.takeIf { it.isNotBlank() }
            return NovaConfig(
                columns = grid?.groupValues?.get(2)?.toIntOrNull(),
                rows = grid?.groupValues?.get(1)?.toIntOrNull(),
                dockColumns = DOCK.find(xml)?.groupValues?.get(1)?.toIntOrNull(),
                iconPack = pack,
            )
        }
    }
}
