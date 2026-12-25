package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings

/** Changes the settings: the lambda gets the current ones and returns the new ones. */
internal typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** The picture over a topic. Topics with the same [key] share one, which then stays put between them. */
internal class TopicPreview(
    val key: String,
    /** Gets what goes to another topic of the tab, by its id. */
    val content: @Composable (goTo: (String) -> Unit) -> Unit,
)

/** One subject: a chip on its tab, and the few controls that show while it is chosen. */
internal class SettingsTopic(
    /** Unique among all tabs. */
    val id: String,
    val title: String,
    val icon: ImageVector,
    val preview: TopicPreview? = null,
    val content: @Composable () -> Unit,
)

internal class SettingsTab(val label: TabLabel, val topics: List<SettingsTopic>)

/** "1 app", "3 apps". */
internal fun counted(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

/** Everything in settings: four tabs of topics. */
internal fun settingsTabs(s: LauncherSettings, onChange: Change, actions: SettingsActions, apps: List<AppInfo>): List<SettingsTab> {
    val grid = TopicPreview("grid") { goTo -> HomeGridPreview(s, apps, goTo) }
    val home = TopicPreview("home") { goTo -> HomePreview(s, apps, goTo) }
    val drawer = TopicPreview("drawer") { DrawerPreview(s, apps) }
    return listOf(
        SettingsTab(
            TabLabel("Home", "Home screen", Icons.Rounded.Home),
            listOf(
                SettingsTopic("grid", "Grid", Icons.Rounded.GridView, grid) { GridTopic(s, onChange) },
                SettingsTopic("dock", "Dock", Icons.Rounded.Dock, home) { DockTopic(s, onChange) },
                SettingsTopic("bar", "Search bar", Icons.Rounded.Search, home) { SearchBarTopic(s, onChange) },
                SettingsTopic("icons", "Icons", Icons.Rounded.Category, home) { IconsTopic(s, onChange) },
                SettingsTopic("labels", "Labels", Icons.Rounded.TextFields, home) { LabelsTopic(s, onChange) },
                SettingsTopic("widgets", "Widgets", Icons.Rounded.Widgets) { WidgetsTopic(actions) },
            ),
        ),
        SettingsTab(
            TabLabel("Drawer", "App drawer", Icons.Rounded.Apps),
            listOf(
                SettingsTopic("drawer-layout", "Layout", Icons.Rounded.GridView, drawer) { DrawerLayoutTopic(s, onChange) },
                SettingsTopic("drawer-background", "Background", Icons.Rounded.Layers, drawer) { DrawerBackgroundTopic(s, onChange) },
                SettingsTopic("drawer-search", "Search", Icons.Rounded.Search, drawer) { SearchTopic(s, onChange, actions) },
                SettingsTopic("drawer-tabs", "Tabs", Icons.Rounded.Tab, drawer) { DrawerTabsTopic(s, onChange, apps) },
                SettingsTopic("drawer-hidden", "Hidden apps", Icons.Rounded.VisibilityOff) { HiddenAppsTopic(s, onChange, apps) },
            ),
        ),
        SettingsTab(
            TabLabel("Gestures", "Gestures", Icons.Rounded.Gesture),
            listOf(
                SettingsTopic("gestures", "On the home screen", Icons.Rounded.Swipe) { SwipesTopic(s, onChange, apps) },
                SettingsTopic("notch", "Notch taps", Icons.Rounded.Smartphone) { NotchTopic(s, onChange) },
            ),
        ),
        SettingsTab(
            TabLabel("Extras", "Extras", Icons.Rounded.Tune),
            listOf(
                SettingsTopic("theme", "Theme", Icons.Rounded.Palette) { ThemeTopic(s, onChange) },
                SettingsTopic("wallpaper", "Wallpaper", Icons.Rounded.Wallpaper, TopicPreview("wallpaper") { WallpaperPreview(s, apps) }) { WallpaperTopic(s, onChange) },
                SettingsTopic("weather", "Weather", Icons.Rounded.WbSunny) { WeatherTopic() },
                SettingsTopic("mindful", "Mindful pause", Icons.Rounded.SelfImprovement, TopicPreview("mindful") { MindfulPreview(s, apps) }) { MindfulTopic(s, onChange, apps) },
                SettingsTopic("backup", "Backup", Icons.Rounded.SettingsBackupRestore) { BackupTopic(actions) },
            ),
        ),
    )
}
