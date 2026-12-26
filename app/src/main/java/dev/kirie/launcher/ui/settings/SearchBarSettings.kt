package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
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
import dev.kirie.launcher.data.HomeBarLogo
import dev.kirie.launcher.data.HomeBarPosition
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

/** Home > Search bar: whether it shows and where, how solid it is, and the way to its looks. */
@Composable
internal fun SearchBarTopic(s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    Section("Search bar", keywords = "home show hide") {
        SegmentedRow(
            "Position", listOf(null) + HomeBarPosition.entries, s.homeBarPosition.takeIf { s.homeSearchBar }, { if (it == null) "Off" else barPositionName(it) },
            { v -> onChange { if (v == null) it.copy(homeSearchBar = false) else it.copy(homeSearchBar = true, homeBarPosition = v) } },
            labelled = false,
        )
        if (s.homeSearchBar) {
            SliderRow("Opacity", s.homeBarOpacity, LauncherSettings.BAR_OPACITY_RANGE, step = 5, unit = "%", onValue = { v -> onChange { it.copy(homeBarOpacity = v) } })
            NavRow("More", "Colour, size, buttons") { open("bar/more") }
        }
    }
}

/** Home > Search bar > Bar look: its colour, size and buttons. */
@Composable
internal fun BarLookTopic(s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    if (!s.homeSearchBar) return
    val context = LocalContext.current
    Section("Bar look", keywords = "search bar style") {
        EnumSegments("Colour", s.homeBarStyle, ::barStyleName, labelled = false) { v -> onChange { it.copy(homeBarStyle = v) } }
        SliderRow("Height", s.homeBarHeight, LauncherSettings.BAR_HEIGHT_RANGE, step = 2, unit = " dp", onValue = { v -> onChange { it.copy(homeBarHeight = v) } })
        SliderRow(
            "Corners", s.homeBarCorner, LauncherSettings.BAR_CORNER_RANGE, step = 2, unit = " dp",
            onValue = { v -> onChange { it.copy(homeBarCorner = v) } },
            valueText = { if (it * 2 >= s.homeBarHeight) "Full" else "$it dp" },
        )
        BlockRow("Buttons", "voice lens date play store weather drawer") {
            if (inSearch()) RowText("Buttons", "", Modifier.padding(top = 6.dp))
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
        NavRow("More", "Logo, search engine") { open("bar/tap") }
    }
}

/** Home > Search bar > Bar look > Bar search: its logo, and where a search goes. */
@Composable
internal fun BarSearchTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val hasGoogle = remember { SystemActions.hasGoogleApp(context) }
    Section("Bar search", keywords = "search bar") {
        if (s.homeSearchBar) {
            PickerRow("Logo", HomeBarLogo.entries, s.homeBarLogo, ::barLogoName, { v -> onChange { it.copy(homeBarLogo = v) } })
            SwitchRow("Icons in one colour", "", s.homeBarMono) { v -> onChange { it.copy(homeBarMono = v) } }
            PickerRow(
                "Tapping opens", HomeBarTap.entries, s.homeBarTap, ::barTapName, { v -> onChange { it.copy(homeBarTap = v) } },
                description = if (s.homeBarTap == HomeBarTap.GOOGLE_APP && !hasGoogle) "Not installed, so Kirie search opens" else "",
                optionNote = {
                    when (it) {
                        HomeBarTap.GOOGLE_APP -> "Google's own search"
                        HomeBarTap.BROWSER -> "Your browser's search box"
                        HomeBarTap.KIRIE -> "Apps, contacts and the web"
                    }
                },
            )
            EngineRow(s, onChange)
        }
    }
}

/** Which engine web searches go to, from the home bar and from the drawer. */
@Composable
internal fun EngineRow(s: LauncherSettings, onChange: Change) =
    PickerRow("Search engine", WebEngine.entries, s.webEngine, { it.label }, { v -> onChange { it.copy(webEngine = v) } })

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
    val fill by animateColorAsState(if (on) colors.accentSoft else Color.Transparent, KirieMotion.effects(), label = "bar-button")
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
