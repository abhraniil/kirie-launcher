package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BackHand
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Dock
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.system.DefaultHome
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.weather.WeatherRepository

/** Changes the settings: the lambda gets the current ones and returns the new ones. */
internal typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** Which end of the phone a page is about, or all of it. */
internal enum class Crop { WHOLE, TOP, BOTTOM }

/**
 * How much of the phone a page shows: the whole phone, or a close-up of one end of it, [height] high
 * (on a phone of [SHOT_PHONE] wide), with the part that the page changes. A long page can make it as
 * small as [least], which still shows that part; with less room there is no phone.
 */
internal class Shot(val crop: Crop, val height: Dp = 0.dp, val least: Dp = 88.dp)

/** The picture on the phone. Pages with the same [key] share one; between them the view only moves. */
internal class TopicPreview(
    val key: String,
    val shot: Shot,
    /** Gets the id of the topic whose part to mark, and what goes to another topic of the tab. */
    val content: @Composable (ring: String?, goTo: (String) -> Unit) -> Unit,
)

/** One subject: an icon on its tab's front page, and the page with everything about it. */
internal class SettingsTopic(
    /** Unique among all tabs. */
    val id: String,
    val title: String,
    val icon: ImageVector,
    val hue: Hue,
    val preview: TopicPreview? = null,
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

/** What a page is showing for now. It isn't kept: a page opened again starts at the first. */
@Stable
internal class PageState {
    /** Of a pair of gestures (up and down, in and out) the second one. */
    var second by mutableStateOf(false)
}

/** Everything in settings: four tabs of topics. */
internal fun settingsTabs(
    s: LauncherSettings,
    onChange: Change,
    actions: SettingsActions,
    apps: List<AppInfo>,
    usage: AppUsage = AppUsage(),
    page: PageState = PageState(),
): List<SettingsTab> {
    val whole = Shot(Crop.WHOLE)
    fun home(shot: Shot, key: String = "home") = TopicPreview(key, shot) { ring, goTo -> HomePreview(s, apps, ring, goTo) }
    fun drawer(shot: Shot) = TopicPreview("drawer", shot) { ring, _ -> DrawerPreview(s, apps, usage, ring) }
    fun gestures(shot: Shot) = TopicPreview("gestures", shot) { ring, _ -> GesturePreview(s, apps, ring, page.second) }
    fun top(height: Int, least: Int = 130) = Shot(Crop.TOP, height.dp, least.dp)
    fun bottom(height: Int) = Shot(Crop.BOTTOM, height.dp)
    // Where the bar and the field are, the view goes.
    val bar = if (s.homeSearchBar && s.homeBarPosition == HomeBarPosition.TOP) top(214) else bottom(224)
    val field = if (s.searchBarPosition == SearchBarPosition.BOTTOM) bottom(196) else top(196)

    fun gesture(id: String, title: String, icon: ImageVector, hue: Hue, gestures: List<Gesture>, sides: Pair<String, String>? = null, shot: Shot = top(240), note: String? = null) =
        SettingsTopic(id, title, icon, hue, gestures(shot)) { open ->
            GestureTopic(id, title, gestures, s, onChange, apps, page.second, { page.second = it }, sides, note, open)
        }
    return listOf(
        SettingsTab(
            TabLabel("Home", "Home screen", Icons.Outlined.Home, Icons.Rounded.Home), home(whole),
            listOf(
                SettingsTopic("grid", "Grid", Icons.Outlined.GridView, Hue.BLUE, home(whole, "grid")) { GridTopic(s, onChange) },
                SettingsTopic("bar", "Search bar", Icons.Outlined.Search, Hue.BLUE, home(bar)) { SearchBarTopic(s, onChange) },
                SettingsTopic("dock", "Dock", Icons.Outlined.Dock, Hue.GREEN, home(bottom(280))) { DockTopic(s, onChange) },
                SettingsTopic("icons", "Icons", Icons.Outlined.Category, Hue.VIOLET, home(bottom(290))) { IconsTopic(s, onChange) },
                SettingsTopic("names", "Names", Icons.Outlined.TextFields, Hue.TEAL, home(bottom(300))) { NamesTopic(s, onChange) },
                SettingsTopic("folders", "Folders", Icons.Outlined.Folder, Hue.AMBER, home(bottom(300))) { FoldersTopic(s, onChange) },
                SettingsTopic("pages", "Pages", Icons.Outlined.AutoStories, Hue.ORANGE, home(bottom(270))) { PagesTopic(s, onChange) },
                SettingsTopic("widgets", "Widgets", Icons.Outlined.Widgets, Hue.PINK, onTile = actions.openWidgets) {
                    Section("Widgets") { ActionRow("Add a widget", onClick = actions.openWidgets) }
                },
            ),
        ),
        SettingsTab(
            TabLabel("Drawer", "App drawer", Icons.Outlined.Apps, Icons.Rounded.Apps), drawer(whole),
            listOf(
                SettingsTopic("drawer-layout", "Layout", Icons.Outlined.GridView, Hue.BLUE, drawer(top(372))) { DrawerLayoutTopic(s, onChange) },
                SettingsTopic("drawer-background", "Background", Icons.Outlined.Opacity, Hue.TEAL, drawer(top(372))) { DrawerBackgroundTopic(s, onChange) },
                SettingsTopic("drawer-search", "Search", Icons.Outlined.Search, Hue.BLUE, drawer(field)) { SearchTopic(s, onChange, actions) },
                SettingsTopic("drawer-tabs", "Tabs", Icons.Outlined.Tab, Hue.VIOLET, drawer(top(230, least = 170))) { open -> DrawerTabsTopic(s, onChange, apps, open) },
                SettingsTopic("drawer-suggested", "Suggested", Icons.Outlined.AutoAwesome, Hue.AMBER, drawer(top(330))) { SuggestedTopic(s, onChange) },
                SettingsTopic("drawer-hidden", "Hidden", Icons.Outlined.VisibilityOff, Hue.RED) { open -> HiddenAppsTopic(s, onChange, apps, open) },
            ),
        ),
        SettingsTab(
            TabLabel("Gestures", "Gestures", Icons.Outlined.Gesture, Icons.Rounded.Gesture), gestures(whole),
            listOf(
                gesture("swipe", "Swipe", Icons.Outlined.SwipeVertical, Hue.BLUE, listOf(Gesture.SWIPE_UP, Gesture.SWIPE_DOWN), "Up" to "Down"),
                gesture("double-tap", "Double tap", Icons.Outlined.TouchApp, Hue.AMBER, listOf(Gesture.DOUBLE_TAP)),
                gesture("pinch", "Pinch", Icons.Outlined.Pinch, Hue.VIOLET, listOf(Gesture.PINCH_IN, Gesture.PINCH_OUT), "In" to "Out"),
                gesture("two-fingers", "Two fingers", Icons.Outlined.BackHand, Hue.ORANGE, listOf(Gesture.TWO_FINGER_UP, Gesture.TWO_FINGER_DOWN), "Up" to "Down"),
                gesture("home-button", "Home button", Icons.Outlined.Home, Hue.GREEN, listOf(Gesture.HOME_BUTTON), shot = bottom(240), note = "When you are already on the home screen."),
                SettingsTopic("notch", "Top edge", Icons.Outlined.Smartphone, Hue.PINK, gestures(top(150))) { TopEdgeTopic(s, onChange) },
            ),
        ),
        SettingsTab(
            TabLabel("More", "More", Icons.Outlined.Tune, Icons.Rounded.Tune), null,
            listOf(
                SettingsTopic("theme", "Theme", Icons.Outlined.Contrast, Hue.BLUE) { ThemeTopic(s, onChange) },
                SettingsTopic("font", "Font", Icons.Outlined.TextFields, Hue.TEAL, home(top(312, least = 150))) { FontTopic(s, onChange) },
                SettingsTopic("wallpaper", "Wallpaper", Icons.Outlined.Wallpaper, Hue.GREEN, home(top(250, least = 180))) { WallpaperTopic(s, onChange) },
                SettingsTopic("weather", "Weather", Icons.Outlined.WbSunny, Hue.AMBER) { open -> WeatherTopic(open) },
                SettingsTopic("mindful", "Mindful pause", Icons.Outlined.SelfImprovement, Hue.VIOLET) { open -> MindfulTopic(s, onChange, apps, open) },
                SettingsTopic("backup", "Backup", Icons.Outlined.SettingsBackupRestore, Hue.GREEN) { open -> BackupTopic(actions, open) },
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
    NavRow("Theme", if (s.settingsTheme == SettingsTheme.AUTO) "Follows the phone" else settingsThemeName(s.settingsTheme), Icons.Outlined.Contrast, Hue.BLUE) { open("theme") }
    NavRow("Font", fontName(s.font), Icons.Outlined.TextFields, Hue.TEAL) { open("font") }
    NavRow("Wallpaper", if (rotation.first.enabled && rotation.first.hasSource) "Changes by itself" else "", Icons.Outlined.Wallpaper, Hue.GREEN) { open("wallpaper") }
    NavRow("Weather", weather.place?.name ?: if (weather.fahrenheit) "°F" else "°C", Icons.Outlined.WbSunny, Hue.AMBER) { open("weather") }
    NavRow("Mindful pause", if (s.mindfulApps.isEmpty()) "Off" else counted(s.mindfulApps.size, "app"), Icons.Outlined.SelfImprovement, Hue.VIOLET) { open("mindful") }
    DefaultHomeRow(Icons.Outlined.Home)
    NavRow("Backup", "", Icons.Outlined.SettingsBackupRestore, Hue.GREEN) { open("backup") }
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
        onClick = { SystemActions.openDefaultHomeSettings(context) }, value = if (isDefault) "Kirie" else "", icon = icon, hue = Hue.GREEN,
    )
}
