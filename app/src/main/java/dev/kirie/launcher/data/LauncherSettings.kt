package dev.kirie.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What a home-screen gesture does. More actions (open an app, lock screen, …) can be added here. */
enum class GestureAction { NONE, OPEN_DRAWER, NOTIFICATIONS, KIRIE_SETTINGS }

/** Space between the home grid and the screen's left and right edges. */
enum class EdgePadding(val dp: Int) { NONE(0), SMALL(8), MEDIUM(16), LARGE(28) }

/** What sits behind the dock icons. */
enum class DockBackground { NONE, PAPER, TRANSLUCENT }

/** Order of apps in the drawer. */
enum class DrawerSort { A_TO_Z, MOST_USED, RECENT, NEWEST }

/** Where web searches from the drawer go. SYSTEM hands the query to the phone's own search app. */
enum class WebEngine(val label: String, val url: String?) {
    SYSTEM("Phone default", null),
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com/search?q="),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q="),
    BRAVE("Brave", "https://search.brave.com/search?q="),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q="),
    KAGI("Kagi", "https://kagi.com/search?q="),
}

/** Icons in a grid, or one app per row with its name beside it. */
enum class DrawerStyle { GRID, LIST }

/** The drawer's sheet: opaque paper, or paper you can see the wallpaper through. */
enum class DrawerBackground { PAPER, TRANSLUCENT }

enum class SearchBarPosition { TOP, BOTTOM }

enum class LabelSize(val sp: Int) { SMALL(11), MEDIUM(12), LARGE(14) }

/** The outline icons are cut to. SYSTEM keeps the phone's own shape. */
enum class IconShape { SYSTEM, CIRCLE, SQUIRCLE, ROUNDED, SQUARE, TEARDROP }

/** Notification badges on app icons. */
enum class DotStyle { OFF, DOT, COUNT }

/** Colour of icon labels on the wallpaper. */
enum class LabelColor(val argb: Long) { WHITE(0xFFFFFFFF), WASHI(0xFFF3EBDD), INK(0xFF1F2A2F), VERMILION(0xFFE07A5F) }

/** Scales how long Kirie's own animations (drawer, settings) take. */
enum class AnimationSpeed(val factor: Float) { RELAXED(1.5f), NORMAL(1f), BRISK(0.6f) }

/** How home pages move while you swipe between them. */
enum class PageEffect { SLIDE, FOLD, FADE }

/**
 * Every user-facing customisation lives here. To add a setting: add a field with a
 * default, a key in [SettingsRepository.Keys], and read/write it in the repository.
 *
 * Kirie has no theme setting: its own surfaces follow the system's light or dark mode.
 */
data class LauncherSettings(
    // Home screen
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val dockSlots: Int = 5,
    val edgePadding: EdgePadding = EdgePadding.SMALL,
    val showHomeLabels: Boolean = true,
    val homeSearchBar: Boolean = false,
    val lockLayout: Boolean = false,
    val dockBackground: DockBackground = DockBackground.TRANSLUCENT,
    val dockDivider: Boolean = false,
    val showDockLabels: Boolean = false,
    val showPageIndicator: Boolean = true,
    // App drawer
    val drawerColumns: Int = 4,
    val drawerSort: DrawerSort = DrawerSort.A_TO_Z,
    val drawerStyle: DrawerStyle = DrawerStyle.GRID,
    val drawerBackground: DrawerBackground = DrawerBackground.PAPER,
    val searchBarPosition: SearchBarPosition = SearchBarPosition.TOP,
    val autoOpenKeyboard: Boolean = false,
    val webSearchFallback: Boolean = false,
    /** Apps left out of the drawer and search (they stay installed and can stay on home). */
    val hiddenApps: Set<String> = emptySet(),
    /** Apps pinned to the top of the drawer, in order. */
    val pinnedApps: List<String> = emptyList(),
    val drawerCategories: Boolean = true,
    val drawerScrubber: Boolean = true,
    // Search
    val searchCalculator: Boolean = true,
    val searchContacts: Boolean = false,
    val searchSettings: Boolean = true,
    val searchShortcuts: Boolean = true,
    val searchQuickActions: Boolean = true,
    val webEngine: WebEngine = WebEngine.SYSTEM,
    val searchHistory: Boolean = true,
    // Look & feel
    val iconSizeDp: Int = 56,
    val labelSize: LabelSize = LabelSize.MEDIUM,
    // Icons
    /** Package of the chosen icon pack, or "" for the apps' own icons. */
    val iconPack: String = "",
    val iconShape: IconShape = IconShape.SYSTEM,
    val themedIcons: Boolean = false,
    val notificationDots: DotStyle = DotStyle.DOT,
    val labelColor: LabelColor = LabelColor.WHITE,
    val labelShadow: Boolean = true,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val pageEffect: PageEffect = PageEffect.SLIDE,
    val swipeUpAction: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.NOTIFICATIONS,
    val doubleTapAction: GestureAction = GestureAction.NONE,
    /** Double-tap the notch (camera cutout) to take a screenshot in any app. Needs Kirie's accessibility service. */
    val notchScreenshot: Boolean = false,
) {
    companion object {
        val COLUMNS_RANGE = 3..7
        val ROWS_RANGE = 3..8
        val DOCK_RANGE = 0..7
        val ICON_SIZE_RANGE = 40..72
        const val ICON_SIZE_STEP = 4
        val DRAWER_COLUMNS_RANGE = 3..6
    }
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val DOCK_SLOTS = intPreferencesKey("dock_slots")
        val EDGE_PADDING = stringPreferencesKey("edge_padding")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val HOME_SEARCH_BAR = booleanPreferencesKey("home_search_bar")
        val LOCK_LAYOUT = booleanPreferencesKey("lock_layout")
        val DOCK_BACKGROUND = stringPreferencesKey("dock_background")
        val DOCK_DIVIDER = booleanPreferencesKey("dock_divider")
        val DOCK_LABELS = booleanPreferencesKey("dock_labels")
        val PAGE_INDICATOR = booleanPreferencesKey("page_indicator")
        val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val DRAWER_SORT = stringPreferencesKey("drawer_sort")
        val DRAWER_STYLE = stringPreferencesKey("drawer_style")
        val DRAWER_BACKGROUND = stringPreferencesKey("drawer_background")
        val SEARCH_BAR_POSITION = stringPreferencesKey("search_bar_position")
        val AUTO_OPEN_KEYBOARD = booleanPreferencesKey("auto_open_keyboard")
        val WEB_SEARCH_FALLBACK = booleanPreferencesKey("web_search_fallback")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val PINNED_APPS = stringPreferencesKey("pinned_apps")
        val DRAWER_CATEGORIES = booleanPreferencesKey("drawer_categories")
        val DRAWER_SCRUBBER = booleanPreferencesKey("drawer_scrubber")
        val SEARCH_CALCULATOR = booleanPreferencesKey("search_calculator")
        val SEARCH_CONTACTS = booleanPreferencesKey("search_contacts")
        val SEARCH_SETTINGS = booleanPreferencesKey("search_settings")
        val SEARCH_SHORTCUTS = booleanPreferencesKey("search_shortcuts")
        val SEARCH_QUICK_ACTIONS = booleanPreferencesKey("search_quick_actions")
        val WEB_ENGINE = stringPreferencesKey("web_engine")
        val SEARCH_HISTORY = booleanPreferencesKey("search_history")
        val ICON_SIZE = intPreferencesKey("icon_size_dp")
        val LABEL_SIZE = stringPreferencesKey("label_size")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val THEMED_ICONS = booleanPreferencesKey("themed_icons")
        val NOTIFICATION_DOTS = stringPreferencesKey("notification_dots")
        val LABEL_COLOR = stringPreferencesKey("label_color")
        val LABEL_SHADOW = booleanPreferencesKey("label_shadow")
        val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
        val PAGE_EFFECT = stringPreferencesKey("page_effect")
        val SWIPE_UP = stringPreferencesKey("gesture_swipe_up")
        val SWIPE_DOWN = stringPreferencesKey("gesture_swipe_down")
        val DOUBLE_TAP = stringPreferencesKey("gesture_double_tap")
        val NOTCH_SCREENSHOT = booleanPreferencesKey("gesture_notch_screenshot")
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
            p[Keys.LOCK_LAYOUT] = next.lockLayout
            p[Keys.DOCK_BACKGROUND] = next.dockBackground.name
            p[Keys.DOCK_DIVIDER] = next.dockDivider
            p[Keys.DOCK_LABELS] = next.showDockLabels
            p[Keys.PAGE_INDICATOR] = next.showPageIndicator
            p[Keys.DRAWER_COLUMNS] = next.drawerColumns
            p[Keys.DRAWER_SORT] = next.drawerSort.name
            p[Keys.DRAWER_STYLE] = next.drawerStyle.name
            p[Keys.DRAWER_BACKGROUND] = next.drawerBackground.name
            p[Keys.SEARCH_BAR_POSITION] = next.searchBarPosition.name
            p[Keys.AUTO_OPEN_KEYBOARD] = next.autoOpenKeyboard
            p[Keys.WEB_SEARCH_FALLBACK] = next.webSearchFallback
            p[Keys.HIDDEN_APPS] = next.hiddenApps
            p[Keys.PINNED_APPS] = next.pinnedApps.joinToString("\n")
            p[Keys.DRAWER_CATEGORIES] = next.drawerCategories
            p[Keys.DRAWER_SCRUBBER] = next.drawerScrubber
            p[Keys.SEARCH_CALCULATOR] = next.searchCalculator
            p[Keys.SEARCH_CONTACTS] = next.searchContacts
            p[Keys.SEARCH_SETTINGS] = next.searchSettings
            p[Keys.SEARCH_SHORTCUTS] = next.searchShortcuts
            p[Keys.SEARCH_QUICK_ACTIONS] = next.searchQuickActions
            p[Keys.WEB_ENGINE] = next.webEngine.name
            p[Keys.SEARCH_HISTORY] = next.searchHistory
            p[Keys.ICON_SIZE] = next.iconSizeDp
            p[Keys.LABEL_SIZE] = next.labelSize.name
            p[Keys.ICON_PACK] = next.iconPack
            p[Keys.ICON_SHAPE] = next.iconShape.name
            p[Keys.THEMED_ICONS] = next.themedIcons
            p[Keys.NOTIFICATION_DOTS] = next.notificationDots.name
            p[Keys.LABEL_COLOR] = next.labelColor.name
            p[Keys.LABEL_SHADOW] = next.labelShadow
            p[Keys.ANIMATION_SPEED] = next.animationSpeed.name
            p[Keys.PAGE_EFFECT] = next.pageEffect.name
            p[Keys.SWIPE_UP] = next.swipeUpAction.name
            p[Keys.SWIPE_DOWN] = next.swipeDownAction.name
            p[Keys.DOUBLE_TAP] = next.doubleTapAction.name
            p[Keys.NOTCH_SCREENSHOT] = next.notchScreenshot
            p.remove(Keys.LEGACY_THEME_MODE)
        }
    }

    private fun read(p: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            gridColumns = (p[Keys.GRID_COLUMNS] ?: d.gridColumns).coerceIn(LauncherSettings.COLUMNS_RANGE),
            gridRows = (p[Keys.GRID_ROWS] ?: d.gridRows).coerceIn(LauncherSettings.ROWS_RANGE),
            dockSlots = (p[Keys.DOCK_SLOTS] ?: d.dockSlots).coerceIn(LauncherSettings.DOCK_RANGE),
            edgePadding = enumOrDefault(p[Keys.EDGE_PADDING], d.edgePadding),
            showHomeLabels = p[Keys.SHOW_HOME_LABELS] ?: d.showHomeLabels,
            homeSearchBar = p[Keys.HOME_SEARCH_BAR] ?: d.homeSearchBar,
            lockLayout = p[Keys.LOCK_LAYOUT] ?: d.lockLayout,
            dockBackground = enumOrDefault(p[Keys.DOCK_BACKGROUND], d.dockBackground),
            dockDivider = p[Keys.DOCK_DIVIDER] ?: d.dockDivider,
            showDockLabels = p[Keys.DOCK_LABELS] ?: d.showDockLabels,
            showPageIndicator = p[Keys.PAGE_INDICATOR] ?: d.showPageIndicator,
            drawerColumns = (p[Keys.DRAWER_COLUMNS] ?: d.drawerColumns).coerceIn(LauncherSettings.DRAWER_COLUMNS_RANGE),
            drawerSort = enumOrDefault(p[Keys.DRAWER_SORT], d.drawerSort),
            drawerStyle = enumOrDefault(p[Keys.DRAWER_STYLE], d.drawerStyle),
            drawerBackground = enumOrDefault(p[Keys.DRAWER_BACKGROUND], d.drawerBackground),
            searchBarPosition = enumOrDefault(p[Keys.SEARCH_BAR_POSITION], d.searchBarPosition),
            autoOpenKeyboard = p[Keys.AUTO_OPEN_KEYBOARD] ?: d.autoOpenKeyboard,
            webSearchFallback = p[Keys.WEB_SEARCH_FALLBACK] ?: d.webSearchFallback,
            hiddenApps = p[Keys.HIDDEN_APPS] ?: d.hiddenApps,
            pinnedApps = p[Keys.PINNED_APPS]?.split("\n")?.filter { it.isNotBlank() } ?: d.pinnedApps,
            drawerCategories = p[Keys.DRAWER_CATEGORIES] ?: d.drawerCategories,
            drawerScrubber = p[Keys.DRAWER_SCRUBBER] ?: d.drawerScrubber,
            searchCalculator = p[Keys.SEARCH_CALCULATOR] ?: d.searchCalculator,
            searchContacts = p[Keys.SEARCH_CONTACTS] ?: d.searchContacts,
            searchSettings = p[Keys.SEARCH_SETTINGS] ?: d.searchSettings,
            searchShortcuts = p[Keys.SEARCH_SHORTCUTS] ?: d.searchShortcuts,
            searchQuickActions = p[Keys.SEARCH_QUICK_ACTIONS] ?: d.searchQuickActions,
            webEngine = enumOrDefault(p[Keys.WEB_ENGINE], d.webEngine),
            searchHistory = p[Keys.SEARCH_HISTORY] ?: d.searchHistory,
            iconSizeDp = (p[Keys.ICON_SIZE] ?: d.iconSizeDp).coerceIn(LauncherSettings.ICON_SIZE_RANGE),
            labelSize = enumOrDefault(p[Keys.LABEL_SIZE], d.labelSize),
            iconPack = p[Keys.ICON_PACK] ?: d.iconPack,
            iconShape = enumOrDefault(p[Keys.ICON_SHAPE], d.iconShape),
            themedIcons = p[Keys.THEMED_ICONS] ?: d.themedIcons,
            notificationDots = enumOrDefault(p[Keys.NOTIFICATION_DOTS], d.notificationDots),
            labelColor = enumOrDefault(p[Keys.LABEL_COLOR], d.labelColor),
            labelShadow = p[Keys.LABEL_SHADOW] ?: d.labelShadow,
            animationSpeed = enumOrDefault(p[Keys.ANIMATION_SPEED], d.animationSpeed),
            pageEffect = enumOrDefault(p[Keys.PAGE_EFFECT], d.pageEffect),
            swipeUpAction = enumOrDefault(p[Keys.SWIPE_UP], d.swipeUpAction),
            swipeDownAction = enumOrDefault(p[Keys.SWIPE_DOWN], d.swipeDownAction),
            doubleTapAction = enumOrDefault(p[Keys.DOUBLE_TAP], d.doubleTapAction),
            notchScreenshot = p[Keys.NOTCH_SCREENSHOT] ?: d.notchScreenshot,
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
