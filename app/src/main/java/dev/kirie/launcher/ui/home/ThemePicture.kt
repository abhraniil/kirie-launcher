package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.ui.common.LocalLookTools
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.common.WorkButton
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.settings.previewApps
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.DeepGrey
import dev.kirie.launcher.ui.theme.KirieColors
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.PaleGrey
import dev.kirie.launcher.ui.theme.kirieColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** All themes at once, each a small home screen with the person's own [apps] on the theme's wallpaper. */
@Composable
internal fun ThemeGrid(settings: LauncherSettings, apps: List<AppInfo>, ultimate: Boolean, onApply: (ThemePreset) -> Unit) {
    val shown = remember(apps, settings.hiddenApps) { previewApps(apps, settings.hiddenApps).take(DOCK_APPS + HOME_APPS) }
    val presets = if (ultimate) ThemePreset.ALL else ThemePreset.ALL.sortedBy {
        when {
            it.isFree -> 0
            it.id == "lagoon" -> 1
            else -> 2
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Also in one view on a low screen in landscape.
        val across = if (maxWidth >= 600.dp) ThemePreset.ALL.size else 3
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.chunked(across).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { preset ->
                        ThemeCard(preset, settings, shown, if (ultimate) null else if (preset.isFree) "Free" else "Ultimate", selected = preset.matches(settings), Modifier.weight(1f)) { onApply(preset) }
                    }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Under the themes: the wallpaper of the one in use, and the way back: to the look from before, or else to the one Kirie starts with. */
@Composable
internal fun ThemeExtras(settings: LauncherSettings, canUndo: Boolean, onUndo: () -> Unit, ultimate: Boolean, onStandard: () -> Unit) {
    val tools = LocalLookTools.current
    val inUse = ThemePreset.ALL.firstOrNull { (ultimate || it.isFree) && it.matches(settings) }
    val standard = remember(settings) { ThemePreset.standard(settings) == settings }
    if (inUse == null && standard && !canUndo) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        if (inUse != null && tools != null) {
            val job by tools.wallpaperWork.collectAsState()
            val work = job?.takeIf { it.first == inUse.wallpaper }?.second ?: Work.IDLE
            WorkButton("Use its wallpaper", work, { if (work == Work.IDLE) tools.setWallpaper(inUse.wallpaper) }, doneLabel = "Wallpaper set")
        } else {
            Spacer(Modifier.size(1.dp))
        }
        if (canUndo) TextAction("Undo", onUndo) else TextAction("Standard look", onStandard)
    }
}

/** A small home screen in the preset's look, with its name. The one in use has a ring. */
@Composable
private fun ThemeCard(preset: ThemePreset, settings: LauncherSettings, apps: List<AppInfo>, access: String?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            // The whole card, name included, not just the picture.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                // Smaller on a low screen, so all of them fit there too.
                .widthIn(max = if (LocalWindowInfo.current.containerSize.height < with(LocalDensity.current) { 720.dp.toPx() }) 74.dp else 100.dp)
                .border(2.5.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(20.dp))
                .padding(6.dp),
        ) {
            Box(Modifier.scaledDown(134.dp, 204.dp)) { MiniHome(preset, settings, apps) }
        }
        Text(
            preset.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, color = colors.ink),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
        )
        if (access != null) Text(
            access,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = colors.muted),
        )
    }
}

/** Laid out at [width] × [height], then drawn small enough for the width there is. */
private fun Modifier.scaledDown(width: Dp, height: Dp) = layout { measurable, constraints ->
    val full = measurable.measure(Constraints.fixed(width.roundToPx(), height.roundToPx()))
    val scale = constraints.maxWidth.toFloat() / full.width
    layout(constraints.maxWidth, (full.height * scale).roundToInt()) {
        full.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/** The theme's wallpaper with a clock, two rows of apps, the dock and the search bar. */
@Composable
private fun MiniHome(preset: ThemePreset, settings: LauncherSettings, apps: List<AppInfo>) {
    val tools = LocalLookTools.current
    val dark = KirieTheme.colors.dark
    val wallpaper = preset.wallpaper
    // An icon pack stays in place when a theme is chosen, so it is in the picture too.
    val look = remember(preset, settings.iconPack) { preset.apply(LauncherSettings(iconPack = settings.iconPack)) }
    val palette = remember(preset, dark) { kirieColors(Color(wallpaper.accent), dark) }
    val scene by produceState<ImageBitmap?>(null, preset) {
        value = withContext(Dispatchers.Default) { wallpaper.draw(SCENE_WIDTH, SCENE_HEIGHT).asImageBitmap() }
    }
    val icons by produceState(if (tools == null) apps.map { it.icon } else emptyList(), apps, look, dark) {
        if (tools != null) value = tools.icons(apps, look, wallpaper, ICON_PX)
    }
    val onWallpaper = Color(if (wallpaper.light) LabelColor.INK.argb else LabelColor.WHITE.argb)
    // Part of the picture, so it doesn't grow with the font size.
    val clockSize = with(LocalDensity.current) { 27.dp.toSp() }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(Color(wallpaper.accent)).clearAndSetSemantics { }) {
        scene?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Text(
                "10:00",
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = clockSize, color = onWallpaper),
                modifier = Modifier.padding(start = 5.dp, top = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            icons.drop(DOCK_APPS).chunked(ACROSS).forEach { row ->
                MiniRow(row, Modifier.padding(horizontal = 7.dp))
                Spacer(Modifier.height(9.dp))
            }
            Spacer(Modifier.height(1.dp))
            MiniRow(icons.take(DOCK_APPS), Modifier.background(dockFill(look.dockBackground, palette), RoundedCornerShape(14.dp)).padding(7.dp))
            Spacer(Modifier.height(6.dp))
            MiniBar(look.homeBarStyle, palette)
        }
    }
}

@Composable
private fun MiniRow(icons: List<ImageBitmap>, modifier: Modifier) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = modifier.fillMaxWidth().height(22.dp)) {
        icons.forEach { Image(it, contentDescription = null, modifier = Modifier.size(22.dp)) }
        // Keeps the columns in line when there are too few apps.
        repeat(ACROSS - icons.size) { Spacer(Modifier.size(22.dp)) }
    }
}

@Composable
private fun MiniBar(style: HomeBarStyle, palette: KirieColors) {
    val fill = when (style) {
        HomeBarStyle.PIXEL -> palette.sheet
        HomeBarStyle.GLASS -> Color.White.copy(alpha = 0.3f)
        HomeBarStyle.LIGHT -> PaleGrey
        HomeBarStyle.DARK -> DeepGrey
        HomeBarStyle.ACCENT -> palette.accent
    }
    val mark = when (style) {
        HomeBarStyle.GLASS, HomeBarStyle.DARK -> Color.White
        HomeBarStyle.LIGHT -> DeepGrey
        HomeBarStyle.PIXEL -> palette.ink
        HomeBarStyle.ACCENT -> palette.onAccent
    }
    Box(
        Modifier.fillMaxWidth().height(17.dp).background(fill, CircleShape).padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Box(Modifier.size(7.dp).background(mark.copy(alpha = 0.7f), CircleShape)) }
}

/** The dock's fill, as the home screen draws it. */
private fun dockFill(dock: DockBackground, palette: KirieColors): Brush = when (dock) {
    DockBackground.NONE -> SolidColor(Color.Transparent)
    DockBackground.PAPER -> SolidColor(palette.sheet.copy(alpha = 0.94f))
    DockBackground.TRANSLUCENT -> SolidColor(Color.White.copy(alpha = 0.2f))
    DockBackground.GLASS -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.2f)))
    DockBackground.INK -> SolidColor((if (palette.dark) palette.ground else palette.ink).copy(alpha = 0.62f))
}

private const val ACROSS = 4
private const val DOCK_APPS = 4
private const val HOME_APPS = 8

/** Pixels of the small pictures: enough for the width of a card on a sharp screen. */
private const val SCENE_WIDTH = 300
private const val SCENE_HEIGHT = 457
private const val ICON_PX = 72
