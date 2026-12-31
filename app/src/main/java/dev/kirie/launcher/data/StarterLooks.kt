package dev.kirie.launcher.data

import android.content.pm.ApplicationInfo
import dev.kirie.launcher.wallpaper.ThemeWallpaper

/** Which of the person's apps an app card or a row of a look takes. What is left is filled with the most used. */
enum class AppGroupKind(val title: String, val packages: List<String>, val categories: Set<Int> = emptySet()) {
    SOCIAL(
        "Social",
        listOf(
            "com.whatsapp", "com.instagram.android", "org.telegram.messenger", "com.facebook.katana", "com.facebook.orca",
            "com.snapchat.android", "com.twitter.android", "com.reddit.frontpage", "com.discord", "com.linkedin.android",
        ),
        setOf(ApplicationInfo.CATEGORY_SOCIAL),
    ),
    TOOLS(
        "Tools",
        listOf(
            "com.google.android.dialer", "com.android.dialer", "com.google.android.apps.messaging", "com.android.mms",
            "com.google.android.GoogleCamera", "com.android.camera", "com.google.android.calculator", "com.miui.calculator",
            "com.google.android.deskclock", "com.android.deskclock", "com.google.android.apps.nbu.files", "com.android.settings",
            "com.google.android.contacts", "com.android.chrome", "com.google.android.apps.maps",
        ),
    ),
    MEDIA(
        "Media",
        listOf(
            "com.google.android.youtube", "com.spotify.music", "com.google.android.apps.youtube.music", "com.netflix.mediaclient",
            "com.google.android.apps.photos", "com.amazon.avod.thirdpartyclient", "in.startv.hotstar", "com.miui.gallery",
        ),
        setOf(ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE),
    ),
    EVERYDAY(
        "Everyday",
        listOf(
            "com.google.android.dialer", "com.android.dialer", "com.whatsapp", "com.android.chrome", "com.google.android.apps.messaging",
            "com.google.android.GoogleCamera", "com.android.camera", "com.google.android.gm", "com.google.android.apps.maps",
            "com.google.android.youtube", "com.google.android.calendar", "com.google.android.apps.photos",
        ),
    ),
}

/** One thing a look puts on its page, at a place in a grid of 4 × 5. A [spanX] of 0 is the full width. */
sealed interface LookPiece {
    val x: Int
    val y: Int

    data class Widget(val kind: KirieWidget, override val x: Int, override val y: Int, val spanX: Int, val spanY: Int) : LookPiece
    data class Card(val group: AppGroupKind, override val x: Int, override val y: Int, val spanX: Int, val count: Int, val named: Boolean = false) : LookPiece
    /** One app icon straight on the wallpaper. */
    data class Icon(override val x: Int, override val y: Int) : LookPiece
}

/** What a look puts on the home screen: the items of its page and what its widgets hold, by widget id. */
class LookPage(val items: List<HomeItem>, val contents: Map<String, String>)

/**
 * Free looks to start from. Each has its own wallpaper, icon style and page of widgets, filled with the
 * person's own apps. The page is added in front of the others, so nothing of theirs is moved or lost.
 */
enum class StarterLook(
    val title: String,
    val about: String,
    val wallpaper: ThemeWallpaper,
    val pieces: List<LookPiece>,
    /** The colour of its widgets' cards, so they look the same whether the phone is in light or dark mode. */
    val tone: WidgetTone = WidgetTone.AUTO,
) {
    DUSK(
        "Dusk", "Big clock and app cards",
        ThemeWallpaper.DUSK,
        listOf(
            LookPiece.Widget(KirieWidget.CARD_CLOCK, 0, 0, 0, 2),
            LookPiece.Card(AppGroupKind.EVERYDAY, 0, 2, 2, 6),
            LookPiece.Card(AppGroupKind.SOCIAL, 2, 2, 2, 6),
            LookPiece.Card(AppGroupKind.MEDIA, 0, 4, 0, 6),
        ),
        WidgetTone.BLACK,
    ),
    CITRUS(
        "Citrus", "Tile clock, week and pill cards",
        ThemeWallpaper.CITRUS,
        listOf(
            LookPiece.Widget(KirieWidget.TILE_CLOCK, 0, 0, 0, 1),
            LookPiece.Widget(KirieWidget.WEEK, 0, 1, 0, 1),
            LookPiece.Widget(KirieWidget.BATTERY, 0, 2, 2, 1),
            LookPiece.Widget(KirieWidget.AGE, 2, 2, 2, 1),
            LookPiece.Card(AppGroupKind.SOCIAL, 0, 3, 0, 4, named = true),
            LookPiece.Card(AppGroupKind.TOOLS, 0, 4, 0, 4, named = true),
        ),
        WidgetTone.WHITE,
    ),
    SKYLAND(
        "Skyland", "Block clock and pixel icons",
        ThemeWallpaper.SKYLAND,
        listOf(
            LookPiece.Widget(KirieWidget.PIXEL_CLOCK, 0, 0, 0, 2),
            LookPiece.Icon(3, 2),
            LookPiece.Icon(3, 3),
            LookPiece.Icon(3, 4),
        ),
    ),
    TRAIL(
        "Trail", "Date, weather and music",
        ThemeWallpaper.TRAIL,
        listOf(
            LookPiece.Widget(KirieWidget.DATE_LINE, 0, 0, 0, 1),
            LookPiece.Widget(KirieWidget.WEATHER, 0, 1, 0, 1),
            LookPiece.Widget(KirieWidget.NOW_PLAYING, 0, 2, 0, 1),
        ),
    ),
    PINE(
        "Pine", "Big month and line icons",
        ThemeWallpaper.PINE,
        listOf(LookPiece.Widget(KirieWidget.MONTH_WORD, 0, 0, 0, 2)) +
            (0..7).map { LookPiece.Icon(it % 4, 3 + it / 4) },
    ),
    CONSOLE(
        "Console", "Battery, tiles and phone status",
        ThemeWallpaper.SLATE,
        listOf(
            LookPiece.Widget(KirieWidget.BATTERY_BAR, 0, 1, 0, 1),
            LookPiece.Widget(KirieWidget.TILES, 0, 2, 0, 1),
            LookPiece.Widget(KirieWidget.PHONE_STATUS, 0, 3, 0, 1),
            LookPiece.Widget(KirieWidget.MONTH_WORD, 0, 4, 0, 1),
        ),
        WidgetTone.BLACK,
    );

    /** The icon style, bars and backgrounds of this look. Grid, gestures and icon size stay the person's. */
    fun apply(s: LauncherSettings): LauncherSettings {
        val base = s.copy(
            accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO, iconPack = "", showHomeLabels = false,
            drawerTint = DrawerTint.NONE, homeSearchBar = false, dockBackground = DockBackground.NONE,
            homeBarMono = true, folderFill = FolderFill.FROSTED,
        )
        return when (this) {
            DUSK -> base.copy(
                iconShape = IconShape.ROUNDED, iconLook = IconLook.COLOUR, dockBackground = DockBackground.GLASS,
                homeSearchBar = true, homeBarPosition = HomeBarPosition.ABOVE_DOCK, homeBarStyle = HomeBarStyle.GLASS, homeBarOpacity = 60,
                drawerBackground = DrawerBackground.INK, drawerOpacity = 80,
            )
            CITRUS -> base.copy(
                iconShape = IconShape.CIRCLE, iconLook = IconLook.WALLPAPER, folderFill = FolderFill.PAPER,
                homeSearchBar = true, homeBarPosition = HomeBarPosition.BELOW_DOCK, homeBarStyle = HomeBarStyle.LIGHT, homeBarOpacity = 80,
                drawerBackground = DrawerBackground.PAPER,
            )
            SKYLAND -> base.copy(
                iconShape = IconShape.SQUARE, iconLook = IconLook.PIXEL, folderFill = FolderFill.PAPER,
                drawerBackground = DrawerBackground.PAPER,
            )
            TRAIL -> base.copy(
                iconShape = IconShape.CIRCLE, iconLook = IconLook.WALLPAPER,
                homeSearchBar = true, homeBarPosition = HomeBarPosition.TOP, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 80,
                drawerBackground = DrawerBackground.TRANSLUCENT, drawerOpacity = 60,
            )
            PINE -> base.copy(
                iconShape = IconShape.CIRCLE, iconLook = IconLook.PASTEL, folderFill = FolderFill.CLEAR,
                drawerBackground = DrawerBackground.INK, drawerOpacity = 90,
            )
            CONSOLE -> base.copy(
                iconShape = IconShape.ROUNDED, iconLook = IconLook.DARK, folderFill = FolderFill.INK,
                drawerBackground = DrawerBackground.INK, drawerOpacity = 90,
            )
        }
    }

    /**
     * The page for a [columns] × [rows] grid, on home page 0. [apps] are those that may be used; [docked]
     * ones are only taken once nothing else is left. A piece whose place is taken or off the grid goes to
     * the first free one, and is left out if there is none.
     */
    fun build(apps: List<ReadyApp>, docked: Set<String>, columns: Int, rows: Int): LookPage {
        val items = mutableListOf<HomeItem>()
        val contents = mutableMapOf<String, String>()
        val taken = HashSet<Slot>()
        val used = HashSet<String>()
        val byUse = apps.sortedWith(compareBy<ReadyApp> { it.key in docked }.thenByDescending { it.uses })

        fun take(group: AppGroupKind, count: Int): List<ReadyApp> {
            val free = byUse.filter { it.key !in used }
            val known = group.packages.mapNotNull { name -> free.firstOrNull { it.packageName == name && it.key !in docked } }
            val alike = free.filter { it.category in group.categories && it.key !in docked }
            return (known + alike + free).distinctBy { it.key }.take(count).onEach { used += it.key }
        }

        fun place(x: Int, y: Int, spanX: Int, spanY: Int): Slot.Home? {
            if (spanX > columns || spanY > rows) return null
            fun free(at: Slot.Home) = at.x + spanX <= columns && at.y + spanY <= rows &&
                (0 until spanY).all { dy -> (0 until spanX).all { dx -> Slot.Home(0, at.x + dx, at.y + dy) !in taken } }
            val wanted = Slot.Home(0, x, y)
            val at = wanted.takeIf(::free)
                ?: (0 until rows).flatMap { row -> (0 until columns).map { Slot.Home(0, it, row) } }.firstOrNull(::free)
                ?: return null
            for (dy in 0 until spanY) for (dx in 0 until spanX) taken += Slot.Home(0, at.x + dx, at.y + dy)
            return at
        }

        fun across(spanX: Int) = if (spanX == 0) columns else (spanX * columns / 4).coerceIn(1, columns)

        pieces.forEach { piece ->
            val x = piece.x * columns / 4
            when (piece) {
                is LookPiece.Widget -> {
                    val spanX = across(piece.spanX)
                    place(x, piece.y, spanX, piece.spanY)?.let { items += HomeItem.Builtin(piece.kind, it, spanX, piece.spanY, tone = toneOf(piece.kind)) }
                }
                is LookPiece.Card -> {
                    val spanX = across(piece.spanX)
                    val chosen = take(piece.group, piece.count)
                    if (chosen.isEmpty()) return@forEach
                    place(x, piece.y, spanX, 1)?.let { at ->
                        val card = HomeItem.Builtin(KirieWidget.APP_PANEL, at, spanX, 1, tone = toneOf(KirieWidget.APP_PANEL))
                        items += card
                        contents[card.id] = AppPanel(if (piece.named) piece.group.title else "", chosen.map { it.key }).encode()
                    }
                }
                is LookPiece.Icon -> {
                    // The last column of 4 stays the last column of a wider grid.
                    val column = if (piece.x == 3) columns - 1 else x
                    val app = take(AppGroupKind.EVERYDAY, 1).firstOrNull() ?: return@forEach
                    place(column, piece.y, 1, 1)?.let { items += HomeItem.App(app.key, it) }
                }
            }
        }
        return LookPage(items, contents)
    }

    private fun toneOf(kind: KirieWidget) = if (kind.takesTone) tone else WidgetTone.AUTO
}

object StarterPages {
    /**
     * [layout] with [items] on a new first page, every other page one further on. The same layout when
     * there can't be more pages.
     */
    fun addFirst(layout: HomeLayout, items: List<HomeItem>): HomeLayout {
        val count = layout.usedPageCount
        if (count >= LayoutCodec.MAX_PAGES) return layout
        val moved = layout.items.map { item ->
            val s = item.slot
            if (s is Slot.Home) item.moveTo(s.copy(page = s.page + 1)) else item
        }
        return layout.copy(items = moved + items, pages = count + 1)
    }

    /** Takes what [ids] name away again, and its page too unless something else has come to it. */
    fun takeBack(layout: HomeLayout, ids: Set<String>): HomeLayout {
        val page = layout.items.firstNotNullOfOrNull { item -> (item.slot as? Slot.Home)?.page?.takeIf { item.id in ids } } ?: return layout
        // A widget of the look may have been stacked with one of the person's own.
        val left = layout.items.mapNotNull { item ->
            when {
                item.id in ids -> null
                item is HomeItem.Stack -> item.widgets.filterNot { it.id in ids }.let { rest ->
                    when {
                        rest.size == item.widgets.size -> item
                        rest.isEmpty() -> null
                        rest.size == 1 -> rest.single().asWidgetAt(item.slot, item.spanX, item.spanY)
                        else -> item.copy(widgets = rest)
                    }
                }
                else -> item
            }
        }
        return LayoutOps.removePage(layout.copy(items = left, pages = layout.usedPageCount), page)
    }
}
