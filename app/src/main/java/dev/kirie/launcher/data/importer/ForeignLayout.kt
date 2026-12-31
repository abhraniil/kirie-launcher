package dev.kirie.launcher.data.importer

import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.LayoutCodec
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.Slot
import kotlin.math.roundToInt

/**
 * A home screen read from another launcher's backup (Nova, Lawnchair, any Launcher3-based
 * launcher, or Android's layout XML), before its apps are matched to the ones on this phone.
 *
 * Positions are already turned into Kirie's terms: home pages count from 0 in the order the
 * other launcher showed them, and dock places count from 0, left to right.
 */
data class ForeignLayout(
    /** The launcher it came from, for the preview ("Nova Launcher"). */
    val source: String,
    val items: List<ForeignItem>,
    /** The other launcher's grid, when the backup says (otherwise worked out from the items). */
    val columns: Int? = null,
    val rows: Int? = null,
    val dockSlots: Int? = null,
    /** Package of the icon pack the other launcher used, if any. */
    val iconPack: String? = null,
    /** How many positions on the home pages make one cell: 2 when [items] are placed by half cells. */
    val stepsPerCell: Int = 1,
)

sealed interface ForeignItem {
    val slot: Slot

    /** An app icon. [className] may be null when only the package is known. */
    data class App(val packageName: String, val className: String?, override val slot: Slot, val userSerial: Long? = null) : ForeignItem

    data class Folder(val title: String, val apps: List<App>, override val slot: Slot) : ForeignItem

    /** An Android widget, by its provider ("package/class"). */
    data class Widget(val provider: String, override val slot: Slot, val spanX: Int, val spanY: Int) : ForeignItem

    /** A pinned app shortcut ("New message to Ana"). */
    data class Shortcut(val packageName: String, val shortcutId: String, val label: String, override val slot: Slot) : ForeignItem
}

/**
 * Finds the app on this phone that an icon from a backup points at. A backup made on another
 * phone (or before an app update) can name an activity that no longer exists, or a work
 * profile this phone doesn't have, so the match loosens step by step: exact key, the same
 * activity in any profile, then the app's main activity by package.
 */
class AppMatcher(
    /** Every launchable app here, as Kirie keys ("package/activity#serial"). */
    keys: Collection<String>,
    /** Serial number of the personal profile, preferred when a backup's profile isn't here. */
    val mainSerial: Long,
) {
    private class Parsed(val key: String, val pkg: String, val cls: String, val serial: Long)

    private val parsed = keys.mapNotNull { key ->
        val component = key.substringBefore('#')
        val pkg = component.substringBefore('/', "")
        val cls = component.substringAfter('/', "").let { if (it.startsWith(".")) pkg + it else it }
        val serial = key.substringAfter('#', "").toLongOrNull() ?: return@mapNotNull null
        if (pkg.isEmpty()) null else Parsed(key, pkg, cls, serial)
    }
    private val byPackage = parsed.groupBy { it.pkg }

    fun match(packageName: String, className: String?, serial: Long? = null): String? {
        val candidates = byPackage[packageName] ?: return null
        val cls = className?.let { if (it.startsWith(".")) packageName + it else it }
        fun pick(list: List<Parsed>): Parsed? =
            (serial?.let { s -> list.firstOrNull { it.serial == s } })
                ?: list.firstOrNull { it.serial == mainSerial }
                ?: list.firstOrNull()
        val sameActivity = if (cls != null) candidates.filter { it.cls == cls } else emptyList()
        return (pick(sameActivity) ?: pick(candidates))?.key
    }

    /** Matches a Kirie key from a backup ("package/activity#serial"), or null when the app isn't here. */
    fun matchKey(key: String): String? {
        val component = key.substringBefore('#')
        return match(component.substringBefore('/'), component.substringAfter('/', "").ifEmpty { null }, key.substringAfter('#', "").toLongOrNull())
    }
}

/** What an imported layout turned into, ready to show in a preview and then apply. */
data class ImportResult(
    val source: String,
    val layout: HomeLayout,
    val columns: Int,
    val rows: Int,
    val dockSlots: Int,
    val iconPack: String?,
    val apps: Int,
    val folders: Int,
    val widgets: Int,
    val shortcuts: Int,
    /** Apps in the backup that aren't installed on this phone. */
    val missing: Int,
)

object ForeignLayouts {
    /**
     * Turns [foreign] into a Kirie layout. Apps that aren't installed are left out (and counted),
     * folders keep only the apps that are here, a folder left with one app becomes that app,
     * widgets whose app isn't installed are dropped, and the rest are kept as "tap to add"
     * placeholders (Android only lets a widget be added with the person's OK).
     */
    fun convert(
        foreign: ForeignLayout,
        matcher: AppMatcher,
        widgetInstalled: (String) -> Boolean,
        /** Kirie's current grid, used when the backup's grid can't be worked out. */
        fallbackColumns: Int,
        fallbackRows: Int,
        fallbackDock: Int,
    ): ImportResult {
        var missing = 0
        val homeItems = foreign.items.filter { it.slot is Slot.Home }
        val dockItems = foreign.items.filter { it.slot is Slot.Dock }

        fun spanX(item: ForeignItem) = (item as? ForeignItem.Widget)?.spanX ?: 1
        fun spanY(item: ForeignItem) = (item as? ForeignItem.Widget)?.spanY ?: 1
        val usedColumns = homeItems.maxOfOrNull { (it.slot as Slot.Home).x / foreign.stepsPerCell + spanX(it) }
        val usedRows = homeItems.maxOfOrNull { (it.slot as Slot.Home).y / foreign.stepsPerCell + spanY(it) }
        // Without the backup's own grid, keep Kirie's unless the items need more room, so a
        // sparse home screen doesn't shrink the grid.
        val columns = (foreign.columns ?: maxOf(usedColumns ?: 0, fallbackColumns)).coerceIn(LauncherSettings.COLUMNS_RANGE)
        val rows = (foreign.rows ?: maxOf(usedRows ?: 0, fallbackRows)).coerceIn(LauncherSettings.ROWS_RANGE)
        val usedDock = dockItems.maxOfOrNull { (it.slot as Slot.Dock).index + 1 } ?: 0
        val dock = (foreign.dockSlots ?: maxOf(usedDock, fallbackDock)).coerceIn(LauncherSettings.DOCK_RANGE)

        fun app(a: ForeignItem.App): String? = matcher.match(a.packageName, a.className, a.userSerial).also { if (it == null) missing++ }

        var apps = 0
        var folders = 0
        var widgets = 0
        var shortcuts = 0
        val converted = mutableListOf<HomeItem>()
        // Home pages first, top-left to bottom-right, then the dock, so collisions resolve predictably.
        val ordered = homeItems.sortedWith(compareBy({ (it.slot as Slot.Home).page }, { (it.slot as Slot.Home).y }, { (it.slot as Slot.Home).x })) +
            dockItems.sortedBy { (it.slot as Slot.Dock).index }
        ordered.forEach { item ->
            val kirie: HomeItem? = when (item) {
                is ForeignItem.App -> app(item)?.let { apps++; HomeItem.App(it, item.slot) }
                is ForeignItem.Folder -> {
                    val keys = item.apps.mapNotNull(::app).distinct()
                    apps += keys.size
                    when (keys.size) {
                        0 -> null
                        1 -> HomeItem.App(keys[0], item.slot)
                        else -> { folders++; HomeItem.Folder(item.title, keys, item.slot) }
                    }
                }
                is ForeignItem.Widget -> if (item.slot is Slot.Home && widgetInstalled(item.provider)) {
                    widgets++
                    HomeItem.Widget(HomeItem.Widget.PENDING, item.provider, item.slot, item.spanX.coerceIn(1, columns), item.spanY.coerceIn(1, rows))
                } else null
                is ForeignItem.Shortcut -> if (matcher.match(item.packageName, null) != null) {
                    shortcuts++
                    HomeItem.Shortcut(item.packageName, item.shortcutId, matcher.mainSerial, item.label, item.slot)
                } else {
                    missing++
                    null
                }
            }
            if (kirie != null) converted += kirie
        }
        // A grid larger than Kirie's largest is drawn closer together instead of cut off.
        fun shrink(theirs: Int?, ours: Int) = if (theirs != null && theirs > ours) ours.toFloat() / theirs else 1f
        val shrinkX = shrink(foreign.columns, columns)
        val shrinkY = shrink(foreign.rows, rows)
        val fitted = if (foreign.stepsPerCell == 1 && shrinkX == 1f && shrinkY == 1f) converted
        else settle(converted, foreign.stepsPerCell, shrinkX, shrinkY, columns, rows)
        val layout = place(fitted, columns, rows, dock)
        return ImportResult(foreign.source, layout, columns, rows, dock, foreign.iconPack, apps, folders, widgets, shortcuts, missing)
    }

    /**
     * Moves the home items among [items] from a finer or larger grid onto whole cells of this one.
     * Each takes the free cell nearest to where it was, its own row before others, so icons
     * keep their order even when two would round to the same cell.
     */
    private fun settle(items: List<HomeItem>, steps: Int, shrinkX: Float, shrinkY: Float, columns: Int, rows: Int): List<HomeItem> {
        val taken = HashSet<Triple<Int, Int, Int>>()
        fun fit(item: HomeItem): HomeItem {
            val slot = item.slot as? Slot.Home ?: return item
            val spanX = (item.spanX * shrinkX).roundToInt().coerceIn(1, columns)
            val spanY = (item.spanY * shrinkY).roundToInt().coerceIn(1, rows)
            val x = slot.x * shrinkX / steps
            val y = slot.y * shrinkY / steps
            fun cells(at: Pair<Int, Int>) = (0 until spanX).flatMap { dx -> (0 until spanY).map { dy -> Triple(slot.page, at.first + dx, at.second + dy) } }
            val sized = if (item is HomeItem.Widget) item.copy(spanX = spanX, spanY = spanY) else item
            val at = (0..rows - spanY).flatMap { cy -> (0..columns - spanX).map { cx -> cx to cy } }
                .filter { spot -> cells(spot).none { it in taken } }
                .minByOrNull { (cx, cy) -> (cx - x) * (cx - x) + 4 * (cy - y) * (cy - y) }
                // The page is full: place() finds room on another one.
                ?: return sized.moveTo(Slot.Home(slot.page, columns, rows))
            taken += cells(at)
            return sized.moveTo(Slot.Home(slot.page, at.first, at.second))
        }
        // Widgets first: they have the fewest places to go.
        val (large, small) = items.partition { it.spanX > 1 || it.spanY > 1 }
        return large.map(::fit) + small.map(::fit)
    }

    /**
     * Puts [items] into a fresh layout one by one. An item that lands outside the grid or on
     * one already placed (rounding from a finer grid, a dock fuller than Kirie's) moves to the
     * first free spot; a dock item with no room goes to the home screen.
     */
    fun place(items: List<HomeItem>, columns: Int, rows: Int, dockSlots: Int): HomeLayout {
        val keys = items.mapNotNullTo(HashSet()) { (it as? HomeItem.App)?.appKey }
        var layout = HomeLayout(initialized = true)
        var nextDock = 0
        val usedDock = HashSet<Int>()
        // Keep the dock's order but close gaps beyond Kirie's slots.
        items.filter { it.slot is Slot.Dock }.forEach { item ->
            val wanted = (item.slot as Slot.Dock).index
            val index = if (wanted in 0 until dockSlots && wanted !in usedDock) wanted
            else (0 until dockSlots).firstOrNull { it !in usedDock && it >= nextDock } ?: (0 until dockSlots).firstOrNull { it !in usedDock }
            if (index != null && item.spanX == 1 && item.spanY == 1) {
                usedDock += index
                nextDock = index + 1
                layout = layout.copy(items = layout.items + item.moveTo(Slot.Dock(index)))
            } else {
                val slot = LayoutOps.firstFreeHomeSlot(layout, columns, rows, keys) ?: throw dev.kirie.launcher.data.BackupProblem("This layout has more pages than Kirie can fit.")
                layout = layout.copy(items = layout.items + item.moveTo(slot))
            }
        }
        items.filter { it.slot is Slot.Home }.forEach { item ->
            val sx = item.spanX.coerceIn(1, columns)
            val sy = item.spanY.coerceIn(1, rows)
            // Rounding from Nova's finer grid can land one cell past the edge; pull it back in.
            val s = (item.slot as Slot.Home).let {
                it.copy(x = if (it.x + sx == columns + 1) columns - sx else it.x, y = if (it.y + sy == rows + 1) rows - sy else it.y)
            }
            val sized = when (item) {
                is HomeItem.Widget -> item.copy(spanX = sx, spanY = sy)
                is HomeItem.Builtin -> item.copy(spanX = sx, spanY = sy)
                else -> item
            }
            val slot = if (LayoutOps.areaFree(layout, s, sx, sy, columns, rows, keys)) s
            else LayoutOps.firstFreeHomeSlot(layout, columns, rows, keys, s.page.coerceAtLeast(0), sx, sy)
                ?: throw dev.kirie.launcher.data.BackupProblem("This layout has more pages than Kirie can fit.")
            layout = layout.copy(items = layout.items + sized.moveTo(slot))
        }
        val lastPage = layout.homeItems.maxOfOrNull { (it.slot as Slot.Home).page } ?: 0
        return layout.copy(pages = (lastPage + 1).coerceIn(1, LayoutCodec.MAX_PAGES))
    }

    /**
     * Home pages in a backup are often numbered by id (Launcher3 uses ids that can skip), so
     * this maps them to 0, 1, 2… in order.
     */
    fun pageIndex(screens: Collection<Long>): Map<Long, Int> =
        screens.distinct().sorted().withIndex().associate { (i, id) -> id to i }
}
