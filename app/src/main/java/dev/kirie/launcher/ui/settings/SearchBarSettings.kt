package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeBarButton
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.home.BarExtraIcon
import dev.kirie.launcher.ui.home.extraAvailable
import dev.kirie.launcher.ui.home.extraLabel
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** Home > Search bar: where the bar sits, what it opens and its extra buttons. */
@Composable
internal fun SearchBarTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    Section("Search bar", keywords = "home") {
        ShowBarRow(s, onChange)
        if (s.homeSearchBar) {
            EnumSegments("Position", s.homeBarPosition, ::barPositionName) { v -> onChange { it.copy(homeBarPosition = v) } }
            BlockRow("Buttons", "voice lens date play store weather drawer") {
                RowText("Buttons", "", Modifier.padding(top = 6.dp))
                Row(Modifier.padding(vertical = 4.dp)) {
                    HomeBarExtra.entries.forEach { extra ->
                        if (remember(extra) { extraAvailable(context, extra) }) {
                            val on = s.homeBarButtons.any { it.extra == extra && it.on }
                            BarButton(extra, on, colourful = !s.homeBarMono, Modifier.weight(1f)) {
                                onChange { it.copy(homeBarButtons = it.homeBarButtons.switched(extra)) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (!s.homeSearchBar) return

    val hasGoogle = remember { SystemActions.hasGoogleApp(context) }
    Choices(
        "Search bar",
        listOf(
            Pick(
                "Tapping opens", Icons.Rounded.TouchApp, HomeBarTap.entries, s.homeBarTap, ::barTapName,
                note = if (s.homeBarTap == HomeBarTap.GOOGLE_APP && !hasGoogle) "Not installed: Kirie opens" else "",
                optionNote = {
                    when (it) {
                        HomeBarTap.GOOGLE_APP -> "Google's own search"
                        HomeBarTap.BROWSER -> "Your browser's search box"
                        HomeBarTap.KIRIE -> "Apps, contacts and the web"
                    }
                },
            ) { v -> onChange { it.copy(homeBarTap = v) } },
            enginePick(s, onChange),
        ),
    )
}

/** Home > Bar look: the search bar's colours, size and shape. */
@Composable
internal fun BarLookTopic(s: LauncherSettings, onChange: Change) {
    Section("Bar look", keywords = "search bar style") {
        if (!s.homeSearchBar) {
            // The search already lists it under Search bar.
            if (LocalSettingsQuery.current.isBlank()) ShowBarRow(s, onChange)
            return@Section
        }
        EnumSegments("Colour", s.homeBarStyle, ::barStyleName) { v -> onChange { it.copy(homeBarStyle = v) } }
        EnumSegments("Logo", s.homeBarLogo, ::barLogoName) { v -> onChange { it.copy(homeBarLogo = v) } }
        SwitchRow("Icons in one colour", "", s.homeBarMono) { v -> onChange { it.copy(homeBarMono = v) } }
        SliderRow("Opacity", s.homeBarOpacity, LauncherSettings.BAR_OPACITY_RANGE, step = 5, unit = "%", onValue = { v -> onChange { it.copy(homeBarOpacity = v) } })
        SliderRow("Height", s.homeBarHeight, LauncherSettings.BAR_HEIGHT_RANGE, step = 2, unit = " dp", onValue = { v -> onChange { it.copy(homeBarHeight = v) } })
        SliderRow(
            "Corners", s.homeBarCorner, LauncherSettings.BAR_CORNER_RANGE, step = 2, unit = " dp",
            onValue = { v -> onChange { it.copy(homeBarCorner = v) } },
            valueText = { if (it * 2 >= s.homeBarHeight) "Full" else "$it dp" },
        )
    }
}

@Composable
private fun ShowBarRow(s: LauncherSettings, onChange: Change) =
    SwitchRow("Show search bar", "", s.homeSearchBar) { v -> onChange { it.copy(homeSearchBar = v) } }

/** Which engine web searches go to, from the home bar and from the drawer. */
internal fun enginePick(s: LauncherSettings, onChange: Change) =
    Pick("Search engine", Icons.Rounded.TravelExplore, WebEngine.entries, s.webEngine, { it.label }) { v -> onChange { it.copy(webEngine = v) } }

/** Turns [extra] on, after the others that are on, or off. So the bar shows them in the order they were chosen. */
internal fun List<HomeBarButton>.switched(extra: HomeBarExtra): List<HomeBarButton> {
    val on = any { it.extra == extra && it.on }
    val others = filter { it.extra != extra }
    return if (on) others + HomeBarButton(extra, false)
    else others.filter { it.on } + HomeBarButton(extra, true) + others.filter { !it.on }
}

/** What a button is called under its icon, where there is room for one short word. */
private fun shortName(extra: HomeBarExtra) = when (extra) {
    HomeBarExtra.VOICE -> "Voice"; HomeBarExtra.LENS -> "Lens"; HomeBarExtra.DATE -> "Date"
    HomeBarExtra.PLAY_STORE -> "Play"; HomeBarExtra.DRAWER -> "Apps"; HomeBarExtra.WEATHER -> "Weather"
}

/** One extra button of the bar: tap it to add it to the bar or take it off. */
@Composable
private fun BarButton(extra: HomeBarExtra, on: Boolean, colourful: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val colors = KirieTheme.colors
    val fill by animateColorAsState(if (on) colors.chosen else Color.Transparent, KirieMotion.effects(), label = "bar-button")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(KirieShapes.Inner)
            .background(fill)
            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = extraLabel(extra) }
            .padding(vertical = 6.dp),
    ) {
        Box(Modifier.height(28.dp).alpha(if (on) 1f else 0.6f), contentAlignment = Alignment.Center) {
            BarExtraIcon(extra, colors.ink, colourful)
        }
        Text(
            shortName(extra),
            maxLines = 1,
            style = supportingStyle().copy(fontSize = 12.sp, lineHeight = 16.sp, color = if (on) colors.onAccentSoft else colors.muted),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
