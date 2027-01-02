package dev.kirie.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * What a home-screen gesture does. LOCK_SCREEN and RECENTS go through Kirie's accessibility
 * service; OPEN_APP opens the app chosen for that gesture in [LauncherSettings.gestureApps].
 */
enum class GestureAction { NONE, OPEN_DRAWER, SEARCH, NOTIFICATIONS, QUICK_SETTINGS, LOCK_SCREEN, RECENTS, WIDGETS, KIRIE_SETTINGS, OPEN_APP,
    TORCH, SCREENSHOT, POWER_MENU, NEXT_WALLPAPER,
    /** Kirie's own offline voice search (Ultimate). */
    VOICE_SEARCH,
}

/** Gesture actions that run through Kirie's accessibility service. */
val GestureAction.needsAccessibility: Boolean
    get() = this == GestureAction.LOCK_SCREEN || this == GestureAction.RECENTS ||
        this == GestureAction.SCREENSHOT || this == GestureAction.POWER_MENU

/**
 * What a tap on the notch (camera cutout) does, in any app. Everything here runs from Kirie's
 * accessibility service, so it works over other apps, not just the home screen.
 */
enum class NotchAction { NONE, TORCH, SCREENSHOT, LOCK_SCREEN, NOTIFICATIONS, QUICK_SETTINGS, RECENTS }

/** The home-screen gestures, used as keys for the app each one opens. */
/** Home-screen gestures. HOME_BUTTON is pressing Home while already on the home page with nothing open. */
enum class Gesture { SWIPE_UP, SWIPE_DOWN, DOUBLE_TAP, PINCH_IN, PINCH_OUT, TWO_FINGER_UP, TWO_FINGER_DOWN, HOME_BUTTON, EDGE_LEFT, EDGE_RIGHT }

/** Kirie's accent colour: red, blue, green, pink or gold, under their first names, which are stored. WALLPAPER takes it from the wallpaper (Material You on Android 12+). */
enum class Accent(val light: Long, val dark: Long) {
    VERMILION(0xFFD93025, 0xFFF28B82),
    INDIGO(0xFF1A73E8, 0xFF8AB4F8),
    MATCHA(0xFF188038, 0xFF81C995),
    SAKURA(0xFFD01884, 0xFFFF8BCB),
    KINCHA(0xFFB06000, 0xFFFDD663),
    WALLPAPER(0xFFB8432F, 0xFFE07A5F),
}

/** The look of the settings screen: AUTO follows the phone's light or dark mode. */

/** The font of everything Kirie writes: app names, widgets, the drawer and settings. PHONE is the phone's own. */
enum class AppFont { FIGTREE, PHONE, INTER, OUTFIT, NUNITO, SPACE_GROTESK, ATKINSON, CONDENSED, LITERATA, SLAB, MONO, HANDWRITTEN }

/** Space between the home grid and the screen's left and right edges. */
enum class EdgePadding(val dp: Int) { NONE(0), SMALL(8), MEDIUM(16), LARGE(28) }

/** What sits behind the dock icons. */
enum class DockBackground { NONE, PAPER, TRANSLUCENT, GLASS, INK }

/** Order of apps in the drawer. */
enum class DrawerSort { A_TO_Z, MOST_USED, RECENT, NEWEST, COLOUR }

/**
 * Where web searches from the home search bar and the drawer go. SYSTEM hands the query to the
 * phone's own search app. [mark] and [argb] draw the engine's small letter mark on the bar.
 */
enum class WebEngine(val label: String, val url: String?, val mark: String, val argb: Long) {
    GOOGLE("Google", "https://www.google.com/search?q=", "G", 0xFF4285F4),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=", "D", 0xFFDE5833),
    BING("Bing", "https://www.bing.com/search?q=", "b", 0xFF0C8484),
    BRAVE("Brave", "https://search.brave.com/search?q=", "B", 0xFFFB542B),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=", "e", 0xFF36ACB8),
    PERPLEXITY("Perplexity", "https://www.perplexity.ai/search?q=", "P", 0xFF20808D),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=", "S", 0xFF6573FF),
    YAHOO("Yahoo", "https://search.yahoo.com/search?p=", "Y", 0xFF6001D2),
    KAGI("Kagi", "https://kagi.com/search?q=", "K", 0xFFFFB319),
    SYSTEM("Phone default", null, "", 0xFF5F6368),
}

/** Where the home search bar sits. */
enum class HomeBarPosition { TOP, ABOVE_DOCK, BELOW_DOCK }


/**
 * The home search bar's look. PIXEL copies the Pixel launcher's bar: a tinted pill that follows
 * light/dark mode with the Google G, a colour mic and a Lens button. The others are Kirie's own
 * fills: frosted glass, light, dark, or the accent colour.
 */
enum class HomeBarStyle { PIXEL, GLASS, LIGHT, DARK, ACCENT }

/**
 * What tapping the home search bar opens: the Google app's search, the browser's own search
 * screen (Chrome's search box when Chrome is the browser), or Kirie's in-launcher search.
 * Whichever app is missing, the bar falls back to Kirie's search.
 */
enum class HomeBarTap { GOOGLE_APP, BROWSER, KIRIE }

/** Extra buttons the home search bar can show on its right, in the user's order. */
enum class HomeBarExtra { VOICE, LENS, DATE, PLAY_STORE, DRAWER, WEATHER }

/** One extra button on the home bar and whether it shows. */
data class HomeBarButton(val extra: HomeBarExtra, val on: Boolean)

/** Icons in a grid, one app per row with its name beside it, or grid pages swiped sideways. */
enum class DrawerStyle { GRID, LIST, PAGED }

/** A colour washed over the drawer card. ACCENT follows the accent colour. */
enum class DrawerTint(val color: Long) {
    NONE(0), ACCENT(0), SAKURA(0xFFF06292), MATCHA(0xFF43A047), INDIGO(0xFF1E88E5), KINCHA(0xFFF9A825), SUMI(0xFF2B2B2E)
}

/** The row of apps above the drawer list. */
/** The drawer's suggested row. FOR_NOW picks the apps you usually open at this time of day. */
enum class SuggestedApps { OFF, MOST_USED, RECENT, FOR_NOW }

/** How the drawer comes in: a short rise (RISE), a full slide up, a fade, or a zoom. */
enum class DrawerAnimation { RISE, SLIDE, FADE, ZOOM }

/**
 * The drawer's card: solid paper, paper you can see the wallpaper through (TRANSLUCENT, shown
 * as "Glass"), a dark sumi-ink sheet, or CLEAR: no card at all, just a dimmed wallpaper with
 * white labels. Glass, Ink and Clear take their strength from [LauncherSettings.drawerOpacity].
 */
enum class DrawerBackground { PAPER, TRANSLUCENT, INK, CLEAR }

/** HIDDEN shows the field only while searching from the home bar. */
enum class SearchBarPosition { TOP, BOTTOM, HIDDEN }

enum class LabelSize(val sp: Int) { SMALL(11), MEDIUM(12), LARGE(14) }

/** The outline icons are cut to. SYSTEM keeps the phone's own shape. */
enum class IconShape { SYSTEM, CIRCLE, SQUIRCLE, ROUNDED, SQUARE, TEARDROP, HEXAGON, DIAMOND, PEBBLE, FLOWER }

/**
 * How app icons are drawn: in the app's own colours, those on soft black, black and white by the
 * phone's light or dark mode, in the wallpaper's colour, on see-through glass, or cut out of paper.
 * PLAIN and LINES have no plate on the wallpaper: the symbol alone, filled or as its outline.
 * WHITE and BLACK are black and white that stays so in both modes; only themes set them.
 * PIXEL is the icon in chunky blocks and PASTEL its outline in a soft colour.
 */
/** The icon styles anyone can use. WHITE and BLACK come with free themes and count as Mono. */
val FREE_ICON_LOOKS = setOf(IconLook.COLOUR, IconLook.MONO, IconLook.WHITE, IconLook.BLACK)

enum class IconLook {
    COLOUR, DARK, MONO, WALLPAPER, GLASS, CUT, PLAIN, LINES, WHITE, BLACK, PIXEL, PASTEL;

    /** Whether the wallpaper shows through, so the icon needs a solid version for everywhere else. */
    val seeThrough: Boolean get() = this == GLASS || this == PLAIN || this == LINES || this == PASTEL
}

/** How a closed folder shows its apps: a 2 × 2 grid, a fanned stack, or the first app large. */
enum class FolderPreviewStyle { GRID, STACK, BIG }

/** The plate behind a closed folder. CLEAR shows the apps alone. */
enum class FolderFill { FROSTED, PAPER, ACCENT, INK, CLEAR }

/** Notification badges on app icons. */
enum class DotStyle { OFF, DOT, COUNT }

/** Colour of icon labels on the wallpaper. */
/** Home label colours. AUTO picks white or ink from how light the wallpaper is ([argb] is white). */
enum class LabelColor(val argb: Long) { WHITE(0xFFFFFFFF), WASHI(0xFFF3EBDD), INK(0xFF1F2A2F), VERMILION(0xFFE07A5F), AUTO(0xFFFFFFFF) }

/** Scales how long Kirie's own animations (drawer, settings) take. */
enum class AnimationSpeed(val factor: Float) { RELAXED(1.5f), NORMAL(1f), BRISK(0.6f) }

/** How home pages move while you swipe between them. */
enum class PageEffect { SLIDE, FOLD, FADE, STACK, ZOOM, SWING }

/**
 * Every user-facing customisation lives here. To add a setting: add a field with a
 * default, a key in [SettingsRepository.Keys], and read/write it in the repository.
 */
data class LauncherSettings(
    // Home screen
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val dockSlots: Int = 5,
    val edgePadding: EdgePadding = EdgePadding.SMALL,
    val showHomeLabels: Boolean = true,
    val homeSearchBar: Boolean = true,
    val homeBarPosition: HomeBarPosition = HomeBarPosition.BELOW_DOCK,
    /** Bar height in dp. */
    val homeBarHeight: Int = 50,
    /** Draws the logo and buttons in one colour instead of Google's four. */
    val homeBarMono: Boolean = false,
    val homeBarStyle: HomeBarStyle = HomeBarStyle.PIXEL,
    val homeBarTap: HomeBarTap = HomeBarTap.GOOGLE_APP,
    /** The bar's extra buttons, in display order. Lens only shows when Lens is installed. */
    val homeBarButtons: List<HomeBarButton> = DEFAULT_BAR_BUTTONS,
    /** How solid the bar's fill is, in percent. */
    val homeBarOpacity: Int = 90,
    /** Endless home pages: swiping on from the last page slides straight on to the first, and back. */
    val loopPages: Boolean = true,
    /** The page Home goes back to (chosen with the house in edit mode). */
    val homePage: Int = 0,
    val lockLayout: Boolean = false,
    val dockBackground: DockBackground = DockBackground.TRANSLUCENT,
    val showDockLabels: Boolean = false,
    val showPageIndicator: Boolean = true,
    // App drawer
    val drawerColumns: Int = 4,
    val drawerSort: DrawerSort = DrawerSort.A_TO_Z,
    val drawerStyle: DrawerStyle = DrawerStyle.GRID,
    val drawerBackground: DrawerBackground = DrawerBackground.PAPER,
    /** How solid the Glass / Ink card is, or how dark the Clear dim is, in percent. */
    val drawerOpacity: Int = 80,
    val drawerLabels: Boolean = true,
    val drawerTint: DrawerTint = DrawerTint.NONE,
    val drawerSuggested: SuggestedApps = SuggestedApps.OFF,
    val drawerAnimation: DrawerAnimation = DrawerAnimation.RISE,
    /** Folders inside the drawer; their apps leave the main list. */
    val drawerFolders: List<AppGroup> = emptyList(),
    /** The user's own drawer tabs, in order. */
    val drawerTabs: List<AppGroup> = emptyList(),
    val searchBarPosition: SearchBarPosition = SearchBarPosition.TOP,
    val autoOpenKeyboard: Boolean = false,
    val webSearchFallback: Boolean = false,
    /** Apps left out of the drawer and search (they stay installed and can stay on home). */
    val hiddenApps: Set<String> = emptySet(),
    /** Hidden apps also sit in a "Private" drawer tab, opened with the phone's screen lock. */
    val privateTab: Boolean = false,
    /** Ask for fingerprint / screen lock before showing the Private tab. */
    val privateLock: Boolean = true,
    /** Apps pinned to the top of the drawer, in order. */
    val pinnedApps: List<String> = emptyList(),
    val drawerCategories: Boolean = true,
    // Search
    val searchContacts: Boolean = false,
    /** Calendar events in search (asks for calendar permission when turned on). */
    val searchCalendar: Boolean = false,
    /** Wikipedia articles in search. Off by default: it sends what you type to Wikipedia. */
    val searchWikipedia: Boolean = false,
    val webEngine: WebEngine = WebEngine.GOOGLE,
    val searchHistory: Boolean = true,
    // Look & feel
    val iconSizeDp: Int = 56,
    /** Icons in the app drawer, or null while they follow [iconSizeDp] as before they could differ. */
    val drawerIconSizeDp: Int? = null,
    val labelSize: LabelSize = LabelSize.MEDIUM,
    // Icons
    /** Package of the chosen icon pack, or "" for the apps' own icons. */
    val iconPack: String = "",
    val iconShape: IconShape = IconShape.SYSTEM,
    val iconLook: IconLook = IconLook.COLOUR,
    val folderPreview: FolderPreviewStyle = FolderPreviewStyle.GRID,
    val folderFill: FolderFill = FolderFill.FROSTED,
    val notificationDots: DotStyle = DotStyle.DOT,
    val labelColor: LabelColor = LabelColor.WHITE,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val pageEffect: PageEffect = PageEffect.SLIDE,
    val swipeUpAction: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.NOTIFICATIONS,
    val doubleTapAction: GestureAction = GestureAction.NONE,
    val pinchInAction: GestureAction = GestureAction.NONE,
    val pinchOutAction: GestureAction = GestureAction.NONE,
    val twoFingerUpAction: GestureAction = GestureAction.NONE,
    val twoFingerDownAction: GestureAction = GestureAction.NONE,
    /** Pressing Home again while already on the home page (Nova's "Home button" action). */
    val homeButtonAction: GestureAction = GestureAction.NONE,
    /** For gestures set to OPEN_APP: which app (by key). */
    val gestureApps: Map<Gesture, String> = emptyMap(),
    val accent: Accent = Accent.WALLPAPER,
    val font: AppFont = AppFont.FIGTREE,
    val hideStatusBar: Boolean = false,
    /** Darkens the wallpaper behind home, in percent (0 = off), so icons and labels stand out. */
    val wallpaperDim: Int = 0,
    /** Apps that open only after a short, calm pause (mindful pause). */
    val mindfulApps: Set<String> = emptySet(),
    /** How long the pause counts down, in seconds. */
    val mindfulSeconds: Int = 5,
    /** Opens a day before the pause turns into a longer "limit reached" one; 0 means no limit. */
    val mindfulDailyLimit: Int = 0,
    /**
     * Notch taps on or off, in any app. Needs Kirie's accessibility service. Stored under the old
     * "double-tap for a screenshot" key, so people who turned that on keep it on.
     */
    val notchTaps: Boolean = false,
    val notchSingleTap: NotchAction = NotchAction.TORCH,
    val notchDoubleTap: NotchAction = NotchAction.SCREENSHOT,
    val notchTripleTap: NotchAction = NotchAction.NONE,
    // Kirie Ultimate. See [withoutUltimate] for what these are worth without it.
    /** A second row of the dock over the first. */
    val secondDock: Boolean = false,
    /** Icons stay where they are let go, not in the middle of their cell. */
    val freeIcons: Boolean = false,
    /** Swipes inward from the left and right edge of the home screen. */
    val edgeLeftAction: GestureAction = GestureAction.NONE,
    val edgeRightAction: GestureAction = GestureAction.NONE,
    /** Looks the person made and named. */
    val myThemes: List<MyTheme> = emptyList(),
    /** Offers the music apps when headphones are plugged in or connected. */
    val headphoneMusic: Boolean = false,
    /** The apps that offer then, by key; empty for every music app. */
    val headphoneApps: Set<String> = emptySet(),
) {
    /** These settings with what only Ultimate has switched off, for drawing and gestures. */
    fun withoutUltimate(): LauncherSettings =
        copy(
            secondDock = false, freeIcons = false, edgeLeftAction = GestureAction.NONE, edgeRightAction = GestureAction.NONE, headphoneMusic = false,
            // Icon packs, the extra shapes and the extra icon styles are Ultimate too. They stay stored, so
            // they come back if it is bought again, but a refund, a backup or an import can't bring them in free.
            iconPack = "",
            iconShape = if (iconShape.ordinal >= IconShape.HEXAGON.ordinal) IconShape.SYSTEM else iconShape,
            iconLook = if (iconLook in FREE_ICON_LOOKS) iconLook else IconLook.COLOUR,
        )

    companion object {
        /** Choices for [LauncherSettings.wallpaperDim], in percent. */
        val WALLPAPER_DIMS = listOf(0, 10, 20, 30, 40, 50)
        val COLUMNS_RANGE = 3..7
        val MINDFUL_SECONDS = listOf(3, 5, 10, 15)
        val MINDFUL_LIMITS = listOf(0, 3, 5, 10, 20)
        val ROWS_RANGE = 3..8
        val DOCK_RANGE = 0..7
        val ICON_SIZE_RANGE = 40..72
        const val ICON_SIZE_STEP = 4
        val DRAWER_COLUMNS_RANGE = 3..6
        val BAR_OPACITY_RANGE = 20..100
        val BAR_HEIGHT_RANGE = 40..64
        val DEFAULT_BAR_BUTTONS = listOf(
            HomeBarButton(HomeBarExtra.VOICE, true),
            HomeBarButton(HomeBarExtra.LENS, true),
            HomeBarButton(HomeBarExtra.DATE, false),
            HomeBarButton(HomeBarExtra.PLAY_STORE, false),
            HomeBarButton(HomeBarExtra.DRAWER, false),
            HomeBarButton(HomeBarExtra.WEATHER, false),
        )

        /** "VOICE:1,LENS:0,…" in the user's order; unknown names are dropped, missing ones added (off). */
        fun encodeBarButtons(buttons: List<HomeBarButton>): String =
            buttons.joinToString(",") { "${it.extra.name}:${if (it.on) 1 else 0}" }

        fun decodeBarButtons(raw: String?): List<HomeBarButton> {
            if (raw.isNullOrBlank()) return DEFAULT_BAR_BUTTONS
            val parsed = raw.split(",").mapNotNull { part ->
                val name = part.substringBefore(":")
                val extra = HomeBarExtra.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                HomeBarButton(extra, part.substringAfter(":", "0") == "1")
            }.distinctBy { it.extra }
            val missing = HomeBarExtra.entries.filter { e -> parsed.none { it.extra == e } }.map { HomeBarButton(it, false) }
            return parsed + missing
        }
        val DRAWER_OPACITY_RANGE = 10..100
    }
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings", corruptionHandler = resetWhenCorrupt())

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val DOCK_SLOTS = intPreferencesKey("dock_slots")
        val EDGE_PADDING = stringPreferencesKey("edge_padding")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        // _v2: older builds saved every field, so the old keys hold the old defaults (bar off, SYSTEM engine).
        val HOME_SEARCH_BAR = booleanPreferencesKey("home_search_bar_v2")
        val HOME_BAR_POSITION = stringPreferencesKey("home_bar_position")
        val HOME_BAR_HEIGHT = intPreferencesKey("home_bar_height")
        /** Options Kirie no longer has; cleared from stores of older versions. */
        // Of any type: some of these held text, so what is removed must not be read as a switch.
        val RETIRED: List<Preferences.Key<*>> = listOf(
            "home_bar_outline", "home_bar_shadow", "dock_divider", "drawer_corners",
            "drawer_blur", "label_shadow", "drawer_spacing", "drawer_letter_headers",
            "drawer_new_dot", "drawer_scrubber", "open_animation", "top_shade",
            "search_calculator", "search_quick_actions", "search_settings", "search_shortcuts",
            "drawer_icon_size", "label_font", "home_bar_corner", "home_bar_logo",
        ).map { booleanPreferencesKey(it) }
        val HOME_BAR_MONO = booleanPreferencesKey("home_bar_mono")
        // _v2: earlier builds stored LIGHT for everyone, which would hide the new Pixel default.
        val HOME_BAR_STYLE = stringPreferencesKey("home_bar_style_v2")
        val HOME_BAR_TAP = stringPreferencesKey("home_bar_tap")
        val HOME_BAR_BUTTONS = stringPreferencesKey("home_bar_buttons")
        val HOME_BAR_OPACITY = intPreferencesKey("home_bar_opacity")
        // _v2: looping became endless and on by default; older builds saved the old default (off).
        val LOOP_PAGES = booleanPreferencesKey("loop_pages_v2")
        val HOME_PAGE = intPreferencesKey("home_page")
        val LOCK_LAYOUT = booleanPreferencesKey("lock_layout")
        val PRIVATE_TAB = booleanPreferencesKey("private_tab")
        val PRIVATE_LOCK = booleanPreferencesKey("private_lock")
        val DOCK_BACKGROUND = stringPreferencesKey("dock_background")
        val DOCK_LABELS = booleanPreferencesKey("dock_labels")
        val PAGE_INDICATOR = booleanPreferencesKey("page_indicator")
        val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val DRAWER_SORT = stringPreferencesKey("drawer_sort")
        val DRAWER_STYLE = stringPreferencesKey("drawer_style")
        val DRAWER_BACKGROUND = stringPreferencesKey("drawer_background")
        val DRAWER_OPACITY = intPreferencesKey("drawer_opacity")
        val DRAWER_LABELS = booleanPreferencesKey("drawer_labels")
        val DRAWER_TINT = stringPreferencesKey("drawer_tint")
        val DRAWER_SUGGESTED = stringPreferencesKey("drawer_suggested")
        val DRAWER_ANIMATION = stringPreferencesKey("drawer_animation")
        val DRAWER_FOLDERS = stringPreferencesKey("drawer_folders")
        val DRAWER_TABS = stringPreferencesKey("drawer_tabs")
        val SEARCH_BAR_POSITION = stringPreferencesKey("search_bar_position")
        val AUTO_OPEN_KEYBOARD = booleanPreferencesKey("auto_open_keyboard")
        val WEB_SEARCH_FALLBACK = booleanPreferencesKey("web_search_fallback")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val PINNED_APPS = stringPreferencesKey("pinned_apps")
        val DRAWER_CATEGORIES = booleanPreferencesKey("drawer_categories")
        val SEARCH_CONTACTS = booleanPreferencesKey("search_contacts")
        val SEARCH_CALENDAR = booleanPreferencesKey("search_calendar")
        val SEARCH_WIKIPEDIA = booleanPreferencesKey("search_wikipedia")
        val WEB_ENGINE = stringPreferencesKey("web_engine_v2")
        val SEARCH_HISTORY = booleanPreferencesKey("search_history")
        val ICON_SIZE = intPreferencesKey("icon_size_dp")
        val DRAWER_ICON_SIZE = intPreferencesKey("drawer_icon_size_dp")
        val LABEL_SIZE = stringPreferencesKey("label_size")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val ICON_LOOK = stringPreferencesKey("icon_look")
        /** A switch until icons got styles. Read once more for those who had it on. */
        val THEMED_ICONS = booleanPreferencesKey("themed_icons")
        val FOLDER_PREVIEW = stringPreferencesKey("folder_preview")
        val FOLDER_FILL = stringPreferencesKey("folder_fill")
        val NOTIFICATION_DOTS = stringPreferencesKey("notification_dots")
        val LABEL_COLOR = stringPreferencesKey("label_color")
        val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
        val PAGE_EFFECT = stringPreferencesKey("page_effect")
        val SWIPE_UP = stringPreferencesKey("gesture_swipe_up")
        val SWIPE_DOWN = stringPreferencesKey("gesture_swipe_down")
        val DOUBLE_TAP = stringPreferencesKey("gesture_double_tap")
        val PINCH_IN = stringPreferencesKey("gesture_pinch_in")
        val PINCH_OUT = stringPreferencesKey("gesture_pinch_out")
        val TWO_UP = stringPreferencesKey("gesture_two_up")
        val TWO_DOWN = stringPreferencesKey("gesture_two_down")
        val HOME_BUTTON = stringPreferencesKey("home_button_action")
        val GESTURE_APPS = stringPreferencesKey("gesture_apps")
        // _v2: older builds saved vermilion for everyone, which would hide the new wallpaper colours.
        val ACCENT = stringPreferencesKey("accent_v2")
        val OLD_ACCENT = stringPreferencesKey("accent")
        val FONT = stringPreferencesKey("font")
        /** Until [FONT] there was only a choice for app names. Its serif becomes the serif for everything. */
        val OLD_LABEL_FONT = stringPreferencesKey("label_font")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val WALLPAPER_DIM = intPreferencesKey("wallpaper_dim")
        val MINDFUL_APPS = stringSetPreferencesKey("mindful_apps")
        val MINDFUL_SECONDS = intPreferencesKey("mindful_seconds")
        val MINDFUL_DAILY_LIMIT = intPreferencesKey("mindful_daily_limit")
        val NOTCH_TAPS = booleanPreferencesKey("gesture_notch_screenshot")
        val NOTCH_SINGLE = stringPreferencesKey("notch_single_tap")
        val NOTCH_DOUBLE = stringPreferencesKey("notch_double_tap")
        val NOTCH_TRIPLE = stringPreferencesKey("notch_triple_tap")
        val SECOND_DOCK = booleanPreferencesKey("second_dock")
        val FREE_ICONS = booleanPreferencesKey("free_icons")
        val EDGE_LEFT = stringPreferencesKey("gesture_edge_left")
        val EDGE_RIGHT = stringPreferencesKey("gesture_edge_right")
        val MY_THEMES = stringPreferencesKey("my_themes")
        val HEADPHONE_MUSIC = booleanPreferencesKey("headphone_music")
        val HEADPHONE_APPS = stringSetPreferencesKey("headphone_apps")
        /** Written by v1's theme setting, which is gone. Removed on the next save. */
        val LEGACY_THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settings: Flow<LauncherSettings> = store.data.map(::read)

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        store.edit { p ->
            // Read inside the transaction so concurrent updates don't overwrite each other.
            val next = transform(read(p))
            p[Keys.GRID_COLUMNS] = next.gridColumns
            p[Keys.GRID_ROWS] = next.gridRows
            p[Keys.DOCK_SLOTS] = next.dockSlots
            p[Keys.EDGE_PADDING] = next.edgePadding.name
            p[Keys.SHOW_HOME_LABELS] = next.showHomeLabels
            p[Keys.HOME_SEARCH_BAR] = next.homeSearchBar
            p[Keys.HOME_BAR_POSITION] = next.homeBarPosition.name
            p[Keys.HOME_BAR_HEIGHT] = next.homeBarHeight
            Keys.RETIRED.forEach { p.remove(it) }
            p[Keys.HOME_BAR_MONO] = next.homeBarMono
            p[Keys.HOME_BAR_STYLE] = next.homeBarStyle.name
            p[Keys.HOME_BAR_TAP] = next.homeBarTap.name
            p[Keys.HOME_BAR_BUTTONS] = LauncherSettings.encodeBarButtons(next.homeBarButtons)
            p[Keys.HOME_BAR_OPACITY] = next.homeBarOpacity
            p[Keys.LOOP_PAGES] = next.loopPages
            p[Keys.HOME_PAGE] = next.homePage
            p[Keys.LOCK_LAYOUT] = next.lockLayout
            p[Keys.PRIVATE_TAB] = next.privateTab
            p[Keys.PRIVATE_LOCK] = next.privateLock
            p[Keys.DOCK_BACKGROUND] = next.dockBackground.name
            p[Keys.DOCK_LABELS] = next.showDockLabels
            p[Keys.PAGE_INDICATOR] = next.showPageIndicator
            p[Keys.DRAWER_COLUMNS] = next.drawerColumns
            p[Keys.DRAWER_SORT] = next.drawerSort.name
            p[Keys.DRAWER_STYLE] = next.drawerStyle.name
            p[Keys.DRAWER_BACKGROUND] = next.drawerBackground.name
            p[Keys.DRAWER_OPACITY] = next.drawerOpacity
            p[Keys.DRAWER_LABELS] = next.drawerLabels
            p[Keys.DRAWER_TINT] = next.drawerTint.name
            p[Keys.DRAWER_SUGGESTED] = next.drawerSuggested.name
            p[Keys.DRAWER_ANIMATION] = next.drawerAnimation.name
            p[Keys.DRAWER_FOLDERS] = AppGroup.encode(next.drawerFolders)
            p[Keys.DRAWER_TABS] = AppGroup.encode(next.drawerTabs)
            p[Keys.SEARCH_BAR_POSITION] = next.searchBarPosition.name
            p[Keys.AUTO_OPEN_KEYBOARD] = next.autoOpenKeyboard
            p[Keys.WEB_SEARCH_FALLBACK] = next.webSearchFallback
            p[Keys.HIDDEN_APPS] = next.hiddenApps
            p[Keys.PINNED_APPS] = next.pinnedApps.joinToString("\n")
            p[Keys.DRAWER_CATEGORIES] = next.drawerCategories
            p[Keys.SEARCH_CONTACTS] = next.searchContacts
            p[Keys.SEARCH_CALENDAR] = next.searchCalendar
            p[Keys.SEARCH_WIKIPEDIA] = next.searchWikipedia
            p[Keys.WEB_ENGINE] = next.webEngine.name
            p[Keys.SEARCH_HISTORY] = next.searchHistory
            p[Keys.ICON_SIZE] = next.iconSizeDp
            next.drawerIconSizeDp?.let { p[Keys.DRAWER_ICON_SIZE] = it } ?: p.remove(Keys.DRAWER_ICON_SIZE)
            p[Keys.LABEL_SIZE] = next.labelSize.name
            p[Keys.ICON_PACK] = next.iconPack
            p[Keys.ICON_SHAPE] = next.iconShape.name
            p[Keys.ICON_LOOK] = next.iconLook.name
            p.remove(Keys.THEMED_ICONS)
            p[Keys.FOLDER_PREVIEW] = next.folderPreview.name
            p[Keys.FOLDER_FILL] = next.folderFill.name
            p[Keys.NOTIFICATION_DOTS] = next.notificationDots.name
            p[Keys.LABEL_COLOR] = next.labelColor.name
            p[Keys.ANIMATION_SPEED] = next.animationSpeed.name
            p[Keys.PAGE_EFFECT] = next.pageEffect.name
            p[Keys.SWIPE_UP] = next.swipeUpAction.name
            p[Keys.SWIPE_DOWN] = next.swipeDownAction.name
            p[Keys.DOUBLE_TAP] = next.doubleTapAction.name
            p[Keys.PINCH_IN] = next.pinchInAction.name
            p[Keys.PINCH_OUT] = next.pinchOutAction.name
            p[Keys.TWO_UP] = next.twoFingerUpAction.name
            p[Keys.TWO_DOWN] = next.twoFingerDownAction.name
            p[Keys.HOME_BUTTON] = next.homeButtonAction.name
            p[Keys.GESTURE_APPS] = next.gestureApps.entries.joinToString("\n") { "${it.key.name}=${it.value}" }
            p[Keys.ACCENT] = next.accent.name
            p[Keys.FONT] = next.font.name
            p[Keys.HIDE_STATUS_BAR] = next.hideStatusBar
            p[Keys.WALLPAPER_DIM] = next.wallpaperDim
            p[Keys.MINDFUL_APPS] = next.mindfulApps
            p[Keys.MINDFUL_SECONDS] = next.mindfulSeconds
            p[Keys.MINDFUL_DAILY_LIMIT] = next.mindfulDailyLimit
            p[Keys.NOTCH_TAPS] = next.notchTaps
            p[Keys.NOTCH_SINGLE] = next.notchSingleTap.name
            p[Keys.NOTCH_DOUBLE] = next.notchDoubleTap.name
            p[Keys.NOTCH_TRIPLE] = next.notchTripleTap.name
            p[Keys.SECOND_DOCK] = next.secondDock
            p[Keys.FREE_ICONS] = next.freeIcons
            p[Keys.EDGE_LEFT] = next.edgeLeftAction.name
            p[Keys.EDGE_RIGHT] = next.edgeRightAction.name
            p[Keys.MY_THEMES] = MyTheme.encode(next.myThemes)
            p[Keys.HEADPHONE_MUSIC] = next.headphoneMusic
            p[Keys.HEADPHONE_APPS] = next.headphoneApps
            p.remove(Keys.LEGACY_THEME_MODE)
        }
    }

    private fun read(p: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            secondDock = p[Keys.SECOND_DOCK] ?: d.secondDock,
            freeIcons = p[Keys.FREE_ICONS] ?: d.freeIcons,
            edgeLeftAction = enumOrDefault(p[Keys.EDGE_LEFT], d.edgeLeftAction),
            edgeRightAction = enumOrDefault(p[Keys.EDGE_RIGHT], d.edgeRightAction),
            myThemes = MyTheme.decode(p[Keys.MY_THEMES]),
            headphoneMusic = p[Keys.HEADPHONE_MUSIC] ?: d.headphoneMusic,
            headphoneApps = p[Keys.HEADPHONE_APPS] ?: d.headphoneApps,
            gridColumns = (p[Keys.GRID_COLUMNS] ?: d.gridColumns).coerceIn(LauncherSettings.COLUMNS_RANGE),
            gridRows = (p[Keys.GRID_ROWS] ?: d.gridRows).coerceIn(LauncherSettings.ROWS_RANGE),
            dockSlots = (p[Keys.DOCK_SLOTS] ?: d.dockSlots).coerceIn(LauncherSettings.DOCK_RANGE),
            edgePadding = enumOrDefault(p[Keys.EDGE_PADDING], d.edgePadding),
            showHomeLabels = p[Keys.SHOW_HOME_LABELS] ?: d.showHomeLabels,
            homeSearchBar = p[Keys.HOME_SEARCH_BAR] ?: d.homeSearchBar,
            homeBarPosition = enumOrDefault(p[Keys.HOME_BAR_POSITION], d.homeBarPosition),
            homeBarHeight = (p[Keys.HOME_BAR_HEIGHT] ?: d.homeBarHeight).coerceIn(LauncherSettings.BAR_HEIGHT_RANGE),
            homeBarMono = p[Keys.HOME_BAR_MONO] ?: d.homeBarMono,
            homeBarStyle = enumOrDefault(p[Keys.HOME_BAR_STYLE], d.homeBarStyle),
            homeBarTap = enumOrDefault(p[Keys.HOME_BAR_TAP], d.homeBarTap),
            homeBarButtons = LauncherSettings.decodeBarButtons(p[Keys.HOME_BAR_BUTTONS]),
            homeBarOpacity = (p[Keys.HOME_BAR_OPACITY] ?: d.homeBarOpacity).coerceIn(LauncherSettings.BAR_OPACITY_RANGE),
            loopPages = p[Keys.LOOP_PAGES] ?: d.loopPages,
            homePage = (p[Keys.HOME_PAGE] ?: d.homePage).coerceAtLeast(0),
            lockLayout = p[Keys.LOCK_LAYOUT] ?: d.lockLayout,
            privateTab = p[Keys.PRIVATE_TAB] ?: d.privateTab,
            privateLock = p[Keys.PRIVATE_LOCK] ?: d.privateLock,
            dockBackground = enumOrDefault(p[Keys.DOCK_BACKGROUND], d.dockBackground),
            showDockLabels = p[Keys.DOCK_LABELS] ?: d.showDockLabels,
            showPageIndicator = p[Keys.PAGE_INDICATOR] ?: d.showPageIndicator,
            drawerColumns = (p[Keys.DRAWER_COLUMNS] ?: d.drawerColumns).coerceIn(LauncherSettings.DRAWER_COLUMNS_RANGE),
            drawerSort = enumOrDefault(p[Keys.DRAWER_SORT], d.drawerSort),
            drawerStyle = enumOrDefault(p[Keys.DRAWER_STYLE], d.drawerStyle),
            drawerBackground = enumOrDefault(p[Keys.DRAWER_BACKGROUND], d.drawerBackground),
            drawerOpacity = (p[Keys.DRAWER_OPACITY] ?: d.drawerOpacity).coerceIn(LauncherSettings.DRAWER_OPACITY_RANGE),
            drawerLabels = p[Keys.DRAWER_LABELS] ?: d.drawerLabels,
            drawerTint = enumOrDefault(p[Keys.DRAWER_TINT], d.drawerTint),
            drawerSuggested = enumOrDefault(p[Keys.DRAWER_SUGGESTED], d.drawerSuggested),
            drawerAnimation = enumOrDefault(p[Keys.DRAWER_ANIMATION], d.drawerAnimation),
            drawerFolders = AppGroup.decode(p[Keys.DRAWER_FOLDERS]),
            drawerTabs = AppGroup.decode(p[Keys.DRAWER_TABS]),
            searchBarPosition = enumOrDefault(p[Keys.SEARCH_BAR_POSITION], d.searchBarPosition),
            autoOpenKeyboard = p[Keys.AUTO_OPEN_KEYBOARD] ?: d.autoOpenKeyboard,
            webSearchFallback = p[Keys.WEB_SEARCH_FALLBACK] ?: d.webSearchFallback,
            hiddenApps = p[Keys.HIDDEN_APPS] ?: d.hiddenApps,
            pinnedApps = p[Keys.PINNED_APPS]?.split("\n")?.filter { it.isNotBlank() } ?: d.pinnedApps,
            drawerCategories = p[Keys.DRAWER_CATEGORIES] ?: d.drawerCategories,
            searchContacts = p[Keys.SEARCH_CONTACTS] ?: d.searchContacts,
            searchCalendar = p[Keys.SEARCH_CALENDAR] ?: d.searchCalendar,
            searchWikipedia = p[Keys.SEARCH_WIKIPEDIA] ?: d.searchWikipedia,
            webEngine = enumOrDefault(p[Keys.WEB_ENGINE], d.webEngine),
            searchHistory = p[Keys.SEARCH_HISTORY] ?: d.searchHistory,
            iconSizeDp = (p[Keys.ICON_SIZE] ?: d.iconSizeDp).coerceIn(LauncherSettings.ICON_SIZE_RANGE),
            drawerIconSizeDp = p[Keys.DRAWER_ICON_SIZE]?.coerceIn(LauncherSettings.ICON_SIZE_RANGE),
            labelSize = enumOrDefault(p[Keys.LABEL_SIZE], d.labelSize),
            iconPack = p[Keys.ICON_PACK] ?: d.iconPack,
            iconShape = enumOrDefault(p[Keys.ICON_SHAPE], d.iconShape),
            iconLook = enumOrDefault(p[Keys.ICON_LOOK], if (p[Keys.THEMED_ICONS] == true) IconLook.WALLPAPER else d.iconLook),
            folderPreview = enumOrDefault(p[Keys.FOLDER_PREVIEW], d.folderPreview),
            folderFill = enumOrDefault(p[Keys.FOLDER_FILL], d.folderFill),
            notificationDots = enumOrDefault(p[Keys.NOTIFICATION_DOTS], d.notificationDots),
            labelColor = enumOrDefault(p[Keys.LABEL_COLOR], d.labelColor),
            animationSpeed = enumOrDefault(p[Keys.ANIMATION_SPEED], d.animationSpeed),
            pageEffect = enumOrDefault(p[Keys.PAGE_EFFECT], d.pageEffect),
            swipeUpAction = enumOrDefault(p[Keys.SWIPE_UP], d.swipeUpAction),
            swipeDownAction = enumOrDefault(p[Keys.SWIPE_DOWN], d.swipeDownAction),
            doubleTapAction = enumOrDefault(p[Keys.DOUBLE_TAP], d.doubleTapAction),
            pinchInAction = enumOrDefault(p[Keys.PINCH_IN], d.pinchInAction),
            pinchOutAction = enumOrDefault(p[Keys.PINCH_OUT], d.pinchOutAction),
            twoFingerUpAction = enumOrDefault(p[Keys.TWO_UP], d.twoFingerUpAction),
            twoFingerDownAction = enumOrDefault(p[Keys.TWO_DOWN], d.twoFingerDownAction),
            homeButtonAction = enumOrDefault(p[Keys.HOME_BUTTON], d.homeButtonAction),
            gestureApps = p[Keys.GESTURE_APPS]?.split("\n")?.mapNotNull { line ->
                val g = Gesture.entries.firstOrNull { it.name == line.substringBefore('=') } ?: return@mapNotNull null
                val key = line.substringAfter('=', "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                g to key
            }?.toMap() ?: d.gestureApps,
            accent = enumOrDefault(p[Keys.ACCENT] ?: p[Keys.OLD_ACCENT]?.takeIf { it != Accent.VERMILION.name }, d.accent),
            font = enumOrDefault(p[Keys.FONT], if (p[Keys.OLD_LABEL_FONT] == "MINCHO") AppFont.LITERATA else d.font),
            hideStatusBar = p[Keys.HIDE_STATUS_BAR] ?: d.hideStatusBar,
            wallpaperDim = (p[Keys.WALLPAPER_DIM] ?: d.wallpaperDim).coerceIn(0, 60),
            mindfulApps = p[Keys.MINDFUL_APPS] ?: d.mindfulApps,
            mindfulSeconds = (p[Keys.MINDFUL_SECONDS] ?: d.mindfulSeconds).takeIf { it in LauncherSettings.MINDFUL_SECONDS } ?: d.mindfulSeconds,
            mindfulDailyLimit = (p[Keys.MINDFUL_DAILY_LIMIT] ?: d.mindfulDailyLimit).takeIf { it in LauncherSettings.MINDFUL_LIMITS } ?: d.mindfulDailyLimit,
            notchTaps = p[Keys.NOTCH_TAPS] ?: d.notchTaps,
            notchSingleTap = enumOrDefault(p[Keys.NOTCH_SINGLE], d.notchSingleTap),
            notchDoubleTap = enumOrDefault(p[Keys.NOTCH_DOUBLE], d.notchDoubleTap),
            notchTripleTap = enumOrDefault(p[Keys.NOTCH_TRIPLE], d.notchTripleTap),
        )
    }

    /** Every stored setting as JSON, for backups. Values keep their type so they restore exactly. */
    suspend fun exportJson(): org.json.JSONObject {
        val out = org.json.JSONObject()
        store.data.first().asMap().forEach { (k, v) ->
            val typed = when (v) {
                is Boolean -> org.json.JSONObject().put("b", v)
                is Int -> org.json.JSONObject().put("i", v)
                is Long -> org.json.JSONObject().put("l", v)
                is Float -> org.json.JSONObject().put("f", v.toDouble())
                is String -> org.json.JSONObject().put("s", v)
                is Set<*> -> org.json.JSONObject().put("ss", org.json.JSONArray(v.map { it.toString() }))
                else -> null
            }
            if (typed != null) out.put(k.name, typed)
        }
        return out
    }

    /** Overlays the grid of a foreign import on the current settings. */
    internal suspend fun exportForImportedGrid(columns: Int, rows: Int, dock: Int, pack: String?): org.json.JSONObject =
        exportJson().apply {
            put(Keys.GRID_COLUMNS.name, org.json.JSONObject().put("i", columns))
            put(Keys.GRID_ROWS.name, org.json.JSONObject().put("i", rows))
            put(Keys.DOCK_SLOTS.name, org.json.JSONObject().put("i", dock))
            if (pack != null) put(Keys.ICON_PACK.name, org.json.JSONObject().put("s", pack))
        }

    internal fun previewImport(json: org.json.JSONObject): LauncherSettings = read(importPreferences(json))

    /** Replaces every setting. Invalid values from older or damaged backups fall back to defaults. */
    suspend fun importJson(json: org.json.JSONObject) {
        val replacement = importPreferences(json)
        store.updateData { replacement }
    }

    private fun importPreferences(json: org.json.JSONObject): Preferences = mutablePreferencesOf().apply {
        json.keys().forEach { name ->
            val value = json.optJSONObject(name) ?: return@forEach
            runCatching {
                val one = mutablePreferencesOf()
                put(one, name, value)
                read(one) // Checks the type before it can reach the real preferences.
                put(this, name, value)
            }.onFailure { android.util.Log.w("KirieSettings", "Left out $name", it) }
        }
    }

    private fun put(p: MutablePreferences, name: String, o: org.json.JSONObject) {
        when {
            o.has("b") -> p[booleanPreferencesKey(name)] = o.getBoolean("b")
            o.has("i") -> p[intPreferencesKey(name)] = o.getInt("i")
            o.has("l") -> p[androidx.datastore.preferences.core.longPreferencesKey(name)] = o.getLong("l")
            o.has("f") -> p[androidx.datastore.preferences.core.floatPreferencesKey(name)] = o.getDouble("f").toFloat()
            o.has("s") -> p[stringPreferencesKey(name)] = o.getString("s")
            o.has("ss") -> {
                val arr = o.getJSONArray("ss")
                p[stringSetPreferencesKey(name)] = (0 until arr.length()).map { arr.getString(it) }.toSet()
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
