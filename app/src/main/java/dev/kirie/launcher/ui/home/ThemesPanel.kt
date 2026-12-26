package dev.kirie.launcher.ui.home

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.icons.ThemedPalette
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.common.KirieIconButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieColors
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.ui.theme.accentColor
import dev.kirie.launcher.ui.theme.kirieColors
import kotlin.math.roundToInt

/**
 * A low sheet of one-tap looks over the home screen, so each one can be tried and seen at once
 * behind it. Only the look changes (see [ThemePreset]); Undo puts back the look from before the
 * sheet was opened.
 */
@Composable
fun ThemesPanel(
    settings: LauncherSettings,
    onApply: (ThemePreset) -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val inUse = ThemePreset.ALL.firstOrNull { it.matches(settings) }
    KirieSheet(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(Modifier.navigationBarsPadding().padding(top = 20.dp, bottom = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Themes",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.5).sp, color = colors.ink),
                    modifier = Modifier.weight(1f),
                )
                if (canUndo) KirieButton("Undo", onUndo, icon = Icons.AutoMirrored.Rounded.Undo)
                KirieIconButton(Icons.Rounded.Tune, "More look settings", onMore)
                KirieIconButton(Icons.Rounded.Close, "Close themes", onClose)
            }
            Text(
                inUse?.description ?: "Tap one to try it on the home screen behind.",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            // All of them at once, also on a low screen in landscape.
            BoxWithConstraints(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                val across = if (maxWidth >= 600.dp) ThemePreset.ALL.size else 4
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreset.ALL.chunked(across).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { preset ->
                                ThemeCard(preset, selected = preset == inUse, Modifier.weight(1f)) { onApply(preset) }
                            }
                            repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/** A small home screen in the preset's look, with its name. The one in use has a ring and a tick. */
@Composable
private fun ThemeCard(preset: ThemePreset, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            // The whole card, name included, not just the picture.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .widthIn(max = 104.dp)
                .border(2.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(20.dp))
                .padding(4.dp),
        ) {
            Box(Modifier.scaledDown(134.dp, 214.dp)) { MiniHome(preset) }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).background(colors.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(14.dp)) }
            }
        }
        Text(
            preset.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (selected) colors.accent else colors.ink),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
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

/** The preview: a stand-in wallpaper with a clock, two rows of icons, the dock and the search bar. */
@Composable
private fun MiniHome(preset: ThemePreset) {
    val context = LocalContext.current
    val dark = KirieTheme.colors.dark
    val look = remember(preset) { preset.apply(LauncherSettings()) }
    val palette = remember(look.accent, dark) { kirieColors(accentColor(context, look.accent, dark), dark) }
    val scene = remember(preset) { preset.swatch.map { Color(it) } }
    // Part of the picture, so it doesn't grow with the font size.
    val clockSize = with(LocalDensity.current) { 30.dp.toSp() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(26.dp))
            .drawBehind {
                drawRect(Brush.linearGradient(scene))
                // A sun and a hill of light, so it reads as a wallpaper and not as a swatch.
                val sun = Offset(size.width * 0.85f, size.height * 0.2f)
                drawCircle(Brush.radialGradient(listOf(scene.first(), scene.first().copy(alpha = 0f)), sun, size.width * 0.7f), size.width * 0.7f, sun)
                drawCircle(scene.last().copy(alpha = 0.45f), size.width * 0.9f, Offset(size.width * 0.15f, size.height * 1.05f))
            }
            .padding(10.dp)
            .clearAndSetSemantics { },
    ) {
        Text(
            "9:41",
            style = TextStyle(
                fontFamily = when (look.labelFont) { LabelFont.SYSTEM -> Brand; LabelFont.GOTHIC -> Gothic; LabelFont.MINCHO -> Mincho },
                fontWeight = FontWeight.SemiBold,
                fontSize = clockSize,
                color = Color(look.labelColor.argb),
            ),
            modifier = Modifier.padding(top = 10.dp),
        )
        Spacer(Modifier.weight(1f))
        MiniRow(look, HomeApps.take(4), Modifier.padding(horizontal = 7.dp))
        Spacer(Modifier.height(9.dp))
        MiniRow(look, HomeApps.drop(4), Modifier.padding(horizontal = 7.dp))
        Spacer(Modifier.height(10.dp))
        MiniRow(look, DockApps, Modifier.background(dockFill(look.dockBackground, palette), RoundedCornerShape(14.dp)).padding(7.dp))
        Spacer(Modifier.height(7.dp))
        MiniBar(look.homeBarStyle, palette)
    }
}

private class MiniApp(val icon: ImageVector, argb: Long) {
    val color = Color(argb)
}

// Stand-in apps in bright colours, like real app icons.
private val HomeApps = listOf(
    MiniApp(Icons.Rounded.DateRange, 0xFF4285F4), MiniApp(Icons.Rounded.LocationOn, 0xFF34A853),
    MiniApp(Icons.Rounded.MusicNote, 0xFFEA4335), MiniApp(Icons.Rounded.Cloud, 0xFF29A3E0),
    MiniApp(Icons.Rounded.Favorite, 0xFFE0457B), MiniApp(Icons.Rounded.ShoppingCart, 0xFFF29900),
    MiniApp(Icons.Rounded.Star, 0xFF7C4DFF), MiniApp(Icons.Rounded.Settings, 0xFF5F6B7A),
)
private val DockApps = listOf(
    MiniApp(Icons.Rounded.Call, 0xFF1E9E62), MiniApp(Icons.Rounded.Email, 0xFF3D6FE0),
    MiniApp(Icons.Rounded.PlayArrow, 0xFFE53935), MiniApp(Icons.Rounded.CameraAlt, 0xFF37474F),
)

@Composable
private fun MiniRow(look: LauncherSettings, apps: List<MiniApp>, modifier: Modifier) {
    val shape = miniShape(look.iconShape)
    // The same plate and ink that IconRenderer gives themed icons.
    val themed = when {
        !look.themedIcons -> null
        KirieTheme.colors.dark -> ThemedPalette.Dark
        else -> ThemedPalette.Light
    }
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = modifier.fillMaxWidth()) {
        apps.forEach { app ->
            Box(
                Modifier.size(21.dp).background(if (themed != null) Color(themed.plate) else app.color, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(app.icon, contentDescription = null, tint = if (themed != null) Color(themed.ink) else Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun MiniBar(style: HomeBarStyle, palette: KirieColors) {
    val fill = when (style) {
        HomeBarStyle.PIXEL -> palette.sheet
        HomeBarStyle.GLASS -> Color.White.copy(alpha = 0.3f)
        HomeBarStyle.LIGHT -> Color(0xFFF3F1EE)
        HomeBarStyle.DARK -> Color(0xFF1C1F21)
        HomeBarStyle.ACCENT -> palette.accent
    }
    val mark = when (style) {
        HomeBarStyle.GLASS -> Color.White
        HomeBarStyle.ACCENT -> palette.onAccent
        else -> palette.accent
    }
    Box(
        Modifier.fillMaxWidth().height(18.dp).background(fill, CircleShape).padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Box(Modifier.size(8.dp).background(mark, CircleShape)) }
}

/** The dock's fill, as the home screen draws it. */
private fun dockFill(dock: DockBackground, palette: KirieColors): Brush = when (dock) {
    DockBackground.NONE -> SolidColor(Color.Transparent)
    DockBackground.PAPER -> SolidColor(palette.sheet.copy(alpha = 0.94f))
    DockBackground.TRANSLUCENT -> SolidColor(Color.White.copy(alpha = 0.2f))
    DockBackground.GLASS -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.2f)))
    DockBackground.INK -> SolidColor((if (palette.dark) palette.ground else palette.ink).copy(alpha = 0.62f))
}

private fun miniShape(shape: IconShape): Shape = when (shape) {
    IconShape.SYSTEM, IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(38)
    IconShape.ROUNDED -> RoundedCornerShape(24)
    IconShape.SQUARE -> RoundedCornerShape(8)
    IconShape.TEARDROP -> RoundedCornerShape(50, 50, 12, 50)
}
