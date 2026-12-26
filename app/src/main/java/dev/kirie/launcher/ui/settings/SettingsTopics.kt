package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BackHand
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Dock
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Pinch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.SwipeVertical
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.system.DefaultHome
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.weather.WeatherRepository

/** Changes the settings: the lambda gets the current ones and returns the new ones. */
internal typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** The picture on the phone. Pages with the same [key] share one, which then stays put between them. */
internal class TopicPreview(
    val key: String,
    /** Gets the id of the topic whose part to mark, and what goes to another topic of the tab. */
    val content: @Composable (ring: String?, goTo: (String) -> Unit) -> Unit,
)

/** One subject: an icon on its tab's front page, and the page with its few controls. */
internal class SettingsTopic(
    /** Unique among all tabs. A topic's second page is named after it: "bar/more". */
    val id: String,
    val title: String,
    val icon: ImageVector,
    val preview: TopicPreview? = null,
    /** The topic that leads here, for one that isn't on the front page itself. */
    val parent: String? = null,
    /** Does this instead of opening a page. */
    val onTile: (() -> Unit)? = null,
    val content: @Composable (open: (String) -> Unit) -> Unit = {},
)

internal class SettingsTab(
    val label: TabLabel,
    /** The picture on the front page. */
    val preview: TopicPreview?,
    val topics: List<SettingsTopic>,
    /** The front page, when it is not simply an icon for each topic. */
    val front: (@Composable (open: (String) -> Unit) -> Unit)? = null,
)

/** "1 app", "3 apps". */
internal fun counted(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

/** Everything in settings: four tabs of topics. */
internal fun settingsTabs(s: LauncherSettings, onChange: Change, actions: SettingsActions, apps: List<AppInfo>, usage: AppUsage = AppUsage()): List<SettingsTab> {
    val home = TopicPreview("home") { ring, goTo -> HomePreview(s, apps, ring, goTo) }
    val drawer = TopicPreview("drawer") { ring, _ -> DrawerPreview(s, apps, usage, ring) }
    val gestures = TopicPreview("gestures") { ring, _ -> GesturePreview(s, apps, ring) }
    val mindful = TopicPreview("mindful") { _, _ -> MindfulPreview(s, apps) }
    return listOf(
        SettingsTab(
            TabLabel("Home", "Home screen", Icons.Outlined.Home, Icons.Rounded.Home), home,
            listOf(
                SettingsTopic("grid", "Grid", Icons.Outlined.GridView, home) { open -> GridTopic(s, onChange, open) },
                SettingsTopic("grid/more", "Pages", Icons.Outlined.GridView, home, parent = "grid") { PagesTopic(s, onChange) },
                SettingsTopic("bar", "Search bar", Icons.Outlined.Search, home) { open -> SearchBarTopic(s, onChange, open) },
                SettingsTopic("bar/more", "Bar look", Icons.Outlined.Search, home, parent = "bar") { open -> BarLookTopic(s, onChange, open) },
                SettingsTopic("bar/tap", "Bar search", Icons.Outlined.Search, home, parent = "bar/more") { BarSearchTopic(s, onChange) },
                SettingsTopic("dock", "Dock", Icons.Outlined.Dock, home) { DockTopic(s, onChange) },
                SettingsTopic("icons", "Icons", Icons.Outlined.Category, home) { open -> IconsTopic(s, onChange, open) },
                SettingsTopic("icons/more", "Dots and folders", Icons.Outlined.Category, home, parent = "icons") { DotsAndFoldersTopic(s, onChange) },
                SettingsTopic("names", "Names", Icons.Outlined.TextFields, home) { NamesTopic(s, onChange) },
                SettingsTopic("widgets", "Widgets", Icons.Outlined.Widgets, onTile = actions.openWidgets) {
                    Section("Widgets") { ActionRow("Add a widget", onClick = actions.openWidgets) }
                },
            ),
        ),
        SettingsTab(
            TabLabel("Drawer", "App drawer", Icons.Outlined.Apps, Icons.Rounded.Apps), drawer,
            listOf(
                SettingsTopic("drawer-layout", "Layout", Icons.Outlined.GridView, drawer) { DrawerLayoutTopic(s, onChange) },
                SettingsTopic("drawer-background", "Background", Icons.Outlined.Opacity, drawer) { DrawerBackgroundTopic(s, onChange) },
                SettingsTopic("drawer-search", "Search", Icons.Outlined.Search, drawer) { open -> SearchTopic(s, onChange, open) },
                SettingsTopic("drawer-search/in", "Search in", Icons.Outlined.Search, drawer, parent = "drawer-search") { SearchInTopic(s, onChange, actions) },
                SettingsTopic("drawer-tabs", "Tabs", Icons.Outlined.Tab, drawer) { DrawerTabsTopic(s, onChange, apps) },
                SettingsTopic("drawer-suggested", "Suggested", Icons.Outlined.AutoAwesome, drawer) { SuggestedTopic(s, onChange) },
                SettingsTopic("drawer-hidden", "Hidden", Icons.Outlined.VisibilityOff, drawer) { HiddenAppsTopic(s, onChange, apps) },
            ),
        ),
        SettingsTab(
            TabLabel("Gestures", "Gestures", Icons.Outlined.Gesture, Icons.Rounded.Gesture), gestures,
            listOf(
                SettingsTopic("swipe", "Swipe", Icons.Outlined.SwipeVertical, gestures) { SwipeTopic(s, onChange, apps) },
                SettingsTopic("double-tap", "Double tap", Icons.Outlined.TouchApp, gestures) { GestureTopic("Double tap", listOf(Gesture.DOUBLE_TAP), s, onChange, apps) },
                SettingsTopic("pinch", "Pinch", Icons.Outlined.Pinch, gestures) { GestureTopic("Pinch", listOf(Gesture.PINCH_IN, Gesture.PINCH_OUT), s, onChange, apps) },
                SettingsTopic("two-fingers", "Two fingers", Icons.Outlined.BackHand, gestures) {
                    GestureTopic("Two fingers", listOf(Gesture.TWO_FINGER_UP, Gesture.TWO_FINGER_DOWN), s, onChange, apps)
                },
                SettingsTopic("home-button", "Home button", Icons.Outlined.Home, gestures) {
                    GestureTopic("Home button", listOf(Gesture.HOME_BUTTON), s, onChange, apps, note = "When you are already on the home screen.")
                },
                SettingsTopic("notch", "Notch", Icons.Outlined.Smartphone, gestures) { NotchTopic(s, onChange) },
            ),
        ),
        SettingsTab(
            TabLabel("More", "More", Icons.Outlined.Tune, Icons.Rounded.Tune), null,
            listOf(
                SettingsTopic("theme", "Theme", Icons.Outlined.Contrast) { ThemeTopic(s, onChange) },
                SettingsTopic("font", "Font", Icons.Outlined.TextFields, home) { FontTopic(s, onChange) },
                SettingsTopic("wallpaper", "Wallpaper", Icons.Outlined.Wallpaper, home) { open -> WallpaperTopic(s, onChange, open) },
                // The photos come from outside Kirie, so the phone has nothing to show for these.
                SettingsTopic("wallpaper/auto", "Changing wallpaper", Icons.Outlined.Wallpaper, parent = "wallpaper") { WallpaperRotationTopic() },
                SettingsTopic("weather", "Weather", Icons.Outlined.WbSunny) { WeatherTopic() },
                SettingsTopic("mindful", "Mindful pause", Icons.Outlined.SelfImprovement, mindful) { MindfulTopic(s, onChange, apps) },
                SettingsTopic("backup", "Backup", Icons.Outlined.SettingsBackupRestore) { BackupTopic(actions) },
            ),
            front = { open -> MoreFront(s, open) },
        ),
    )
}

/** More: a row for each topic, with how it stands now. */
@Composable
private fun MoreFront(s: LauncherSettings, open: (String) -> Unit) {
    val context = LocalContext.current
    val weather by remember { WeatherRepository.init(context) }.state.collectAsStateWithLifecycle()
    val store = remember { RotationStore(context.applicationContext) }
    val rotation by remember { store.changes() }.collectAsState(initial = store.config() to store.status())
    NavRow("Theme", if (s.settingsTheme == SettingsTheme.AUTO) "Follows the phone" else settingsThemeName(s.settingsTheme), Icons.Outlined.Contrast) { open("theme") }
    NavRow("Font", fontName(s.font), Icons.Outlined.TextFields) { open("font") }
    NavRow("Wallpaper", if (rotation.first.enabled && rotation.first.hasSource) "Changes by itself" else "", Icons.Outlined.Wallpaper) { open("wallpaper") }
    NavRow("Weather", weather.place?.name ?: if (weather.fahrenheit) "°F" else "°C", Icons.Outlined.WbSunny) { open("weather") }
    NavRow("Mindful pause", if (s.mindfulApps.isEmpty()) "Off" else counted(s.mindfulApps.size, "app"), Icons.Outlined.SelfImprovement) { open("mindful") }
    DefaultHomeRow(Icons.Outlined.Home)
    NavRow("Backup", "", Icons.Outlined.SettingsBackupRestore) { open("backup") }
}

/** Whether Kirie is the phone's home app, and the way to change that. */
@Composable
internal fun DefaultHomeRow(icon: ImageVector? = null) {
    val context = LocalContext.current
    var isDefault by remember { mutableStateOf(DefaultHome.isDefault(context)) }
    LifecycleResumeEffect(Unit) {
        isDefault = DefaultHome.isDefault(context)
        onPauseOrDispose { }
    }
    ActionRow(
        "Default home app", if (isDefault) "" else "Choose Kirie to use everything it can do",
        onClick = { SystemActions.openDefaultHomeSettings(context) }, value = if (isDefault) "Kirie" else "", icon = icon,
    )
}
