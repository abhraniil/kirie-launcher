package dev.kirie.launcher.data

import android.content.pm.ApplicationInfo

/** An installed app as far as choosing it for a ready-made page goes. [uses] is how often it was opened from Kirie. */
data class ReadyApp(val key: String, val packageName: String, val category: Int = -1, val isWork: Boolean = false, val uses: Int = 0)

/** A widget of a ready-made page. A [spanX] of 0 is the full width. [name] is what its owner would type in. */
class ReadyWidget(val kind: KirieWidget, val spanX: Int, val spanY: Int, val name: String = "")

/**
 * Home pages that arrive filled in: widgets on top, the apps that go with them, and sometimes one more
 * widget underneath. Only apps that are installed are used, so a page never has gaps to fill.
 */
enum class ReadyPage(
    val title: String,
    /** What is on it, in a few words. */
    val about: String,
    val top: List<ReadyWidget>,
    val bottom: ReadyWidget?,
    /** Rows of apps under the top widgets. */
    val appRows: Int,
    /** The apps that belong on it, best first. */
    val packages: List<String>,
    /** Android's app categories that fill what is left. */
    val categories: Set<Int> = emptySet(),
    /** Apps found by category come first, and leave room for this many of [packages]. */
    val categoryFirst: Int? = null,
    /** Prefers the copy of an app in the work profile. */
    val prefersWork: Boolean = false,
) {
    OFFICE(
        "Office", "Calendar, to-do and work apps",
        top = listOf(ReadyWidget(KirieWidget.AGENDA, 0, 2), ReadyWidget(KirieWidget.TODO, 2, 2)),
        bottom = null,
        appRows = 1,
        packages = listOf(
            "com.microsoft.office.outlook", "com.microsoft.teams", "com.microsoft.office.word", "com.microsoft.office.excel",
            "com.microsoft.office.powerpoint", "com.microsoft.office.onenote", "com.microsoft.skydrive", "us.zoom.videomeetings",
            "com.Slack", "com.microsoft.office.officehubrow", "com.google.android.gm", "com.google.android.calendar",
            "com.google.android.apps.tachyon", "com.google.android.apps.docs", "com.google.android.apps.dynamite",
            "com.google.android.apps.docs.editors.docs", "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs.editors.slides", "com.cisco.webex.meetings", "notion.id", "com.google.android.keep",
            "com.todoist", "com.trello", "com.asana.app", "com.linkedin.android",
        ),
        categories = setOf(ApplicationInfo.CATEGORY_PRODUCTIVITY),
        prefersWork = true,
    ),
    GAMING(
        "Gaming", "Your games, battery and time played",
        top = listOf(ReadyWidget(KirieWidget.BATTERY_RING, 2, 2), ReadyWidget(KirieWidget.SCREEN_TIME, 2, 2)),
        bottom = ReadyWidget(KirieWidget.NOW_PLAYING, 0, 1),
        appRows = 2,
        packages = listOf(
            "com.discord", "com.valvesoftware.android.steam.community", "tv.twitch.android.app", "com.google.android.play.games",
            "com.microsoft.xboxone.smartglass", "com.scee.psxandroid", "com.nvidia.geforcenow", "com.epicgames.portal",
            "com.google.android.youtube",
        ),
        categories = setOf(ApplicationInfo.CATEGORY_GAME),
        categoryFirst = 4,
    ),
    MEDIA(
        "Media", "Music, video and a timer",
        top = listOf(ReadyWidget(KirieWidget.NOW_PLAYING, 0, 2)),
        bottom = ReadyWidget(KirieWidget.TIMER, 0, 1),
        appRows = 2,
        packages = listOf(
            "com.spotify.music", "com.google.android.apps.youtube.music", "com.google.android.youtube", "com.netflix.mediaclient",
            "com.amazon.avod.thirdpartyclient", "in.startv.hotstar", "com.disney.disneyplus", "com.apple.android.music",
            "com.amazon.mp3", "com.soundcloud.android", "deezer.android.app", "com.aspiro.tidal", "com.audible.application",
            "com.plexapp.android", "org.videolan.vlc", "com.shazam.android", "com.google.android.apps.photos", "com.google.android.videos",
        ),
        categories = setOf(ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO),
    ),
    FITNESS(
        "Fitness", "Exercise streak, water and timers",
        top = listOf(
            ReadyWidget(KirieWidget.HABIT, 2, 2, "Exercise"), ReadyWidget(KirieWidget.COUNTER, 2, 2, "Water"),
            ReadyWidget(KirieWidget.TIMER, 0, 1),
        ),
        bottom = ReadyWidget(KirieWidget.NOW_PLAYING, 0, 1),
        appRows = 1,
        packages = listOf(
            "com.google.android.apps.fitness", "com.sec.android.app.shealth", "com.strava", "com.fitbit.FitbitMobile",
            "com.garmin.android.apps.connectmobile", "com.mi.health", "com.xiaomi.wearable", "com.xiaomi.hm.health", "com.huawei.health",
            "com.nike.plusgps", "com.nike.ntc", "com.runtastic.android", "com.myfitnesspal.android", "com.whoop.android",
            "com.ouraring.oura", "com.getsomeheadspace.android", "com.calm.android",
        ),
    ),
    TRAVEL(
        "Travel", "Weather, world clocks and maps",
        top = listOf(ReadyWidget(KirieWidget.FORECAST, 0, 2), ReadyWidget(KirieWidget.WORLD_CLOCK, 0, 1)),
        bottom = null,
        appRows = 2,
        packages = listOf(
            "com.google.android.apps.maps", "com.ubercab", "com.airbnb.android", "com.booking", "com.tripadvisor.tripadvisor",
            "com.olacabs.customer", "com.lyft.android", "com.grabtaxi.passenger", "com.waze", "net.skyscanner.android.main",
            "com.makemytrip", "com.agoda.mobile.consumer", "com.expedia.bookings", "com.citymapper.app.release",
            "com.google.android.apps.translate", "com.google.android.gm", "com.whatsapp", "com.google.android.apps.photos",
        ),
        categories = setOf(ApplicationInfo.CATEGORY_MAPS),
    ),
    STUDY(
        "Study", "Exam countdown, to-do and focus timer",
        top = listOf(
            ReadyWidget(KirieWidget.COUNTDOWN, 2, 2, "Exam"), ReadyWidget(KirieWidget.TODO, 2, 2),
            ReadyWidget(KirieWidget.TIMER, 0, 1),
        ),
        bottom = null,
        appRows = 2,
        packages = listOf(
            "com.google.android.apps.classroom", "notion.id", "com.duolingo", "com.quizlet.quizletandroid", "org.khanacademy.android",
            "com.ichi2.anki", "md.obsidian", "com.microsoft.office.onenote", "org.coursera.android", "com.udemy.android",
            "com.google.android.apps.docs", "com.google.android.keep", "com.google.android.calendar",
            "com.google.android.apps.docs.editors.docs", "com.microsoft.teams", "com.google.android.youtube",
        ),
    ),
}

object ReadyPages {
    const val OUTLOOK = "com.microsoft.office.outlook"

    /** At most [max] of [apps] for [page], best first, each app once. */
    fun appsFor(page: ReadyPage, apps: List<ReadyApp>, max: Int): List<ReadyApp> {
        val byPackage = apps.groupBy { it.packageName }.mapValues { (_, copies) ->
            copies.firstOrNull { it.isWork == page.prefersWork } ?: copies.first()
        }
        val known = page.packages.mapNotNull { byPackage[it] }
        val found = byPackage.values.filter { it.category in page.categories && it.packageName !in page.packages }.sortedByDescending { it.uses }
        val first = page.categoryFirst ?: return (known + found).take(max)
        // Half each on a full page, and whatever one of them leaves goes to the other.
        val kept = minOf(first, known.size, max)
        val chosen = found.take(max - kept)
        return chosen + known.take(max - chosen.size)
    }

    /**
     * What goes on [page], placed on home page 0 of a [columns] × [rows] grid. Widgets that don't fit are
     * left out rather than squeezed. [calendar] is an app widget that takes the place of Kirie's own
     * calendar, still to be bound.
     */
    fun build(page: ReadyPage, apps: List<ReadyApp>, columns: Int, rows: Int, calendar: String? = null): List<HomeItem> {
        val items = mutableListOf<HomeItem>()
        val taken = HashSet<Slot>()
        fun put(widget: ReadyWidget, below: Int): Boolean {
            val sx = if (widget.spanX == 0) columns else widget.spanX.coerceAtMost(columns)
            val sy = widget.spanY
            for (y in 0..below - sy) for (x in 0..columns - sx) {
                val at = Slot.Home(0, x, y)
                val item = if (widget.kind == KirieWidget.AGENDA && calendar != null) HomeItem.Widget(HomeItem.Widget.PENDING, calendar, at, sx, sy)
                else HomeItem.Builtin(widget.kind, at, sx, sy)
                if (item.cells().any { it in taken }) continue
                items += item
                taken += item.cells()
                return true
            }
            return false
        }

        val some = appsFor(page, apps, 1).isNotEmpty()
        // A row stays free for apps, if there are any.
        page.top.forEach { put(it, rows - if (some) 1 else 0) }
        fun filled() = (taken.maxOfOrNull { (it as Slot.Home).y } ?: -1) + 1
        val under = filled()
        val bottom = page.bottom?.takeIf { under + (if (some) 1 else 0) + it.spanY <= rows }
        val lastRow = minOf(under + page.appRows, rows - (bottom?.spanY ?: 0))
        val free = (0 until lastRow).flatMap { y -> (0 until columns).map { x -> Slot.Home(0, x, y) } }.filter { it !in taken }
        appsFor(page, apps, free.size).zip(free).forEach { (app, slot) ->
            items += HomeItem.App(app.key, slot)
            taken += slot
        }
        bottom?.let { put(it, rows) }
        return items
    }

    /** What the widgets of a new page start with, by widget id: the names nobody should have to type. */
    fun contents(page: ReadyPage, items: List<HomeItem>): Map<String, String> = items.filterIsInstance<HomeItem.Builtin>().mapNotNull { item ->
        val name = nameOf(page, item.kind)
        when {
            name.isEmpty() -> null
            item.kind == KirieWidget.HABIT -> item.id to Habit(name).encode()
            item.kind == KirieWidget.COUNTER -> item.id to Counter(name, daily = true).encode()
            item.kind == KirieWidget.COUNTDOWN -> item.id to Countdown(name).encode()
            else -> null
        }
    }.toMap()

    fun nameOf(page: ReadyPage, kind: KirieWidget): String = page.top.firstOrNull { it.kind == kind }?.name.orEmpty()

    /** Puts [items] on a new page after the last one. The same layout when there can't be more pages. */
    fun add(layout: HomeLayout, items: List<HomeItem>): HomeLayout {
        val page = layout.usedPageCount
        if (page >= LayoutCodec.MAX_PAGES) return layout
        val placed = items.map { item -> (item.slot as? Slot.Home)?.let { item.moveTo(it.copy(page = page)) } ?: item }
        return layout.copy(items = layout.items + placed, pages = page + 1)
    }

    /** Takes a page added with [add] away again: its items, and the page itself if nothing else has come to it. */
    fun takeBack(layout: HomeLayout, ids: Set<String>): HomeLayout {
        val page = layout.items.firstOrNull { it.id in ids }?.let { (it.slot as? Slot.Home)?.page } ?: return layout
        return LayoutOps.removePage(layout.copy(items = layout.items.filterNot { it.id in ids }), page)
    }
}
