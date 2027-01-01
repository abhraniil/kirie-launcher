package dev.kirie.launcher.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Where an item sits: a cell on a home page (its top-left cell for widgets), or a slot in the dock. */
sealed interface Slot {
    data class Home(val page: Int, val x: Int, val y: Int) : Slot
    data class Dock(val index: Int) : Slot
}

/**
 * The built-in widgets Kirie draws itself, with the size each one gets when added
 * ([spanX] 0 means the full width of the grid).
 */
enum class KirieWidget(val spanX: Int, val spanY: Int) {
    CLOCK(0, 2),
    ANALOG_CLOCK(2, 2),
    CALENDAR(2, 2),
    BATTERY(2, 1),
    // Modern glass widgets.
    SECONDS_CLOCK(0, 2),
    SWEEP_CLOCK(2, 2),
    MONTH(4, 3),
    BATTERY_RING(2, 2),
    PROGRESS(4, 2),
    NEXT_ALARM(2, 1),
    TORCH(1, 1),
    NOTE(2, 2),
    // Pixel-style date and next event, straight on the wallpaper.
    GLANCE(0, 1),
    // Weather from MET Norway: now, and now plus the next days.
    WEATHER(2, 2),
    FORECAST(4, 2),
    // What's playing, with its cover and buttons (reads media sessions through notification access).
    NOW_PLAYING(0, 1),
    // Today's time in apps (needs Usage access).
    SCREEN_TIME(2, 2),
    // The time in a few other cities.
    WORLD_CLOCK(4, 1),
    // Lists and counters the person keeps on the home screen (see WidgetStore).
    TODO(2, 2),
    HABIT(2, 2),
    COUNTDOWN(2, 2),
    PEOPLE(4, 1),
    PHOTO(2, 2),
    // The year as dots, the sun's path today, and a row of timers.
    YEAR(4, 2),
    SUN(2, 2),
    TIMER(4, 1),
    // Clocks straight on the wallpaper.
    STACKED_CLOCK(2, 2),
    WORD_CLOCK(4, 2),
    // The apps for this time of day, the coming events, Android's own switches and a tally.
    SUGGESTED(4, 1),
    AGENDA(4, 2),
    CONTROLS(4, 1),
    COUNTER(2, 2),
    // Loud clocks with the date, straight on the wallpaper.
    STICKER_CLOCK(4, 2),
    FLIP_CLOCK(4, 2),
    DOT_CLOCK(4, 2),
    TAPE_CLOCK(4, 2),
    ORBIT_CLOCK(2, 2),
    POSTER_CLOCK(2, 3),
    // Kirie Ultimate: notifications to answer, and headlines from feeds of your own.
    NOTIFICATIONS(4, 3),
    NEWS(4, 3),
    // More clocks, calendar views, age, battery, Wi-Fi and Bluetooth, and phone status.
    CARD_CLOCK(0, 2),
    TILE_CLOCK(0, 1),
    PIXEL_CLOCK(0, 2),
    DATE_LINE(0, 1),
    MONTH_WORD(0, 2),
    WEEK(4, 1),
    AGE(2, 1),
    BATTERY_BAR(4, 1),
    TILES(4, 1),
    PHONE_STATUS(4, 1),
}

/** Offered and drawn only once Kirie Ultimate is bought. */
val KirieWidget.isUltimate: Boolean get() = this == KirieWidget.NOTIFICATIONS || this == KirieWidget.NEWS

/** The colour of a widget's card: the wallpaper's, or a plain one chosen in its long-press menu. */
enum class WidgetTone { AUTO, WHITE, BLACK, CLEAR }

/** Kinds without a card of their own colour, so there is nothing to choose. */
private val Uncoloured = setOf(
    KirieWidget.CLOCK, KirieWidget.GLANCE, KirieWidget.STACKED_CLOCK, KirieWidget.WORD_CLOCK,
    KirieWidget.STICKER_CLOCK, KirieWidget.FLIP_CLOCK, KirieWidget.DOT_CLOCK, KirieWidget.TAPE_CLOCK, KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK,
    KirieWidget.NOW_PLAYING, KirieWidget.PHOTO,
    KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
)

val KirieWidget.takesTone: Boolean get() = this !in Uncoloured

/**
 * Something placed on the home screen or dock. Every item has a stable [id], so it can be
 * found again after it moves. Apps, folders and shortcuts take one cell; widgets take
 * [spanX] × [spanY] cells starting at their slot.
 */
@Immutable
sealed interface HomeItem {
    val id: String
    val slot: Slot
    val spanX: Int get() = 1
    val spanY: Int get() = 1
    /** How far off the middle of its cell it sits, as parts of the cell (Ultimate's "place anywhere"). */
    val dx: Float get() = 0f
    val dy: Float get() = 0f

    fun moveTo(slot: Slot): HomeItem

    /** An app icon, pointing at an app by [AppInfo.key]. */
    @Immutable
    data class App(
        val appKey: String,
        override val slot: Slot,
        override val id: String = newId(),
        override val dx: Float = 0f,
        override val dy: Float = 0f,
    ) : HomeItem {
        override fun moveTo(slot: Slot) = copy(slot = slot)
    }

    /** A folder of apps. An empty [name] shows as "Folder". */
    @Immutable
    data class Folder(
        val name: String,
        val appKeys: List<String>,
        override val slot: Slot,
        override val id: String = newId(),
        /** A swipe up on the folder opens its first app; a tap still opens the folder. */
        val swipeOpens: Boolean = false,
        override val dx: Float = 0f,
        override val dy: Float = 0f,
        /** Takes 2 × 2 cells and opens apps straight from there (Ultimate). */
        val big: Boolean = false,
        /** The kind of app it fills itself with (Ultimate, see [SortingFolders]), or -1. */
        val auto: Int = -1,
        /**
         * Every app a sorting folder has taken in by itself. One the person then takes out isn't put back,
         * as sorting only adds apps it hasn't seen yet.
         */
        val seen: List<String> = emptyList(),
    ) : HomeItem {
        override val spanX: Int get() = if (big) 2 else 1
        override val spanY: Int get() = if (big) 2 else 1

        override fun moveTo(slot: Slot) = copy(slot = slot)
    }

    /**
     * An Android app widget hosted by Kirie. [provider] is the flattened ComponentName.
     *
     * A widget brought in by a restore or an import has no widget id yet ([isPending]): Android
     * only binds a widget with the person's OK, so it shows as a "tap to add" placeholder that
     * keeps its place and size until then.
     */
    @Immutable
    data class Widget(
        val appWidgetId: Int,
        val provider: String,
        override val slot: Slot,
        override val spanX: Int,
        override val spanY: Int,
        override val id: String = newId(),
    ) : HomeItem {
        val isPending: Boolean get() = appWidgetId < 0

        override fun moveTo(slot: Slot) = copy(slot = slot)

        companion object {
            /** The widget id of a placeholder that hasn't been bound yet. */
            const val PENDING = -1
        }
    }

    /** One of Kirie's own widgets (see [KirieWidget]). */
    @Immutable
    data class Builtin(
        val kind: KirieWidget,
        override val slot: Slot,
        override val spanX: Int,
        override val spanY: Int,
        override val id: String = newId(),
        val tone: WidgetTone = WidgetTone.AUTO,
    ) : HomeItem {
        override fun moveTo(slot: Slot) = copy(slot = slot)
    }

    /**
     * Several widgets sharing one spot: swipe up or down on it to flip through them. [widgets]
     * are [Widget]s and [Builtin]s and always carry the stack's own place and size, so each one
     * can be drawn (and dragged) as if it sat there by itself. A stack holds at least two: one
     * left alone turns back into a plain widget (see [LayoutOps.takeFromStack]).
     */
    @Immutable
    data class Stack(
        val widgets: List<HomeItem>,
        override val slot: Slot,
        override val spanX: Int,
        override val spanY: Int,
        /** Turns to the next widget by itself every so often. */
        val rotates: Boolean = false,
        override val id: String = newId(),
    ) : HomeItem {
        override fun moveTo(slot: Slot) = place(slot, spanX, spanY)

        fun place(slot: Slot, spanX: Int, spanY: Int) =
            copy(widgets = widgets.map { it.asWidgetAt(slot, spanX, spanY) }, slot = slot, spanX = spanX, spanY = spanY)

        companion object {
            /** More than this is a chore to swipe through. */
            const val MAX = 8
        }
    }

    /** A pinned app shortcut (for example "New message to Ana"). */
    @Immutable
    data class Shortcut(
        val packageName: String,
        val shortcutId: String,
        val userSerial: Long,
        val label: String,
        override val slot: Slot,
        override val id: String = newId(),
        override val dx: Float = 0f,
        override val dy: Float = 0f,
    ) : HomeItem {
        override fun moveTo(slot: Slot) = copy(slot = slot)
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString().take(12)
    }
}

/** True for app widgets, Kirie's own widgets and stacks of them: anything that can be resized. */
val HomeItem.isWidget: Boolean get() = this is HomeItem.Widget || this is HomeItem.Builtin || this is HomeItem.Stack

/** This widget (or stack) at another place and size; anything else is only moved. */
fun HomeItem.asWidgetAt(slot: Slot, spanX: Int, spanY: Int): HomeItem = when (this) {
    is HomeItem.Widget -> copy(slot = slot, spanX = spanX, spanY = spanY)
    is HomeItem.Builtin -> copy(slot = slot, spanX = spanX, spanY = spanY)
    is HomeItem.Stack -> place(slot, spanX, spanY)
    else -> moveTo(slot)
}

/** This icon or folder [dx] and [dy] off the middle of its cell; widgets always fill theirs. */
fun HomeItem.nudged(dx: Float, dy: Float): HomeItem {
    val x = dx.coerceIn(-0.5f, 0.5f)
    val y = dy.coerceIn(-0.5f, 0.5f)
    return when (this) {
        is HomeItem.App -> copy(dx = x, dy = y)
        is HomeItem.Folder -> copy(dx = x, dy = y)
        is HomeItem.Shortcut -> copy(dx = x, dy = y)
        else -> this
    }
}

/** True for items that may sit in the dock (one-cell items). */
/** The dock's second row (Ultimate) has its places from here on, so that neither row moves the other. */
const val SECOND_DOCK = 100

val HomeItem.fitsDock: Boolean get() = spanX == 1 && spanY == 1 && !isWidget

/** Every home cell an item covers. Dock items cover only their slot. */
fun HomeItem.cells(): List<Slot> = when (val s = slot) {
    is Slot.Dock -> listOf(s)
    is Slot.Home -> buildList {
        for (dy in 0 until spanY) for (dx in 0 until spanX) add(Slot.Home(s.page, s.x + dx, s.y + dy))
    }
}

@Immutable
data class HomeLayout(
    val items: List<HomeItem> = emptyList(),
    /** False until the first-run defaults (dock apps) have been written. */
    val initialized: Boolean = false,
    /**
     * Home pages the person has made, even if some are still empty ("Add page" in edit mode).
     * Items may sit on later pages too; [usedPageCount] counts both.
     */
    val pages: Int = 1,
) {
    val homeItems: List<HomeItem> get() = items.filter { it.slot is Slot.Home }
    val dockItems: List<HomeItem> get() = items.filter { it.slot is Slot.Dock }

    fun byId(id: String): HomeItem? = items.firstOrNull { it.id == id }

    /** Whether another tile than [removed] still opens the same pinned shortcut. */
    fun stillHasShortcut(removed: HomeItem.Shortcut): Boolean = items.any {
        it is HomeItem.Shortcut && it.id != removed.id && it.packageName == removed.packageName &&
            it.shortcutId == removed.shortcutId && it.userSerial == removed.userSerial
    }

    /** The placed item with this id, or the stack holding the widget with this id. */
    fun hostOf(id: String): HomeItem? = byId(id)
        ?: items.firstOrNull { item -> item is HomeItem.Stack && item.widgets.any { it.id == id } }

    /** Every Android widget on the home screen, also those inside stacks. */
    val appWidgets: List<HomeItem.Widget>
        get() = items.flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }.filterIsInstance<HomeItem.Widget>()

    /** Changes Android widgets wherever they sit, also inside stacks. */
    fun mapAppWidgets(transform: (HomeItem.Widget) -> HomeItem.Widget): HomeLayout = copy(
        items = items.map { item ->
            when (item) {
                is HomeItem.Widget -> transform(item)
                is HomeItem.Stack -> item.copy(widgets = item.widgets.map { if (it is HomeItem.Widget) transform(it) else it })
                else -> item
            }
        },
    )

    /** Changes one of Kirie's own widgets, also inside a stack. */
    fun mapBuiltin(id: String, transform: (HomeItem.Builtin) -> HomeItem.Builtin): HomeLayout {
        fun change(item: HomeItem) = if (item is HomeItem.Builtin && item.id == id) transform(item) else item
        return copy(items = items.map { if (it is HomeItem.Stack) it.copy(widgets = it.widgets.map(::change)) else change(it) })
    }

    /**
     * Number of home pages: up to the last page that holds an item, counting empty pages in
     * between, and at least the [pages] the person added.
     */
    val usedPageCount: Int
        get() = maxOf(pages, (homeItems.maxOfOrNull { (it.slot as Slot.Home).page } ?: 0) + 1)
}

/** JSON form of [HomeLayout]; also used by backup and restore. */
object LayoutCodec {
    /** More pages than anyone needs; guards against a corrupt or hand-edited backup. */
    const val MAX_PAGES = 50

    fun encode(layout: HomeLayout): String = toJson(layout).toString()

    fun toJson(layout: HomeLayout): JSONObject {
        val items = JSONArray()
        layout.items.forEach { items.put(itemToJson(it)) }
        return JSONObject()
            .put("version", 2)
            .put("initialized", layout.initialized)
            .put("pages", layout.pages)
            .put("items", items)
    }

    private fun itemToJson(item: HomeItem): JSONObject {
        val o = JSONObject().put("id", item.id)
        when (item) {
            is HomeItem.App -> o.put("t", "app").put("app", item.appKey)
            is HomeItem.Folder -> o.put("t", "folder").put("name", item.name).put("apps", JSONArray(item.appKeys))
                .put("swipe", item.swipeOpens).put("big", item.big).put("auto", item.auto)
                .apply { if (item.seen.isNotEmpty()) put("seen", JSONArray(item.seen)) }
            is HomeItem.Widget -> o.put("t", "widget").put("wid", item.appWidgetId).put("provider", item.provider)
                .put("sx", item.spanX).put("sy", item.spanY)
            is HomeItem.Builtin -> o.put("t", "builtin").put("kind", item.kind.name).put("sx", item.spanX).put("sy", item.spanY)
                .put("tone", item.tone.name)
            is HomeItem.Stack -> o.put("t", "stack").put("sx", item.spanX).put("sy", item.spanY).put("rotates", item.rotates)
                .put("widgets", JSONArray().apply { item.widgets.forEach { put(itemToJson(it)) } })
            is HomeItem.Shortcut -> o.put("t", "shortcut").put("pkg", item.packageName).put("sid", item.shortcutId)
                .put("user", item.userSerial).put("label", item.label)
        }
        if (item.dx != 0f) o.put("dx", item.dx.toDouble())
        if (item.dy != 0f) o.put("dy", item.dy.toDouble())
        when (val s = item.slot) {
            is Slot.Home -> o.put("c", "home").put("p", s.page).put("x", s.x).put("y", s.y)
            is Slot.Dock -> o.put("c", "dock").put("i", s.index)
        }
        return o
    }

    fun decode(json: String?): HomeLayout {
        if (json.isNullOrBlank()) return HomeLayout()
        return try {
            fromJson(JSONObject(json))
        } catch (e: Exception) {
            HomeLayout()
        }
    }

    fun fromJson(root: JSONObject): HomeLayout {
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { i ->
            try {
                itemFrom(arr.getJSONObject(i))
            } catch (e: Exception) {
                null
            }
        }
        return HomeLayout(
            items = items,
            initialized = root.optBoolean("initialized", false),
            pages = root.optInt("pages", 1).coerceIn(1, MAX_PAGES),
        )
    }

    /** Backup input is strict. The on-device decoder remains tolerant of older stored layouts. */
    fun fromBackup(root: JSONObject): HomeLayout {
        require(root.optInt("version", 1) in 1..2)
        val pages = if (root.has("pages")) root.getInt("pages") else 1
        require(pages in 1..MAX_PAGES)
        val entries = root.getJSONArray("items")
        val columns = LauncherSettings.COLUMNS_RANGE.last
        val rows = LauncherSettings.ROWS_RANGE.last
        val dock = LauncherSettings.DOCK_RANGE.last
        require(entries.length() <= MAX_PAGES * columns * rows + 2 * dock)
        val ids = HashSet<String>()
        val used = HashSet<Slot>()
        /** Checks [item]; false when it sits on a cell an earlier item already took. */
        fun validate(item: HomeItem, inStack: Boolean = false): Boolean {
            require(item.id.isNotBlank() && item.id.length <= 128 && ids.add(item.id))
            require(item.dx.isFinite() && item.dy.isFinite())
            require(item.spanX in 1..columns && item.spanY in 1..rows)
            when (val slot = item.slot) {
                is Slot.Home -> require(slot.page in 0 until MAX_PAGES &&
                    slot.x in 0..(columns - item.spanX) && slot.y in 0..(rows - item.spanY))
                is Slot.Dock -> require(item.fitsDock && (slot.index in 0 until dock ||
                    slot.index in SECOND_DOCK until SECOND_DOCK + dock))
            }
            if (item is HomeItem.Stack) item.widgets.forEach { validate(it, inStack = true) }
            if (inStack) return true
            // An icon of an app that was disabled or removed while Kirie wasn't running stays in the layout
            // unseen, and a later icon can be put on its cell. Such a file restores without the later one,
            // rather than not at all.
            val cells = item.cells()
            if (cells.any { it in used }) return false
            used += cells
            return true
        }
        // A newer Kirie can have widgets this one lacks. Those are left out; the rest still restores.
        fun isUnknownWidget(o: JSONObject) =
            o.optString("t") == "builtin" && KirieWidget.entries.none { it.name == o.optString("kind") }
        val items = (0 until entries.length()).mapNotNull { index ->
            val entry = entries.getJSONObject(index)
            if (isUnknownWidget(entry)) return@mapNotNull null
            if (entry.optString("t") == "stack") {
                val children = entry.getJSONArray("widgets")
                require(children.length() in 2..HomeItem.Stack.MAX)
                val known = (0 until children.length()).map { children.getJSONObject(it) }.filterNot(::isUnknownWidget)
                if (known.isEmpty()) return@mapNotNull null
                for (child in known) {
                    require(child.optString("t") in setOf("widget", "builtin"))
                    val decodedChild = requireNotNull(itemFrom(child))
                    require(decodedChild.spanX in 1..columns && decodedChild.spanY in 1..rows)
                }
            }
            requireNotNull(itemFrom(entry)).takeIf { validate(it) }
        }
        return HomeLayout(items, root.optBoolean("initialized", false), pages)
    }

    private fun itemFrom(o: JSONObject): HomeItem? {
        val slot = when (o.optString("c")) {
            "home" -> Slot.Home(o.getInt("p"), o.getInt("x"), o.getInt("y"))
            "dock" -> Slot.Dock(o.getInt("i"))
            else -> return null
        }
        val id = o.optString("id").ifBlank { HomeItem.newId() }
        val item = when (o.optString("t", "app")) {
            "app" -> HomeItem.App(o.getString("app"), slot, id)
            "folder" -> {
                val apps = o.optJSONArray("apps") ?: JSONArray()
                HomeItem.Folder(o.optString("name"), (0 until apps.length()).map { apps.getString(it) }, slot, id, o.optBoolean("swipe", false), big = o.optBoolean("big", false), auto = o.optInt("auto", -1),
                    seen = o.optJSONArray("seen")?.let { seen -> (0 until seen.length()).map { seen.getString(it) } }.orEmpty())
            }
            "widget" -> HomeItem.Widget(o.getInt("wid"), o.getString("provider"), slot, o.optInt("sx", 2), o.optInt("sy", 2), id)
            "builtin" -> {
                val kind = KirieWidget.entries.firstOrNull { it.name == o.optString("kind") } ?: return null
                val tone = WidgetTone.entries.firstOrNull { it.name == o.optString("tone") } ?: WidgetTone.AUTO
                HomeItem.Builtin(kind, slot, o.optInt("sx", 4), o.optInt("sy", 2), id, tone)
            }
            "stack" -> {
                val sx = o.optInt("sx", 2)
                val sy = o.optInt("sy", 2)
                val arr = o.optJSONArray("widgets") ?: JSONArray()
                val widgets = (0 until arr.length()).mapNotNull { i ->
                    // One widget this version can't read must not lose the whole stack.
                    runCatching { itemFrom(arr.getJSONObject(i)) }.getOrNull()
                        ?.takeIf { it is HomeItem.Widget || it is HomeItem.Builtin }
                        ?.asWidgetAt(slot, sx, sy)
                }
                when (widgets.size) {
                    0 -> null
                    1 -> widgets.single()
                    else -> HomeItem.Stack(widgets, slot, sx, sy, o.optBoolean("rotates", false), id)
                }
            }
            "shortcut" -> HomeItem.Shortcut(o.getString("pkg"), o.getString("sid"), o.getLong("user"), o.optString("label"), slot, id)
            else -> null
        }
        val dx = o.optDouble("dx", 0.0).toFloat()
        val dy = o.optDouble("dy", 0.0).toFloat()
        return if (dx == 0f && dy == 0f) item else item?.nudged(dx, dy)
    }
}
