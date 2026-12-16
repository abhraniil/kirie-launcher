package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeBarButton
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarLogo
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.home.BarExtraIcon
import dev.kirie.launcher.ui.home.HomeSearchBar
import dev.kirie.launcher.ui.home.extraAvailable
import dev.kirie.launcher.ui.home.extraLabel
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * Home tab > Search bar: a live preview of the bar, then what it opens, where it sits, how it
 * looks, and its extra buttons (on/off and order), in the spirit of Nova's desktop bar screen.
 */
@Composable
internal fun SearchBarSections(
    numerals: List<String>,
    s: LauncherSettings,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val context = LocalContext.current
    Section(numerals[0], "Search bar", icon = GlyphSearch) {
        // The preview shows once, at the top, rather than above every section.
        if (s.homeSearchBar) BarPreview(s)
        SwitchRow("Show search bar", "", s.homeSearchBar) { v -> onChange { it.copy(homeSearchBar = v) } }
        if (s.homeSearchBar) {
            val hasGoogle = remember { SystemActions.hasGoogleApp(context) }
            PickerRow(
                "Tapping opens", HomeBarTap.entries, s.homeBarTap, ::tapName,
                { v -> onChange { it.copy(homeBarTap = v) } },
                description = when (s.homeBarTap) {
                    HomeBarTap.GOOGLE_APP -> if (hasGoogle) "Google's search, like on a Pixel" else "Google app isn't installed, so Kirie's search opens"
                    HomeBarTap.BROWSER -> "Your browser's search box (Chrome's, if Chrome is your browser)"
                    HomeBarTap.KIRIE -> "Apps, contacts and the web in Kirie"
                },
            )
            EnumSegments("Position", s.homeBarPosition, ::positionName) { v -> onChange { it.copy(homeBarPosition = v) } }
            PickerRow(
                "Search engine", WebEngine.entries, s.webEngine, { it.label }, { v -> onChange { it.copy(webEngine = v) } },
                description = "For Kirie's search and voice",
            )
        }
    }
    if (!s.homeSearchBar) return

    // The finer shape and finish options wait behind "More options"; a search shows them all.
    var moreLook by rememberSaveable { mutableStateOf(false) }
    val showMore = moreLook || LocalSettingsQuery.current.isNotBlank()
    Section(numerals[1], "Bar look", icon = GlyphColour) {
        PickerRow("Colour", HomeBarStyle.entries, s.homeBarStyle, ::styleName, { v -> onChange { it.copy(homeBarStyle = v) } })
        StepperRow(
            "Opacity", s.homeBarOpacity, LauncherSettings.BAR_OPACITY_RANGE,
            onValue = { v -> onChange { it.copy(homeBarOpacity = v) } }, step = 10, unit = "%",
        )
        EnumSegments("Logo", s.homeBarLogo, { logoName(it, s.webEngine) }) { v -> onChange { it.copy(homeBarLogo = v) } }
        if (!showMore) {
            ActionRow("More options", "Height, corners, monochrome, outline, shadow", { moreLook = true })
            return@Section
        }
        StepperRow(
            "Height", s.homeBarHeight, LauncherSettings.BAR_HEIGHT_RANGE,
            onValue = { v -> onChange { it.copy(homeBarHeight = v) } }, step = 2, unit = "dp",
        )
        StepperRow(
            "Corner radius", s.homeBarCorner, LauncherSettings.BAR_CORNER_RANGE,
            onValue = { v -> onChange { it.copy(homeBarCorner = v) } }, step = 2, unit = "dp",
            description = if (s.homeBarCorner * 2 >= s.homeBarHeight) "Full pill" else "",
        )
        SwitchRow("Monochrome", "Logo and buttons in one colour", s.homeBarMono) { v -> onChange { it.copy(homeBarMono = v) } }
        SwitchRow("Outline", "A thin line round the bar", s.homeBarOutline) { v -> onChange { it.copy(homeBarOutline = v) } }
        SwitchRow("Shadow", "Lifts the bar off the wallpaper", s.homeBarShadow) { v -> onChange { it.copy(homeBarShadow = v) } }
    }

    Section(numerals[2], "Bar buttons", note = "Use the arrows to change the order. Lens opens the Google Lens app, or Google's search screen (Lens is one tap there) if that app isn't installed. Play Store only shows when it's installed.", icon = GlyphAdd) {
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

/** The bar as it will look, over a dusk gradient that stands in for the wallpaper. */
@Composable
private fun BarPreview(s: LauncherSettings) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(top = 12.dp, bottom = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3B4A6B), Color(0xFF8E6C88), Color(0xFFD9A07B))))
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        HomeSearchBar(settings = s, onSearch = {}, onExtra = {})
    }
}

/** One extra button: its icon, name, up/down arrows and an on/off switch. */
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
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (available) 1f else 0.45f),
    ) {
        Box(Modifier.size(width = 60.dp, height = 28.dp), contentAlignment = Alignment.CenterStart) {
            BarExtraIcon(button.extra, colors.ink, colourful)
        }
        Text(
            extraLabel(button.extra) + if (available) "" else " (not installed)",
            style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.ink),
            modifier = Modifier.weight(1f),
        )
        Arrow("Move ${extraLabel(button.extra)} up", up = true, enabled = canUp) { onMove(-1) }
        Arrow("Move ${extraLabel(button.extra)} down", up = false, enabled = canDown) { onMove(1) }
        Spacer(Modifier.width(6.dp))
        MiniSwitch(button.on, onToggle)
    }
}

@Composable
private fun Arrow(label: String, up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp, 44.dp)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
    ) {
        Canvas(Modifier.size(14.dp)) {
            val c = if (enabled) colors.muted else colors.muted.copy(alpha = 0.3f)
            val w = size.width
            val stroke = 1.6.dp.toPx()
            val (tip, base) = if (up) 0.3f to 0.7f else 0.7f to 0.3f
            drawLine(c, Offset(w * 0.15f, w * base), Offset(w * 0.5f, w * tip), stroke, StrokeCap.Round)
            drawLine(c, Offset(w * 0.5f, w * tip), Offset(w * 0.85f, w * base), stroke, StrokeCap.Round)
        }
    }
}

/** The same small switch as [SwitchRow], for rows that carry other controls too. */
@Composable
private fun MiniSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = KirieTheme.colors
    val trackShape = RoundedCornerShape(7.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp, 44.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start,
            modifier = Modifier
                .width(38.dp)
                .height(22.dp)
                .clip(trackShape)
                .then(if (checked) Modifier.background(colors.accent) else Modifier.border(1.5.dp, colors.muted, trackShape))
                .padding(horizontal = 3.5.dp),
        ) {
            Box(
                Modifier
                    .size(15.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (checked) colors.sheet else colors.muted),
            )
        }
    }
}

private fun tapName(v: HomeBarTap) = when (v) {
    HomeBarTap.GOOGLE_APP -> "Google app"
    HomeBarTap.BROWSER -> "Browser"
    HomeBarTap.KIRIE -> "Kirie search"
}

private fun positionName(v: HomeBarPosition) = when (v) {
    HomeBarPosition.TOP -> "Top"
    HomeBarPosition.ABOVE_DOCK -> "Above dock"
    HomeBarPosition.BELOW_DOCK -> "Below dock"
}

private fun logoName(v: HomeBarLogo, engine: WebEngine) = when (v) {
    HomeBarLogo.ENGINE -> if (engine == WebEngine.GOOGLE) "Google" else "Engine"
    HomeBarLogo.KIRIE -> "Kirie"
    HomeBarLogo.MAGNIFIER -> "Loupe"
    HomeBarLogo.NONE -> "None"
}

private fun styleName(v: HomeBarStyle) = when (v) {
    HomeBarStyle.PIXEL -> "Pixel"
    HomeBarStyle.GLASS -> "Glass"
    HomeBarStyle.LIGHT -> "Light"
    HomeBarStyle.DARK -> "Dark"
    HomeBarStyle.ACCENT -> "Accent"
}
