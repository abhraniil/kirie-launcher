package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.SuggestedApps

/** Changes the settings: the lambda gets the current ones and returns the new ones. */
internal typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** One page of settings, opened from a line on its tab that shows [summary] (its current values). */
internal class SettingsPage(
    /** Unique among all tabs. */
    val id: String,
    val title: String,
    val icon: ImageVector,
    val summary: String,
    val content: @Composable () -> Unit,
)

/** Pages listed together; an empty [title] shows none. */
internal class PageGroup(val title: String, val pages: List<SettingsPage>)

internal class SettingsTab(
    val label: TabLabel,
    /** The few settings changed most, shown on the tab itself. */
    val essentials: @Composable () -> Unit,
    val groups: List<PageGroup>,
) {
    val pages: List<SettingsPage> get() = groups.flatMap { it.pages }
}

/** Joins a page's current values for its summary, leaving out what doesn't apply (null). */
private fun summary(vararg parts: String?) = parts.filterNotNull().joinToString(" · ")

/** "1 app", "3 apps". */
internal fun counted(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

/** Everything in settings: the four tabs, their essentials and their pages. */
internal fun settingsTabs(
    s: LauncherSettings,
    onChange: Change,
    actions: SettingsActions,
    apps: List<AppInfo>,
    rotationOn: Boolean,
    weatherPlace: String?,
): List<SettingsTab> {
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    val mindfulCount = apps.count { it.key in s.mindfulApps }
    return listOf(
        SettingsTab(
            TabLabel("Home", Icons.Rounded.Home),
            essentials = { HomeEssentials(s, onChange) },
            groups = listOf(
                PageGroup("", listOf(
                    SettingsPage("layout", "Layout", Icons.Rounded.GridView, summary(
                        if (s.lockLayout) "Locked" else null,
                        if (s.loopPages) "Endless pages" else null,
                        "${edgePaddingWord(s.edgePadding)} side space",
                    )) { HomeLayoutPage(s, onChange, apps) },
                    SettingsPage("dock", "Dock", Icons.Rounded.Dock, if (s.dockSlots == 0) "Hidden" else summary(
                        if (s.dockBackground == DockBackground.NONE) "No background" else dockBackgroundName(s.dockBackground),
                        if (s.showDockLabels) "App names" else null,
                    )) { HomeDockPage(s, onChange, apps) },
                    SettingsPage("bar", "Search bar", Icons.Rounded.Search, if (!s.homeSearchBar) "Off" else summary(
                        barStyleName(s.homeBarStyle), barPositionName(s.homeBarPosition), s.webEngine.label,
                    )) { SearchBarPage(s, onChange, apps) },
                    SettingsPage("widgets", "Widgets & reset", Icons.Rounded.Widgets, "Add a widget or start over") { HomeWidgetsPage(actions) },
                )),
            ),
        ),
        SettingsTab(
            TabLabel("Drawer", Icons.Rounded.Apps),
            essentials = { DrawerEssentials(s, onChange) },
            groups = listOf(
                PageGroup("", listOf(
                    SettingsPage("drawer-look", "Look", Icons.Rounded.Palette, summary(
                        drawerBackgroundName(s.drawerBackground), "${drawerAnimationName(s.drawerAnimation)} animation",
                    )) { DrawerLookPage(s, onChange, apps) },
                    SettingsPage("drawer-list", "App list", Icons.AutoMirrored.Rounded.Sort, summary(
                        if (s.drawerSuggested == SuggestedApps.OFF) "No suggestions" else "Suggested: ${suggestedName(s.drawerSuggested).lowercase()}",
                        if (s.drawerNewDot) "New apps marked" else null,
                    )) { DrawerListPage(s, onChange) },
                    SettingsPage("drawer-tabs", "Tabs", Icons.Rounded.Tab, summary(
                        if (s.drawerCategories) "Categories" else null,
                        if (s.drawerTabs.isNotEmpty()) "${s.drawerTabs.size} of your own" else if (s.drawerCategories) null else "None",
                    )) { DrawerTabsPage(s, onChange, apps) },
                    SettingsPage("drawer-hidden", "Hidden & private", Icons.Rounded.VisibilityOff, summary(
                        if (hiddenCount == 0) "No hidden apps" else "$hiddenCount hidden",
                        if (s.privateTab) "Private tab" else null,
                    )) { DrawerAppsPage(s, onChange, apps) },
                    SettingsPage("drawer-search", "Search field", Icons.Rounded.Search, summary(
                        searchPositionName(s.searchBarPosition),
                        if (s.searchBarPosition != SearchBarPosition.HIDDEN && s.autoOpenKeyboard) "Keyboard opens" else null,
                    )) { DrawerSearchPage(s, onChange) },
                )),
            ),
        ),
        SettingsTab(
            TabLabel("Gestures", Icons.Rounded.Gesture),
            essentials = { MainGestures(s, onChange, apps) },
            groups = listOf(
                PageGroup("", listOf(
                    SettingsPage("gestures-more", "More gestures", Icons.Rounded.Gesture, summary(
                        MORE_GESTURES.count { it.get(s) != GestureAction.NONE }.let { if (it == 0) null else "$it set" },
                        "Pinch, two fingers, Home",
                    )) { MoreGestures(s, onChange, apps) },
                    SettingsPage("notch", "Notch taps", Icons.Rounded.Smartphone, if (s.notchTaps) "On in every app" else "Off") { NotchPage(s, onChange) },
                )),
            ),
        ),
        SettingsTab(
            TabLabel("Extras", Icons.Rounded.Tune),
            essentials = {},
            groups = listOf(
                PageGroup("Look", listOf(
                    SettingsPage("icons", "Icons & folders", Icons.Rounded.Category, summary(
                        iconShapeName(s.iconShape), "${s.iconSizeDp} dp", if (s.iconPack.isEmpty()) null else "Icon pack", if (s.themedIcons) "Themed" else null,
                    )) { IconsPage(s, onChange, apps) },
                    SettingsPage("accent", "Accent colour", Icons.Rounded.Palette, accentName(s.accent)) { AccentPage(s, onChange) },
                    SettingsPage("font", "Label font", Icons.Rounded.TextFields, summary(
                        labelFontName(s.labelFont), labelSizeWord(s.labelSize), labelColorName(s.labelColor),
                    )) { LabelFontPage(s, onChange, apps) },
                    SettingsPage("motion", "Motion", Icons.Rounded.Animation, summary(speedName(s.animationSpeed), "${pageEffectName(s.pageEffect)} pages")) { MotionPage(s, onChange) },
                )),
                PageGroup("Everyday", listOf(
                    SettingsPage("search", "Search", Icons.Rounded.Search, summary(
                        s.webEngine.label, counted(searchSourceCount(s), "source"), if (s.searchHistory) null else "No history",
                    )) { SearchPage(s, onChange, actions) },
                    SettingsPage("wallpaper", "Wallpaper", Icons.Rounded.Wallpaper, summary(
                        if (rotationOn) "Changes by itself" else "One picture", if (s.wallpaperDim == 0) null else "Dimmed ${s.wallpaperDim}%",
                    )) { WallpaperPage(s, onChange, apps) },
                    SettingsPage("weather", "Weather", Icons.Rounded.WbSunny, weatherPlace ?: "Choose a place") { WeatherPage() },
                    SettingsPage("mindful", "Mindful pause", Icons.Rounded.SelfImprovement, if (mindfulCount == 0) "Off" else summary(
                        counted(mindfulCount, "app"), "${s.mindfulSeconds} seconds",
                    )) { MindfulPage(s, onChange, apps) },
                    SettingsPage("dots", "Dots & shortcuts", Icons.Rounded.Notifications, when (s.notificationDots) {
                        DotStyle.OFF -> "No dots"
                        DotStyle.DOT -> "Dots"
                        DotStyle.COUNT -> "Counts"
                    }) { DotsPage(s, onChange, apps) },
                )),
                PageGroup("System", listOf(
                    SettingsPage("backup", "Backup & import", Icons.Rounded.SettingsBackupRestore, "Save, move from another launcher") { BackupPage(actions) },
                    SettingsPage("system", "Status bar & home app", Icons.Rounded.Smartphone, if (s.hideStatusBar) "Status bar hidden" else "Status bar shown") { SystemPage(s, onChange) },
                )),
            ),
        ),
    )
}

/** A group of pages as tiles; each shows the page's current values and opens it. */
@Composable
internal fun PageRows(group: PageGroup, onOpen: (SettingsPage) -> Unit) {
    if (group.title.isEmpty()) Spacer(Modifier.height(24.dp)) else GroupLabel(group.title)
    Tiles {
        group.pages.forEach { p ->
            SettingRow(p.title, p.summary, Modifier.clickable(role = Role.Button) { onOpen(p) }, icon = p.icon)
        }
    }
}
