package dev.kirie.launcher.data

/**
 * Pure functions that edit a [HomeLayout]. Kept free of Android classes so they are
 * easy to reason about and to unit-test.
 *
 * "Live" keys are the apps that are currently installed. An item whose app is gone
 * (for example an app on an unmounted SD card) stays stored but is not drawn; if
 * something is dropped on its cell, the stale item is replaced.
 */
object LayoutOps {

    fun isFree(layout: HomeLayout, slot: Slot, liveKeys: Set<String>): Boolean =
        layout.items.none { it.slot == slot && it.appKey in liveKeys }

    /** First empty home cell, scanning pages left to right, rows top to bottom. */
    fun firstFreeHomeSlot(
        layout: HomeLayout,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
        startPage: Int = 0,
    ): Slot.Home {
        var page = startPage
        while (true) {
            for (y in 0 until rows) for (x in 0 until columns) {
                val slot = Slot.Home(page, x, y)
                if (isFree(layout, slot, liveKeys)) return slot
            }
            page++
        }
    }

    /**
     * Moves an icon from [from] to [to], or adds a new one when [from] is null
     * (dragged out of the app drawer).
     *
     * - Moving onto an occupied slot swaps the two icons.
     * - Adding onto an occupied home cell puts the new icon in the first free cell of
     *   that page (or a later page). Adding onto an occupied dock slot is refused.
     */
    fun drop(
        layout: HomeLayout,
        appKey: String,
        from: Slot?,
        to: Slot,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
    ): HomeLayout {
        if (from == to) return layout
        // Forget stale (uninstalled) icons on the target cell.
        val items = layout.items.filterNot { it.slot == to && it.appKey !in liveKeys }
        val occupant = items.firstOrNull { it.slot == to }

        if (from == null) {
            val target = when {
                occupant == null -> to
                to is Slot.Home -> firstFreeHomeSlot(layout.copy(items = items), columns, rows, liveKeys, to.page)
                else -> return layout
            }
            return layout.copy(items = items + HomeItem(appKey, target))
        }

        val moved = items.map { item ->
            when {
                item.appKey == appKey && item.slot == from -> item.copy(slot = to)
                occupant != null && item === occupant -> item.copy(slot = from)
                else -> item
            }
        }
        return layout.copy(items = moved)
    }

    fun remove(layout: HomeLayout, item: HomeItem): HomeLayout =
        layout.copy(items = layout.items - item)

    /** Drops every icon of an uninstalled package (keys look like "pkg/cls#serial"). */
    fun removePackage(layout: HomeLayout, packageName: String, userSerial: Long): HomeLayout =
        layout.copy(items = layout.items.filterNot {
            it.appKey.startsWith("$packageName/") && it.appKey.endsWith("#$userSerial")
        })

    /**
     * Keeps every icon visible after the grid or dock shrinks: icons that fall outside
     * the new bounds move to the first free home cells.
     */
    fun fitToGrid(layout: HomeLayout, columns: Int, rows: Int, dockSlots: Int, liveKeys: Set<String>): HomeLayout {
        fun fits(slot: Slot) = when (slot) {
            is Slot.Home -> slot.x < columns && slot.y < rows
            is Slot.Dock -> slot.index < dockSlots
        }
        val (inside, outside) = layout.items.partition { fits(it.slot) }
        if (outside.isEmpty()) return layout
        var result = layout.copy(items = inside)
        outside.filter { it.appKey in liveKeys }.forEach { item ->
            val slot = firstFreeHomeSlot(result, columns, rows, liveKeys)
            result = result.copy(items = result.items + item.copy(slot = slot))
        }
        return result
    }
}
