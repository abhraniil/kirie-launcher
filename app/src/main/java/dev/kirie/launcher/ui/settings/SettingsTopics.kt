package dev.kirie.launcher.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.system.DefaultHome
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.weather.WeatherRepository

/** Changes the settings: the lambda gets the current ones and returns the new ones. */
internal typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** Which end of the phone a topic is about, or all of it. */
internal enum class Crop { WHOLE, TOP, BOTTOM }

/**
 * How much of the phone shows: the whole phone, or a close-up of one end of it, [height] high (on a
 * phone of [SHOT_PHONE] wide), with the part that the open topic changes.
 */
internal class Shot(val crop: Crop, val height: Dp = 0.dp)

/** The picture on the phone. Topics with the same [key] share one; between them the view only moves. */
internal class TopicPreview(
    val key: String,
    val shot: Shot,
    /** Gets the id of the topic whose part to mark, and what opens another topic of the tab. */
    val content: @Composable (ring: String?, goTo: (String) -> Unit) -> Unit,
)

/** One subject: a row in its tab's list, which opens in place to everything about it. */
internal class SettingsTopic(
    /** Unique among all tabs. */
    val id: String,
    val title: String,
    /** How it stands now, in a word or two at the end of its row. */
    val value: @Composable () -> String = { "" },
    /** The close-up while it is open, or null to keep the tab's own picture. */
    val preview: TopicPreview? = null,
    /** A small heading over this topic's row, where a new group begins. */
    val group: String? = null,
    /** Does this instead of opening. */
    val onTap: (() -> Unit)? = null,
    /** Has nothing to open: its content is its row. */
    val plain: Boolean = false,
    /** Starts a new card in the list, without a heading. */
    val newCard: Boolean = false,
    val content: @Composable (open: (String) -> Unit) -> Unit,
)

internal class SettingsTab(
    val label: TabLabel,
    /** The picture while no topic is open. */
    val preview: TopicPreview,
    val topics: List<SettingsTopic>,
)

/** "1 app", "3 apps". */
internal fun counted(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

/** Everything in settings: four tabs of topics. */
internal fun settingsTabs(
    s: LauncherSettings,
    onChange: Change,
    actions: SettingsActions,
    apps: List<AppInfo>,
    usage: AppUsage = AppUsage(),
): List<SettingsTab> {
    val whole = Shot(Crop.WHOLE)
    // Apps to choose from elsewhere in settings. With "Ask to unlock" on, hidden apps are left out, so
    // a gesture or tab picker doesn't show (or open) what the Private tab locks away.
    val pickable = if (s.privateLock) apps.filter { it.key !in s.hiddenApps } else apps
    fun home(shot: Shot, key: String = "home") = TopicPreview(key, shot) { ring, goTo -> HomePreview(s, apps, ring, goTo) }
    fun drawer(shot: Shot) = TopicPreview("drawer", shot) { ring, _ -> DrawerPreview(s, apps, usage, ring) }
    fun gestures(shot: Shot) = TopicPreview("gestures", shot) { ring, _ -> GesturePreview(s, apps, ring) }
    fun top(height: Int) = Shot(Crop.TOP, height.dp)
    fun bottom(height: Int) = Shot(Crop.BOTTOM, height.dp)
    // Where the bar and the field are, the view goes.
    val bar = if (s.homeSearchBar && s.homeBarPosition == HomeBarPosition.TOP) top(214) else bottom(212)
    val field = if (s.searchBarPosition == SearchBarPosition.BOTTOM) bottom(196) else top(196)

    return listOf(
        SettingsTab(
            TabLabel("Home", "Home screen", Icons.Outlined.Home, Icons.Rounded.Home), home(whole),
            listOf(
                SettingsTopic("grid", "Grid", { "${s.gridColumns} × ${s.gridRows}" }, home(whole, "grid")) { GridTopic(s, onChange, actions.ultimate) },
                SettingsTopic("bar", "Search bar", { if (s.homeSearchBar) barPositionName(s.homeBarPosition) else "Off" }, home(bar)) { SearchBarTopic(s, onChange) },
                SettingsTopic("dock", "Dock", { if (s.dockSlots == 0) "Off" else counted(s.dockSlots, "app") }, home(bottom(236))) { DockTopic(s, onChange, actions.ultimate) },
                SettingsTopic("icons", "Icons", { iconSizeValue(s) }, TopicPreview("icons", bottom(270)) { ring, goTo -> IconSizePreview(s, apps, usage, ring, goTo) }, newCard = true) { IconSizeTopic(s, onChange) },
                SettingsTopic("names", "Names and dots", { if (s.showHomeLabels) labelSizeName(s.labelSize) else "Off" }, home(bottom(270))) { NamesTopic(s, onChange) },
                SettingsTopic("folders", "Folders", { folderPreviewName(s.folderPreview) }, home(bottom(270))) { FoldersTopic(s, onChange) },
                SettingsTopic("pages", "Pages", { pageEffectName(s.pageEffect) }, home(bottom(250)), newCard = true) { PagesTopic(s, onChange) },
                SettingsTopic("widgets", "Widgets", { "Add" }, onTap = actions.openWidgets) {
                    Section("Widgets") { ActionRow("Add a widget", onClick = actions.openWidgets) }
                },
            ),
        ),
        SettingsTab(
            TabLabel("Drawer", "App drawer", Icons.Outlined.Apps, Icons.Rounded.Apps), drawer(whole),
            listOf(
                SettingsTopic("drawer-layout", "Layout", { "${drawerStyleName(s.drawerStyle)}, ${drawerSortName(s.drawerSort)}" }, drawer(top(330))) { DrawerLayoutTopic(s, onChange) },
                SettingsTopic("drawer-background", "Background", { drawerBackgroundName(s.drawerBackground) }, drawer(top(330))) { DrawerBackgroundTopic(s, onChange) },
                SettingsTopic("drawer-search", "Search", { searchPositionName(s.searchBarPosition) }, drawer(field)) { SearchTopic(s, onChange, actions) },
                SettingsTopic(
                    "drawer-tabs", "Tabs", { if (s.drawerTabs.isNotEmpty()) "${s.drawerTabs.size} of your own" else if (s.drawerCategories) "On" else "Off" }, drawer(top(230)),
                ) { open -> DrawerTabsTopic(s, onChange, pickable, open) },
                SettingsTopic("drawer-suggested", "Suggested apps", { suggestedName(s.drawerSuggested) }, drawer(top(330)), newCard = true) { SuggestedTopic(s, onChange) },
                SettingsTopic("drawer-hidden", "Hidden apps", { apps.count { it.key in s.hiddenApps }.let { if (it == 0) "None" else counted(it, "app") } }) { open -> HiddenAppsTopic(s, onChange, apps, open) },
            ),
        ),
        SettingsTab(
            TabLabel("Gestures", "Gestures", Icons.Outlined.Gesture, Icons.Rounded.Gesture), gestures(whole),
            gestureTopics(s, onChange, pickable, home = gestures(top(240)), homeButton = gestures(bottom(240)), ultimate = actions.ultimate) +
                notchTopics(s, onChange, gestures(top(150))) +
                SettingsTopic("status-bar", "Status bar", group = "Status bar", plain = true) { StatusBarTopic(s, onChange) },
        ),
        SettingsTab(
            TabLabel("Extras", "Extras", Icons.Outlined.Tune, Icons.Rounded.Tune), home(whole),
            listOf(
                SettingsTopic("ultimate", "Kirie Ultimate", onTap = actions.openUltimate, plain = true) {
                    Section("Kirie Ultimate", keywords = "buy pay paid purchase upgrade premium") { UltimateCard(actions.ultimate, actions.openUltimate) }
                },
                SettingsTopic("colours", "Colours and motion", { if (s.accent == Accent.WALLPAPER) "Auto" else accentName(s.accent) }, newCard = true) { ColoursTopic(s, onChange) },
                SettingsTopic("font", "Font", { fontName(s.font) }, home(top(212))) { FontTopic(s, onChange) },
                SettingsTopic("weather", "Weather", { weatherValue() }, newCard = true) { open -> WeatherTopic(open) },
                SettingsTopic("voice", "Voice", { voiceValue(actions.ultimate) }) { VoiceTopic(actions) },
                SettingsTopic("mindful", "Mindful pause", { if (s.mindfulApps.isEmpty()) "Off" else counted(s.mindfulApps.size, "app") }) { open -> MindfulTopic(s, onChange, pickable, open) },
                SettingsTopic("backup", "Home app and backup", newCard = true) { BackupTopic(actions) },
                SettingsTopic("legal", "Privacy and licences") { LegalTopic() },
            ),
        ),
    )
}

/** The place of the forecast, or its unit while there is none. */
@Composable
private fun weatherValue(): String {
    val context = LocalContext.current
    val weather by remember { WeatherRepository.init(context) }.state.collectAsStateWithLifecycle()
    return if (weather.useLocation) "Your location" else weather.place?.name ?: if (weather.fahrenheit) "°F" else "°C"
}

/** Whether Kirie is the phone's home app, and the way to change that. */
@Composable
internal fun DefaultHomeRow() {
    val context = LocalContext.current
    var isDefault by remember { mutableStateOf(DefaultHome.isDefault(context)) }
    LifecycleResumeEffect(Unit) {
        isDefault = DefaultHome.isDefault(context)
        onPauseOrDispose { }
    }
    ActionRow(
        "Default home app", if (isDefault) "" else "Choose Kirie to use everything it can do",
        onClick = { SystemActions.openDefaultHomeSettings(context) }, value = if (isDefault) "Kirie" else "",
    )
}
