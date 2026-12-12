package dev.kirie.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** What a home-screen gesture does. More actions (open an app, lock screen, …) can be added here. */
enum class GestureAction { NONE, OPEN_DRAWER, NOTIFICATIONS, KIRIE_SETTINGS }

/**
 * Every user-facing customisation lives here. To add a setting: add a field with a
 * default, a key in [SettingsRepository.Keys], and read/write it in the repository.
 */
data class LauncherSettings(
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val dockSlots: Int = 5,
    val iconSizeDp: Int = 56,
    val showHomeLabels: Boolean = true,
    val drawerColumns: Int = 4,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val swipeUpAction: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownAction: GestureAction = GestureAction.NOTIFICATIONS,
) {
    companion object {
        val COLUMNS_RANGE = 3..7
        val ROWS_RANGE = 3..8
        val DOCK_RANGE = 0..7
        val ICON_SIZE_RANGE = 40..72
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
        val ICON_SIZE = intPreferencesKey("icon_size_dp")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SWIPE_UP = stringPreferencesKey("gesture_swipe_up")
        val SWIPE_DOWN = stringPreferencesKey("gesture_swipe_down")
    }

    val settings: Flow<LauncherSettings> = store.data.map(::read)

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        store.edit { p ->
            // Read inside the transaction so concurrent updates don't overwrite each other.
            val current = read(p)
            val next = transform(current)
            p[Keys.GRID_COLUMNS] = next.gridColumns
            p[Keys.GRID_ROWS] = next.gridRows
            p[Keys.DOCK_SLOTS] = next.dockSlots
            p[Keys.ICON_SIZE] = next.iconSizeDp
            p[Keys.SHOW_HOME_LABELS] = next.showHomeLabels
            p[Keys.DRAWER_COLUMNS] = next.drawerColumns
            p[Keys.THEME_MODE] = next.themeMode.name
            p[Keys.SWIPE_UP] = next.swipeUpAction.name
            p[Keys.SWIPE_DOWN] = next.swipeDownAction.name
        }
    }

    private fun read(p: Preferences): LauncherSettings {
        val d = LauncherSettings()
        return LauncherSettings(
            gridColumns = (p[Keys.GRID_COLUMNS] ?: d.gridColumns).coerceIn(LauncherSettings.COLUMNS_RANGE),
            gridRows = (p[Keys.GRID_ROWS] ?: d.gridRows).coerceIn(LauncherSettings.ROWS_RANGE),
            dockSlots = (p[Keys.DOCK_SLOTS] ?: d.dockSlots).coerceIn(LauncherSettings.DOCK_RANGE),
            iconSizeDp = (p[Keys.ICON_SIZE] ?: d.iconSizeDp).coerceIn(LauncherSettings.ICON_SIZE_RANGE),
            showHomeLabels = p[Keys.SHOW_HOME_LABELS] ?: d.showHomeLabels,
            drawerColumns = (p[Keys.DRAWER_COLUMNS] ?: d.drawerColumns).coerceIn(LauncherSettings.DRAWER_COLUMNS_RANGE),
            themeMode = enumOrDefault(p[Keys.THEME_MODE], d.themeMode),
            swipeUpAction = enumOrDefault(p[Keys.SWIPE_UP], d.swipeUpAction),
            swipeDownAction = enumOrDefault(p[Keys.SWIPE_DOWN], d.swipeDownAction),
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default
}
