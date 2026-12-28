package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dev.kirie.launcher.data.HomeBarButton
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.home.BarExtraIcon
import dev.kirie.launcher.ui.home.extraAvailable
import dev.kirie.launcher.ui.theme.DeepGrey
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.PaleGrey

/** Home > Search bar: everything about it on one page. */
@Composable
internal fun SearchBarTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val accent = launcherAccent(s)
    Section("Search bar", keywords = "home show hide style") {
        SegmentedRow(
            "Position", listOf(null) + HomeBarPosition.entries, s.homeBarPosition.takeIf { s.homeSearchBar }, { if (it == null) "Off" else barPositionName(it) },
            { v -> onChange { if (v == null) it.copy(homeSearchBar = false) else it.copy(homeSearchBar = true, homeBarPosition = v) } },
            labelled = false,
        )
        if (!s.homeSearchBar) return@Section
        SwatchRow(
            "Colour", HomeBarStyle.entries, s.homeBarStyle, ::barStyleName, { v -> onChange { it.copy(homeBarStyle = v) } },
            checkColor = {
                when (it) {
                    HomeBarStyle.DARK -> Color.White
                    HomeBarStyle.ACCENT -> if (accent.luminance() > 0.36f) Color.Black else Color.White
                    else -> Color.Black
                }
            },
            labelled = false,
        ) { look, _ ->
            when (look) {
                HomeBarStyle.PIXEL -> disc(SolidColor(Color.White), rim = true)
                HomeBarStyle.GLASS -> disc(GlassDisc)
                HomeBarStyle.LIGHT -> disc(SolidColor(PaleGrey), rim = true)
                HomeBarStyle.DARK -> disc(SolidColor(DeepGrey), rim = true)
                HomeBarStyle.ACCENT -> disc(SolidColor(accent))
            }
        }
        SliderPair(
            { SliderRow("Opacity", s.homeBarOpacity, LauncherSettings.BAR_OPACITY_RANGE, step = 5, unit = "%", onValue = { v -> onChange { it.copy(homeBarOpacity = v) } }) },
            { SliderRow("Height", s.homeBarHeight, LauncherSettings.BAR_HEIGHT_RANGE, step = 2, unit = " dp", onValue = { v -> onChange { it.copy(homeBarHeight = v) } }) },
        )
        IconRow(
            "Buttons",
            remember { HomeBarExtra.entries.filter { extraAvailable(context, it) } },
            isOn = { extra -> s.homeBarButtons.any { it.extra == extra && it.on } },
            name = ::shortName,
            onTap = { extra -> onChange { it.copy(homeBarButtons = it.homeBarButtons.switched(extra)) } },
            columns = 6,
        ) { extra, on -> BarExtraIcon(extra, KirieTheme.colors.ink, colourful = on) }
        val hasGoogle = remember { SystemActions.hasGoogleApp(context) }
        SegmentedRow(
            "A tap opens", HomeBarTap.entries, s.homeBarTap, ::barTapName, { v -> onChange { it.copy(homeBarTap = v) } },
            description = if (s.homeBarTap == HomeBarTap.GOOGLE_APP && !hasGoogle) "Not installed, so Kirie search opens" else "",
        )
    }
}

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
    HomeBarExtra.PLAY_STORE -> "Store"; HomeBarExtra.DRAWER -> "Drawer"; HomeBarExtra.WEATHER -> "Weather"
}
