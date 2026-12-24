package dev.kirie.launcher.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeBarButton
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.home.BarExtraIcon
import dev.kirie.launcher.ui.home.extraAvailable
import dev.kirie.launcher.ui.home.extraLabel
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * Home tab > Search bar: a live preview, then what the bar opens and where it sits, how it looks,
 * and its extra buttons (on or off, and their order).
 */
@Composable
internal fun SearchBarPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    HomePreview(s, apps)
    Section("Search bar", keywords = "home") {
        SwitchRow("Show search bar", "", s.homeSearchBar) { v -> onChange { it.copy(homeSearchBar = v) } }
        if (s.homeSearchBar) {
            val hasGoogle = remember { SystemActions.hasGoogleApp(context) }
            EnumSegments("Position", s.homeBarPosition, ::barPositionName) { v -> onChange { it.copy(homeBarPosition = v) } }
            PickerRow(
                "Tapping opens", HomeBarTap.entries, s.homeBarTap, ::barTapName,
                { v -> onChange { it.copy(homeBarTap = v) } },
                description = if (s.homeBarTap == HomeBarTap.GOOGLE_APP && !hasGoogle) "The Google app isn't installed, so Kirie search opens" else "",
                optionNote = {
                    when (it) {
                        HomeBarTap.GOOGLE_APP -> "Google's own search"
                        HomeBarTap.BROWSER -> "Your browser's search box"
                        HomeBarTap.KIRIE -> "Apps, contacts and the web"
                    }
                },
            )
            PickerRow("Search engine", WebEngine.entries, s.webEngine, { it.label }, { v -> onChange { it.copy(webEngine = v) } })
        }
    }
    if (!s.homeSearchBar) return

    // The finer options wait behind one row; a search shows them all.
    var more by rememberSaveable { mutableStateOf(false) }
    val showMore = more || LocalSettingsQuery.current.isNotBlank()
    Section("Bar look") {
        PickerRow("Colour", HomeBarStyle.entries, s.homeBarStyle, ::barStyleName, { v -> onChange { it.copy(homeBarStyle = v) } })
        SliderRow("Opacity", s.homeBarOpacity, LauncherSettings.BAR_OPACITY_RANGE, step = 5, unit = "%", onValue = { v -> onChange { it.copy(homeBarOpacity = v) } })
        EnumSegments("Logo", s.homeBarLogo, ::barLogoName) { v -> onChange { it.copy(homeBarLogo = v) } }
        if (showMore) {
            SliderRow("Height", s.homeBarHeight, LauncherSettings.BAR_HEIGHT_RANGE, step = 2, unit = " dp", onValue = { v -> onChange { it.copy(homeBarHeight = v) } })
            SliderRow(
                "Corners", s.homeBarCorner, LauncherSettings.BAR_CORNER_RANGE, step = 2, unit = " dp",
                onValue = { v -> onChange { it.copy(homeBarCorner = v) } },
                valueText = { if (it * 2 >= s.homeBarHeight) "Full" else "$it dp" },
            )
            SwitchRow("One colour", "Logo and buttons without their own colours", s.homeBarMono) { v -> onChange { it.copy(homeBarMono = v) } }
            SwitchRow("Outline", "", s.homeBarOutline) { v -> onChange { it.copy(homeBarOutline = v) } }
            SwitchRow("Shadow", "", s.homeBarShadow) { v -> onChange { it.copy(homeBarShadow = v) } }
        } else {
            ActionRow("More options", "Height, corners, outline, shadow", { more = true }, icon = Icons.Rounded.Tune)
        }
    }

    Section("Bar buttons") {
        s.homeBarButtons.forEachIndexed { index, button ->
            ButtonRow(
                button = button,
                available = remember(button.extra) { extraAvailable(context, button.extra) },
                colourful = !s.homeBarMono,
                canUp = index > 0,
                canDown = index < s.homeBarButtons.lastIndex,
                onToggle = { on -> onChange { it.copy(homeBarButtons = it.homeBarButtons.map { b -> if (b.extra == button.extra) b.copy(on = on) else b }) } },
                onMove = { delta -> onChange { it.copy(homeBarButtons = it.homeBarButtons.moved(button.extra, delta)) } },
            )
        }
    }
}

private fun List<HomeBarButton>.moved(extra: HomeBarExtra, delta: Int): List<HomeBarButton> {
    val from = indexOfFirst { it.extra == extra }
    val to = from + delta
    if (from < 0 || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/** One extra button: its name and icon, arrows to move it, and an on/off switch. */
@Composable
private fun ButtonRow(
    button: HomeBarButton,
    available: Boolean,
    colourful: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    onToggle: (Boolean) -> Unit,
    onMove: (Int) -> Unit,
) {
    val name = extraLabel(button.extra)
    SettingRow(name, if (available) "" else "Not installed") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 60.dp, height = 28.dp).alpha(if (available) 1f else 0.45f), contentAlignment = Alignment.Center) {
                BarExtraIcon(button.extra, KirieTheme.colors.ink, colourful)
            }
            MoveButton(Icons.Rounded.KeyboardArrowUp, "Move $name up", canUp) { onMove(-1) }
            MoveButton(Icons.Rounded.KeyboardArrowDown, "Move $name down", canDown) { onMove(1) }
            Box(
                Modifier
                    .padding(start = 4.dp)
                    .toggleable(value = button.on, role = Role.Switch, onValueChange = onToggle)
                    .semantics { contentDescription = name },
            ) { KirieSwitch(button.on) }
        }
    }
}

@Composable
private fun MoveButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val alpha = animateFloatAsState(if (enabled) 1f else 0.3f, KirieMotion.effects(), label = "move")
    IconButton(onClick, Modifier.size(40.dp), enabled = enabled) {
        Icon(icon, contentDescription = label, tint = KirieTheme.colors.muted, modifier = Modifier.size(24.dp).graphicsLayer { this.alpha = alpha.value })
    }
}
