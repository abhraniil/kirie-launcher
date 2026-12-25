package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.KirieTheme

/** Changes the settings: the lambda gets the current ones and returns the new ones. */
internal typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

/** One page of settings, opened from a line on its tab that shows [summary] (its current values). */
internal class SettingsPage(
    /** Unique among all tabs. */
    val id: String,
    val title: String,
    val icon: ImageVector,
    val summary: String,
    /** Stays in place above the settings while they scroll. */
    val preview: (@Composable () -> Unit)? = null,
    val content: @Composable () -> Unit,
)

/** A tab: its settings, with [pages] listed among them where its content puts them. */
internal class SettingsTab(
    val label: TabLabel,
    val pages: List<SettingsPage> = emptyList(),
    /** Stays in place above the settings while they scroll. */
    val preview: (@Composable () -> Unit)? = null,
    /** Gets what opens a page. */
    val content: @Composable (open: (SettingsPage) -> Unit) -> Unit,
)

/** Joins a page's current values for its summary, leaving out what doesn't apply (null). */
private fun summary(vararg parts: String?) = parts.filterNotNull().joinToString(" · ")

/** "1 app", "3 apps". */
internal fun counted(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

/** Everything in settings: the four tabs and their pages. */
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

    val homePages = listOf(
        SettingsPage(
            "bar", "Search bar", Icons.Rounded.Search,
            if (!s.homeSearchBar) "Off" else summary(barStyleName(s.homeBarStyle), barPositionName(s.homeBarPosition), s.webEngine.label),
            preview = { HomePreview(s, apps) },
        ) { SearchBarPage(s, onChange) },
    )
    val drawerPages = listOf(
        SettingsPage(
            "drawer-look", "Background", Icons.Rounded.Palette,
            summary(drawerBackgroundName(s.drawerBackground), "${drawerAnimationName(s.drawerAnimation)} animation"),
            preview = { DrawerPreview(s, apps) },
        ) { DrawerLookPage(s, onChange) },
        SettingsPage(
            "drawer-tabs", "Tabs & hidden apps", Icons.Rounded.Tab,
            summary(
                if (s.drawerCategories) "Categories" else null,
                if (s.drawerTabs.isNotEmpty()) counted(s.drawerTabs.size, "own tab") else null,
                if (hiddenCount == 0) "Nothing hidden" else "$hiddenCount hidden",
            ),
            preview = { DrawerPreview(s, apps, showTabs = true) },
        ) { DrawerTabsAndHiddenPage(s, onChange, apps) },
    )
    val extrasPages = listOf(
        SettingsPage(
            "icons", "Icons & labels", Icons.Rounded.Category,
            summary(iconShapeName(s.iconShape), "${s.iconSizeDp} dp", if (s.iconPack.isEmpty()) null else "Icon pack", "${labelFontName(s.labelFont)} font"),
            preview = { IconsPreview(s, apps, names = true, badges = s.notificationDots) },
        ) { IconsAndLabelsPage(s, onChange) },
        SettingsPage(
            "wallpaper", "Wallpaper", Icons.Rounded.Wallpaper,
            summary(if (rotationOn) "Changes by itself" else "One picture", if (s.wallpaperDim == 0) null else "Dimmed ${s.wallpaperDim}%"),
            preview = { WallpaperPreview(s, apps) },
        ) { WallpaperPage(s, onChange) },
        SettingsPage(
            "search", "Search", Icons.Rounded.Search,
            summary(s.webEngine.label, counted(searchSourceCount(s), "source"), if (s.searchHistory) null else "No history"),
        ) { SearchPage(s, onChange, actions) },
        SettingsPage("weather", "Weather", Icons.Rounded.WbSunny, weatherPlace ?: "Choose a place") { WeatherPage() },
        SettingsPage(
            "mindful", "Mindful pause", Icons.Rounded.SelfImprovement,
            if (mindfulCount == 0) "Off" else summary(counted(mindfulCount, "app"), "${s.mindfulSeconds} seconds"),
            preview = { MindfulPreview(s, apps) },
        ) { MindfulPage(s, onChange, apps) },
    )
    return listOf(
        SettingsTab(TabLabel("Home", Icons.Rounded.Home), homePages, preview = { HomeTabPreview(s, apps) }) { open ->
            HomeTab(s, onChange, actions) { PageRows(homePages, open) }
        },
        SettingsTab(TabLabel("Drawer", Icons.Rounded.Apps), drawerPages, preview = { DrawerPreview(s, apps) }) { open ->
            DrawerTab(s, onChange) { PageRows(drawerPages, open) }
        },
        SettingsTab(TabLabel("Gestures", Icons.Rounded.Gesture)) { GesturesTab(s, onChange, apps) },
        SettingsTab(TabLabel("Extras", Icons.Rounded.Tune), extrasPages) { open ->
            ThemeSection(s, onChange)
            PageRows(extrasPages, open)
            MotionSection(s, onChange)
            PhoneSections(s, onChange, actions)
        },
    )
}

/**
 * Pages as tiles; each shows its current values and opens it. Not while something is typed in the
 * search: it shows the settings of every page itself.
 */
@Composable
internal fun PageRows(pages: List<SettingsPage>, onOpen: (SettingsPage) -> Unit, title: String = "") {
    if (LocalSettingsQuery.current.isNotBlank()) return
    if (title.isEmpty()) Spacer(Modifier.height(20.dp)) else GroupLabel(title)
    Tiles {
        pages.forEach { p ->
            SettingRow(p.title, p.summary, Modifier.clickable(role = Role.Button) { onOpen(p) }, icon = p.icon) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = KirieTheme.colors.muted, modifier = Modifier.size(22.dp))
            }
        }
    }
}
