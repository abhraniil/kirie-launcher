package dev.kirie.launcher.data

/**
 * Pure functions that edit a [HomeLayout]. Kept free of Android classes so they are
 * easy to reason about and to unit-test.
 *
 * "Live" keys are the apps that are currently installed. An app icon whose app is gone
 * (for example an app on an unmounted SD card) stays stored but is not drawn; if
 * something is dropped on its cell, the stale icon is replaced. Folders, widgets and
 * shortcuts always count as live.
 */
object LayoutOps {

    fun HomeItem.isLive(liveKeys: Set<String>): Boolean = this !is HomeItem.App || appKey in liveKeys

    /** The live item covering [slot], if any. */
    fun occupant(layout: HomeLayout, slot: Slot, liveKeys: Set<String>, ignoreId: String? = null): HomeItem? =
        layout.items.firstOrNull { it.id != ignoreId && it.isLive(liveKeys) && slot in it.cells() }

    fun isFree(layout: HomeLayout, slot: Slot, liveKeys: Set<String>): Boolean =
        occupant(layout, slot, liveKeys) == null

    /** True when a [spanX] × [spanY] block at [slot] lies inside the grid and covers no other live item. */
    fun areaFree(
        layout: HomeLayout,
        slot: Slot.Home,
        spanX: Int,
        spanY: Int,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
        ignoreId: String? = null,
    ): Boolean {
        if (slot.page !in 0 until LayoutCodec.MAX_PAGES || spanX !in 1..columns || spanY !in 1..rows ||
            slot.x !in 0..(columns - spanX) || slot.y !in 0..(rows - spanY)) return false
        for (dy in 0 until spanY) for (dx in 0 until spanX) {
            if (occupant(layout, Slot.Home(slot.page, slot.x + dx, slot.y + dy), liveKeys, ignoreId) != null) return false
        }
        return true
    }

    /** First empty block of the given size, scanning pages left to right, rows top to bottom. */
    fun firstFreeHomeSlot(
        layout: HomeLayout,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
        startPage: Int = 0,
        spanX: Int = 1,
        spanY: Int = 1,
    ): Slot.Home? {
        val sx = spanX.coerceIn(1, columns)
        val sy = spanY.coerceIn(1, rows)
        val occupied = layout.homeItems.asSequence().filter { it.isLive(liveKeys) }.flatMap { it.cells().asSequence() }.toHashSet()
        for (page in startPage.coerceAtLeast(0) until LayoutCodec.MAX_PAGES) {
            for (y in 0..rows - sy) for (x in 0..columns - sx) {
                val fits = (y until y + sy).all { dy ->
                    (x until x + sx).all { dx -> Slot.Home(page, dx, dy) !in occupied }
                }
                if (fits) return Slot.Home(page, x, y)
            }
        }
        return null
    }

    /** The free cell nearest to [slot] on its page, or null when the page is full. */
    fun nearestFreeCell(layout: HomeLayout, slot: Slot.Home, columns: Int, rows: Int, liveKeys: Set<String>, ignoreId: String? = null): Slot.Home? =
        (0 until rows).flatMap { y -> (0 until columns).map { x -> Slot.Home(slot.page, x, y) } }
            .filter { occupant(layout, it, liveKeys, ignoreId) == null }
            .minByOrNull { (it.x - slot.x) * (it.x - slot.x) + (it.y - slot.y) * (it.y - slot.y) }

    /**
     * Lines up the icons and folders of [page] in rows without gaps, in the order they are read. They
     * start on the row of the topmost one, or higher when they need the room. Widgets stay where they are.
     */
    fun tidyPage(layout: HomeLayout, page: Int, columns: Int, rows: Int, liveKeys: Set<String>): HomeLayout {
        val icons = layout.items
            .filter { !it.isWidget && it.isLive(liveKeys) && (it.slot as? Slot.Home)?.page == page }
            .sortedBy { (it.slot as Slot.Home).let { at -> at.y * columns + at.x } }
        if (icons.isEmpty()) return layout
        val ids = icons.mapTo(HashSet()) { it.id }
        val taken = layout.items.filter { it.id !in ids }.flatMapTo(HashSet()) { it.cells() }
        val free = (0 until rows).flatMap { y -> (0 until columns).map { x -> Slot.Home(page, x, y) } }.filter { it !in taken }
        val top = (icons.first().slot as Slot.Home).y
        val start = (top downTo 0).firstOrNull { row -> free.count { it.y >= row } >= icons.size } ?: return layout
        val places = icons.map { it.id }.zip(free.filter { it.y >= start }).toMap()
        if (icons.all { places[it.id] == it.slot }) return layout
        return layout.copy(items = layout.items.map { item -> places[item.id]?.let { item.moveTo(it) } ?: item })
    }

    /** Drops stale (uninstalled) app icons that cover any of [cells]. */
    private fun clearStale(items: List<HomeItem>, cells: List<Slot>, liveKeys: Set<String>): List<HomeItem> =
        items.filterNot { item -> !item.isLive(liveKeys) && item.cells().any { it in cells } }

    /**
     * Places a brand-new item (an app dragged out of the drawer or a folder, a pinned shortcut)
     * at [to].
     *
     * - On an empty spot it lands there.
     * - An app or shortcut dropped on an app makes a folder of the two (apps only);
     *   an app dropped on a folder joins it.
     * - Otherwise a home item goes to the first free spot of that page (or a later page),
     *   and a dock item is refused.
     */
    fun add(
        layout: HomeLayout,
        item: HomeItem,
        to: Slot,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
    ): HomeLayout {
        if (to is Slot.Dock && !item.fitsDock) return layout
        val placed = item.moveTo(clampToGrid(to, item, columns, rows))
        val items = clearStale(layout.items, placed.cells(), liveKeys)
        val cleaned = layout.copy(items = items)
        val target = placed.slot

        val fits = when (target) {
            is Slot.Home -> areaFree(cleaned, target, item.spanX, item.spanY, columns, rows, liveKeys)
            is Slot.Dock -> occupant(cleaned, target, liveKeys) == null
        }
        if (fits) return cleaned.copy(items = items + placed)

        val occupant = occupant(cleaned, target, liveKeys)
        if (item is HomeItem.App && occupant != null) {
            merge(cleaned, occupant, item.appKey)?.let { return it }
        }
        return when (target) {
            is Slot.Home -> {
                val free = firstFreeHomeSlot(cleaned, columns, rows, liveKeys, target.page, item.spanX, item.spanY) ?: return layout
                cleaned.copy(items = items + item.moveTo(free))
            }
            is Slot.Dock -> layout
        }
    }

    /** Puts [appKey] into [occupant]: joins a folder, or turns an app icon into a new folder. */
    private fun merge(layout: HomeLayout, occupant: HomeItem, appKey: String): HomeLayout? = when (occupant) {
        is HomeItem.Folder -> {
            if (appKey in occupant.appKeys) layout
            else replace(layout, occupant, occupant.copy(appKeys = occupant.appKeys + appKey))
        }
        is HomeItem.App -> {
            if (occupant.appKey == appKey) layout
            else replace(layout, occupant, HomeItem.Folder("", listOf(occupant.appKey, appKey), occupant.slot))
        }
        else -> null
    }

    /**
     * Moves the existing item [itemId] to [to].
     *
     * - Onto an empty spot: it moves.
     * - An app onto an app or folder: they merge (see [add]).
     * - A one-cell item onto another one-cell item: they swap.
     * - A widget onto a widget of the same size and place: they become a stack.
     * - A widget onto anything else: what is in the way moves to free spots on the same page
     *   (see [makeRoom]); if there is no room for that, nothing changes.
     */
    fun move(
        layout: HomeLayout,
        itemId: String,
        to: Slot,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
    ): HomeLayout {
        // A widget dragged out of a stack takes the whole stack with it.
        val item = layout.hostOf(itemId) ?: return layout
        if (to is Slot.Dock && !item.fitsDock) return layout
        val target = clampToGrid(to, item, columns, rows)
        if (target == item.slot || (target is Slot.Home && target.page !in 0 until LayoutCodec.MAX_PAGES)) return layout

        val items = clearStale(layout.items, item.moveTo(target).cells(), liveKeys)
        val cleaned = layout.copy(items = items)

        if (target is Slot.Home && (item.isWidget || item.spanX > 1 || item.spanY > 1)) {
            stackTarget(cleaned, itemId, target, columns, rows, liveKeys)?.let { under ->
                return stack(cleaned.copy(items = cleaned.items.filterNot { it.id == item.id }), under.id, item) ?: layout
            }
            val room = makeRoom(cleaned, item.id, target, item.spanX, item.spanY, columns, rows, liveKeys) ?: return layout
            return replace(room, item, item.moveTo(target))
        }

        val occupant = occupant(cleaned, target, liveKeys, ignoreId = item.id)
            ?: return replace(cleaned, item, item.moveTo(target))

        if (item is HomeItem.App && (occupant is HomeItem.App || occupant is HomeItem.Folder)) {
            val without = cleaned.copy(items = cleaned.items.filterNot { it.id == item.id })
            return merge(without, occupant, item.appKey) ?: layout
        }
        // Swap two one-cell items.
        if (occupant.spanX == 1 && occupant.spanY == 1 && (item.slot !is Slot.Dock || occupant.fitsDock)) {
            val from = item.slot
            return cleaned.copy(items = cleaned.items.map {
                when (it.id) {
                    item.id -> it.moveTo(target)
                    occupant.id -> it.moveTo(from)
                    else -> it
                }
            })
        }
        return layout
    }

    /**
     * The widget or stack that [itemId] would join if it were dropped at [to]: one of the same size
     * and place, or a bigger one that it would lie on entirely.
     */
    fun stackTarget(layout: HomeLayout, itemId: String, to: Slot, columns: Int, rows: Int, liveKeys: Set<String>): HomeItem? {
        val item = layout.hostOf(itemId)?.takeIf { it.isWidget } ?: return null
        val target = clampToGrid(to, item, columns, rows)
        return occupant(layout, target, liveKeys, ignoreId = item.id)?.takeIf {
            val host = it.slot as? Slot.Home
            it.isWidget && host != null && target is Slot.Home && host.page == target.page &&
                target.x >= host.x && target.x + item.spanX <= host.x + it.spanX &&
                target.y >= host.y && target.y + item.spanY <= host.y + it.spanY
        }
    }

    /**
     * Clears the [spanX] × [spanY] block at [slot] for item [forId]: everything else in it moves
     * to the nearest free spot of its size on the same page, biggest first. Items never leave
     * the page, so nothing seems to vanish. Null when they can't all fit.
     */
    fun makeRoom(
        layout: HomeLayout,
        forId: String,
        slot: Slot.Home,
        spanX: Int,
        spanY: Int,
        columns: Int,
        rows: Int,
        liveKeys: Set<String>,
    ): HomeLayout? {
        if (slot.x < 0 || slot.y < 0 || slot.x + spanX > columns || slot.y + spanY > rows) return null
        val block = buildSet { for (dy in 0 until spanY) for (dx in 0 until spanX) add(Slot.Home(slot.page, slot.x + dx, slot.y + dy)) }
        val inWay = layout.items.filter { it.id != forId && it.isLive(liveKeys) && it.cells().any { c -> c in block } }
        if (inWay.isEmpty()) return layout
        val moving = inWay.mapTo(HashSet()) { it.id }
        val taken = HashSet<Slot>(block)
        layout.items.forEach { if (it.id != forId && it.id !in moving && it.isLive(liveKeys)) taken.addAll(it.cells()) }
        val moved = HashMap<String, HomeItem>()
        for (item in inWay.sortedByDescending { it.spanX * it.spanY }) {
            val from = item.slot as Slot.Home
            val spot = (0..rows - item.spanY).flatMap { y -> (0..columns - item.spanX).map { x -> Slot.Home(slot.page, x, y) } }
                .filter { s -> item.moveTo(s).cells().none { it in taken } }
                .minByOrNull { s -> kotlin.math.abs(s.x - from.x) + kotlin.math.abs(s.y - from.y) }
                ?: return null
            val placed = item.moveTo(spot)
            moved[item.id] = placed
            taken.addAll(placed.cells())
        }
        val items = layout.items.map { moved[it.id] ?: it }
        return layout.copy(items = clearStale(items, moved.values.flatMap { it.cells() }, liveKeys))
    }

    /**
     * Puts [added] (a widget or a stack) into the widget or stack [ontoId], which keeps its place
     * and size. Null when [ontoId] isn't a widget or the stack would hold more than [HomeItem.Stack.MAX].
     */
    fun stack(layout: HomeLayout, ontoId: String, added: HomeItem): HomeLayout? {
        val onto = layout.hostOf(ontoId) ?: return null
        if (!onto.isWidget || !added.isWidget) return null
        fun widgetsOf(item: HomeItem) = if (item is HomeItem.Stack) item.widgets else listOf(item)
        // The newcomer goes on top (first), so it is the one showing after the drop.
        val all = (widgetsOf(added) + widgetsOf(onto)).map { it.asWidgetAt(onto.slot, onto.spanX, onto.spanY) }
        if (all.size > HomeItem.Stack.MAX) return null
        val stack = if (onto is HomeItem.Stack) onto.copy(widgets = all)
        else HomeItem.Stack(all, onto.slot, onto.spanX, onto.spanY, rotates = (added as? HomeItem.Stack)?.rotates == true)
        return replace(layout, onto, stack)
    }

    /** Takes one widget out of its stack for good; a stack left with one widget becomes that widget. */
    fun takeFromStack(layout: HomeLayout, widgetId: String): HomeLayout {
        val stack = layout.hostOf(widgetId) as? HomeItem.Stack ?: return layout
        val left = stack.widgets.filterNot { it.id == widgetId }
        return when {
            left.size == stack.widgets.size -> layout
            left.isEmpty() -> remove(layout, stack)
            left.size == 1 -> replace(layout, stack, left.single())
            else -> replace(layout, stack, stack.copy(widgets = left))
        }
    }

    /** Takes one widget out of its stack and gives it its own spot, from the stack's page on. */
    fun unstack(layout: HomeLayout, widgetId: String, columns: Int, rows: Int, liveKeys: Set<String>): HomeLayout {
        val stack = layout.hostOf(widgetId) as? HomeItem.Stack ?: return layout
        val widget = stack.widgets.firstOrNull { it.id == widgetId } ?: return layout
        val without = takeFromStack(layout, widgetId)
        val page = (stack.slot as? Slot.Home)?.page ?: 0
        val slot = firstFreeHomeSlot(without, columns, rows, liveKeys, page, widget.spanX, widget.spanY) ?: return layout
        return without.copy(items = without.items + widget.moveTo(slot))
    }

    /** Keeps a multi-cell item inside the grid by pulling its top-left cell in. */
    fun clampToGrid(to: Slot, item: HomeItem, columns: Int, rows: Int): Slot = when (to) {
        is Slot.Dock -> to
        is Slot.Home -> Slot.Home(
            to.page,
            to.x.coerceAtMost(columns - item.spanX).coerceAtLeast(0),
            to.y.coerceAtMost(rows - item.spanY).coerceAtLeast(0),
        )
    }

    fun replace(layout: HomeLayout, old: HomeItem, new: HomeItem): HomeLayout =
        layout.copy(items = layout.items.map { if (it.id == old.id) new else it })

    fun remove(layout: HomeLayout, item: HomeItem): HomeLayout =
        layout.copy(items = layout.items.filterNot { it.id == item.id })

    /**
     * Puts a just-removed [item] back (Undo). It returns to its own cells if they are still
     * free, otherwise to the first free block of its size from its page on.
     */
    fun restore(layout: HomeLayout, item: HomeItem, columns: Int, rows: Int, liveKeys: Set<String>): HomeLayout {
        if (layout.byId(item.id) != null) return layout
        // Built-in widgets with spanX 0 take the grid's full width.
        val sx = if (item.spanX == 0) columns else item.spanX
        val free = when (val s = item.slot) {
            is Slot.Home -> areaFree(layout, s, sx, item.spanY, columns, rows, liveKeys)
            is Slot.Dock -> isFree(layout, s, liveKeys)
        }
        val slot = if (free) item.slot
        else firstFreeHomeSlot(layout, columns, rows, liveKeys, (item.slot as? Slot.Home)?.page ?: 0, sx, item.spanY) ?: return layout
        return layout.copy(items = layout.items + item.moveTo(slot))
    }

    /**
     * Swaps home pages [a] and [b]: everything on one moves to the other, keeping its cell.
     * The dock is untouched.
     */
    fun swapPages(layout: HomeLayout, a: Int, b: Int): HomeLayout {
        if (a == b || a < 0 || b < 0) return layout
        return layout.copy(items = layout.items.map { item ->
            val s = item.slot
            when {
                s !is Slot.Home -> item
                s.page == a -> item.moveTo(s.copy(page = b))
                s.page == b -> item.moveTo(s.copy(page = a))
                else -> item
            }
        })
    }

    /** Removes everything from the home screen and dock. */
    fun clear(layout: HomeLayout): HomeLayout = layout.copy(items = emptyList(), pages = 1)

    /**
     * Takes [appKey] out of folder [folderId]. A folder left with one app becomes that app's icon;
     * an empty folder disappears.
     */
    fun removeFromFolder(layout: HomeLayout, folderId: String, appKey: String): HomeLayout {
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return layout
        return tidyFolder(layout, folder, folder.appKeys - appKey)
    }

    /** Adds [appKey] at the end of a folder, unless it is already in it. */
    fun addToFolder(layout: HomeLayout, folderId: String, appKey: String): HomeLayout {
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return layout
        return merge(layout, folder, appKey) ?: layout
    }

    /** Moves [appKey] in its folder to the place of [toKey]; the apps between them shift over. */
    fun moveInFolder(layout: HomeLayout, folderId: String, appKey: String, toKey: String): HomeLayout {
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return layout
        val from = folder.appKeys.indexOf(appKey)
        val to = folder.appKeys.indexOf(toKey)
        if (from < 0 || to < 0 || from == to) return layout
        return replace(layout, folder, folder.copy(appKeys = folder.appKeys.toMutableList().apply { add(to, removeAt(from)) }))
    }

    private fun tidyFolder(layout: HomeLayout, folder: HomeItem.Folder, apps: List<String>): HomeLayout = when {
        // A sorting folder stays one: it fills up again.
        folder.auto >= 0 -> replace(layout, folder, folder.copy(appKeys = apps))
        else -> tidyPlainFolder(layout, folder, apps)
    }

    private fun tidyPlainFolder(layout: HomeLayout, folder: HomeItem.Folder, apps: List<String>): HomeLayout = when (apps.size) {
        0 -> remove(layout, folder)
        1 -> replace(layout, folder, HomeItem.App(apps.single(), folder.slot, folder.id))
        else -> replace(layout, folder, folder.copy(appKeys = apps))
    }

    fun renameFolder(layout: HomeLayout, folderId: String, name: String): HomeLayout {
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return layout
        return replace(layout, folder, folder.copy(name = name.trim()))
    }

    /** Whether a swipe up on the folder opens its first app. */
    fun setFolderSwipe(layout: HomeLayout, folderId: String, opens: Boolean): HomeLayout {
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return layout
        return replace(layout, folder, folder.copy(swipeOpens = opens))
    }

    /**
     * Makes a folder on a home page 2 × 2 or one cell again. What is in the way of the big one moves
     * over; the layout comes back unchanged when there is no room.
     */
    fun setFolderBig(layout: HomeLayout, folderId: String, big: Boolean, columns: Int, rows: Int, liveKeys: Set<String>): HomeLayout {
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return layout
        val slot = folder.slot as? Slot.Home ?: return layout
        if (!big) return replace(layout, folder, folder.copy(big = false))
        val start = Slot.Home(slot.page, slot.x.coerceAtMost(columns - 2), slot.y.coerceAtMost(rows - 2))
        val room = makeRoom(layout, folder.id, start, 2, 2, columns, rows, liveKeys) ?: return layout
        return replace(room, folder, folder.copy(slot = start, big = true))
    }

    /** Changes a widget's size, if the bigger block is free. Returns the layout unchanged otherwise. */
    fun resize(layout: HomeLayout, itemId: String, spanX: Int, spanY: Int, columns: Int, rows: Int, liveKeys: Set<String>): HomeLayout {
        val item = layout.byId(itemId) ?: return layout
        val slot = item.slot as? Slot.Home ?: return layout
        val sx = spanX.coerceIn(1, columns)
        val sy = spanY.coerceIn(1, rows)
        val start = Slot.Home(slot.page, slot.x.coerceAtMost(columns - sx), slot.y.coerceAtMost(rows - sy))
        if (!areaFree(layout, start, sx, sy, columns, rows, liveKeys, ignoreId = item.id)) return layout
        if (!item.isWidget) return layout
        return replace(layout, item, item.asWidgetAt(start, sx, sy))
    }

    /**
     * Moves and resizes a widget in one go (dragging its left or top handle shifts its corner).
     * Icons and widgets in the way move over (see [makeRoom]). Returns the layout unchanged
     * when the block leaves the grid or they have nowhere to go.
     */
    fun resizeTo(layout: HomeLayout, itemId: String, x: Int, y: Int, spanX: Int, spanY: Int, columns: Int, rows: Int, liveKeys: Set<String>): HomeLayout {
        val item = layout.byId(itemId) ?: return layout
        val slot = item.slot as? Slot.Home ?: return layout
        if (spanX < 1 || spanY < 1 || !item.isWidget) return layout
        val start = Slot.Home(slot.page, x, y)
        val room = makeRoom(layout, item.id, start, spanX, spanY, columns, rows, liveKeys) ?: return layout
        return replace(room, item, item.asWidgetAt(start, spanX, spanY))
    }

    /** Drops every icon of an uninstalled package (keys look like "pkg/cls#serial"), also inside folders. */
    fun removePackage(layout: HomeLayout, packageName: String, userSerial: Long): HomeLayout {
        fun matches(key: String) = key.startsWith("$packageName/") && key.endsWith("#$userSerial")
        var result = layout.copy(items = layout.items.filterNot {
            (it is HomeItem.App && matches(it.appKey)) ||
                (it is HomeItem.Shortcut && it.packageName == packageName && it.userSerial == userSerial)
        })
        result.items.filterIsInstance<HomeItem.Folder>().forEach { folder ->
            if (folder.appKeys.any(::matches)) result = tidyFolder(result, folder, folder.appKeys.filterNot(::matches))
        }
        return result
    }

    /**
     * Keeps every item visible after the grid or dock shrinks: items that fall outside the
     * new bounds move to the first free cells from their own page on, and widgets wider or
     * taller than the grid are shrunk to fit.
     */
    fun fitToGrid(layout: HomeLayout, columns: Int, rows: Int, dockSlots: Int, liveKeys: Set<String>): HomeLayout {
        fun shrink(item: HomeItem): HomeItem =
            if (item.isWidget) item.asWidgetAt(item.slot, item.spanX.coerceAtMost(columns), item.spanY.coerceAtMost(rows)) else item
        fun fits(item: HomeItem) = when (val s = item.slot) {
            is Slot.Home -> s.x + item.spanX <= columns && s.y + item.spanY <= rows
            is Slot.Dock -> s.index % SECOND_DOCK < dockSlots
        }
        val (inside, outside) = layout.items.map(::shrink).partition(::fits)
        if (outside.isEmpty() && inside == layout.items) return layout
        var result = layout.copy(items = inside)
        outside.filter { it.isLive(liveKeys) }.forEach { item ->
            val slot = firstFreeHomeSlot(result, columns, rows, liveKeys, (item.slot as? Slot.Home)?.page ?: 0, item.spanX, item.spanY) ?: return layout
            result = result.copy(items = result.items + item.moveTo(slot))
        }
        return result
    }

    /** Adds an empty page after the last one; it stays until removed, even across restarts. */
    fun addPage(layout: HomeLayout): HomeLayout =
        layout.copy(pages = (layout.usedPageCount + 1).coerceAtMost(LayoutCodec.MAX_PAGES))

    /** Deletes an empty home page: every later page moves one to the left. A page with items stays. */
    fun removePage(layout: HomeLayout, page: Int): HomeLayout {
        if (page < 0 || page >= layout.usedPageCount) return layout
        if (layout.items.any { (it.slot as? Slot.Home)?.page == page }) return layout
        val count = layout.usedPageCount
        return layout.copy(
            items = layout.items.map { item ->
                val s = item.slot
                if (s is Slot.Home && s.page > page) item.moveTo(s.copy(page = s.page - 1)) else item
            },
            pages = (count - 1).coerceAtLeast(1),
        )
    }
}
