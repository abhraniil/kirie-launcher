package dev.kirie.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.ui.theme.accentColor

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
    PaperSheet(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.navigationBarsPadding().padding(top = 18.dp, bottom = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Themes", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, color = colors.ink))
                Spacer(Modifier.weight(1f))
                if (canUndo) TextAction("Undo", onUndo)
                TextAction("More", onMore)
                TextAction("Done", color = colors.accent, onClick = onClose)
            }
            Text(
                "Tap one to try it. Your wallpaper, apps and widgets stay as they are.",
                style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp),
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 24.dp),
                modifier = Modifier.padding(top = 16.dp),
            ) {
                items(ThemePreset.ALL, key = { it.id }) { preset ->
                    ThemeCard(preset, selected = preset.matches(settings)) { onApply(preset) }
                }
            }
        }
    }
}

/** A tiny home screen in the preset's look: wallpaper, search bar, icons, dock and a drawer edge. */
@Composable
private fun ThemeCard(preset: ThemePreset, selected: Boolean, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    val context = LocalContext.current
    val look = remember(preset) { preset.apply(LauncherSettings()) }
    // Previews show the dark accent tones: they sit on a wallpaper, not on paper.
    val accent = remember(look.accent) {
        if (look.accent == Accent.WALLPAPER) accentColor(context, look.accent, dark = true) else Color(look.accent.dark)
    }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .width(118.dp)
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
            // The whole card, name included, not just the picture.
            .clickable(role = Role.RadioButton, onClickLabel = preset.title, onClick = onClick),
    ) {
        Box(
            Modifier
                .size(118.dp, 176.dp)
                .clip(shape)
                .background(Brush.linearGradient(preset.swatch.map { Color(it) }))
                .border(if (selected) 2.5.dp else 1.dp, if (selected) colors.accent else colors.line, shape),
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
                MiniBar(look.homeBarStyle, accent)
                Spacer(Modifier.height(14.dp))
                repeat(2) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        repeat(4) { i -> MiniIcon(look, accent, (row * 4 + i)) }
                    }
                }
                Spacer(Modifier.weight(1f))
                // The dock.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when (look.dockBackground) {
                                DockBackground.NONE -> Color.Transparent
                                DockBackground.PAPER -> Color(0xFFF3EBDD).copy(alpha = 0.9f)
                                DockBackground.TRANSLUCENT -> Color.White.copy(alpha = 0.22f)
                                DockBackground.GLASS -> Color.White.copy(alpha = 0.32f)
                                DockBackground.INK -> Color(0xFF1F2A2F).copy(alpha = 0.8f)
                            },
                        )
                        .padding(5.dp),
                ) { repeat(4) { i -> MiniIcon(look, accent, 8 + i) } }
            }
            // The drawer's top edge peeking up from the bottom.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(drawerColor(look.drawerBackground)),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(18.dp, 3.dp).background(accent, CircleShape)) }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).background(colors.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, contentDescription = "In use", tint = colors.onAccent, modifier = Modifier.size(14.dp)) }
            }
        }
        Text(
            preset.title,
            maxLines = 1,
            style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.ink),
            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
        )
        Text(
            preset.description,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Gothic, fontSize = 11.sp, lineHeight = 14.sp, color = colors.muted),
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

@Composable
private fun MiniBar(style: HomeBarStyle, accent: Color) {
    val fill = when (style) {
        HomeBarStyle.PIXEL -> Color.White.copy(alpha = 0.9f)
        HomeBarStyle.GLASS -> Color.White.copy(alpha = 0.25f)
        HomeBarStyle.LIGHT -> Color(0xFFF3F1EE)
        HomeBarStyle.DARK -> Color(0xFF1C1F21)
        HomeBarStyle.ACCENT -> accent
    }
    Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(fill))
}

// Stand-in app colours for the preview icons: bright, like real app icons.
private val IconColors = listOf(
    0xFF4285F4, 0xFF34A853, 0xFFFBBC05, 0xFFEA4335, 0xFF7C4DFF, 0xFF00BFA5, 0xFFFF6D00, 0xFFE91E63,
    0xFF29B6F6, 0xFF66BB6A, 0xFFFFCA28, 0xFFAB47BC,
).map { Color(it) }

@Composable
private fun MiniIcon(look: LauncherSettings, accent: Color, index: Int) {
    val shape = miniShape(look.iconShape)
    val fill = if (look.themedIcons) Color(0xFFF1EADD) else IconColors[index % IconColors.size]
    Box(Modifier.size(17.dp).clip(shape).background(fill), contentAlignment = Alignment.Center) {
        if (look.themedIcons) Box(Modifier.size(7.dp).background(if (index % 3 == 0) accent else Color(0xFF2F3D43), CircleShape))
    }
}

private fun miniShape(shape: IconShape): Shape = when (shape) {
    IconShape.SYSTEM, IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(38)
    IconShape.ROUNDED -> RoundedCornerShape(24)
    IconShape.SQUARE -> RoundedCornerShape(8)
    IconShape.TEARDROP -> RoundedCornerShape(50, 50, 12, 50)
}

private fun drawerColor(bg: DrawerBackground): Color = when (bg) {
    DrawerBackground.PAPER -> Color(0xFFF6F1E7)
    DrawerBackground.TRANSLUCENT -> Color.White.copy(alpha = 0.5f)
    DrawerBackground.INK -> Color(0xFF1E1B19)
    DrawerBackground.CLEAR -> Color.Black.copy(alpha = 0.3f)
}
