package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.Mincho

/** A live sample of the accent: a seal, a switch that's on, and a short underlined word. */
@Composable
internal fun AccentPreviewRow(accent: Color) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clearAndSetSemantics { },
    ) {
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(accent), contentAlignment = Alignment.Center) {
            Text("切", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.sheet))
        }
        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(38.dp).height(22.dp).clip(RoundedCornerShape(7.dp)).background(accent).padding(horizontal = 3.5.dp),
        ) {
            Box(Modifier.size(15.dp).clip(RoundedCornerShape(5.dp)).background(colors.sheet))
        }
        Column {
            Text("Kirie", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = accent))
            Box(Modifier.padding(top = 2.dp).width(34.dp).height(2.dp).background(accent))
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.width(64.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.well)) {
            Box(Modifier.width(40.dp).height(4.dp).background(accent))
        }
    }
}

private val SAMPLE_APPS = listOf("Camera", "Maps", "Music", "Notes")

/** Muted washi tones for the sample icons after the first, which takes the accent. */
private val SAMPLE_TINTS = listOf(Color(0xFF5F8A6E), Color(0xFF3E5C86), Color(0xFFC9A14A))

/**
 * A live sample of home-screen icons over a wallpaper-like strip, drawn with the chosen icon
 * shape and size and the chosen label font, size, colour and shadow.
 */
@Composable
internal fun LabelPreviewRow(s: LauncherSettings, accent: Color) {
    val family: FontFamily = when (s.labelFont) {
        LabelFont.SYSTEM -> FontFamily.Default
        LabelFont.GOTHIC -> Gothic
        LabelFont.MINCHO -> Mincho
    }
    val labelStyle = TextStyle(
        fontFamily = family,
        fontSize = s.labelSize.sp.sp,
        color = Color(s.labelColor.argb),
        shadow = if (s.labelShadow) Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 4f) else null,
    )
    val shape = if (s.iconShape == IconShape.SYSTEM) IconShape.SQUIRCLE else s.iconShape
    val iconDp = (s.iconSizeDp * 0.72f).dp
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(vertical = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF7D8B80), Color(0xFF3F4B55))))
            .padding(vertical = 12.dp)
            .clearAndSetSemantics { },
    ) {
        SAMPLE_APPS.forEachIndexed { i, name ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                Canvas(Modifier.size(iconDp)) {
                    val path = IconRenderer.path(shape, size.minDimension).asComposePath()
                    drawPath(path, if (i == 0) accent else SAMPLE_TINTS[i - 1])
                    // A small paper mark so the samples read as app icons, not blank tiles.
                    drawCircle(Color(0xFFF3EEE4).copy(alpha = 0.9f), size.minDimension * 0.16f)
                }
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = labelStyle, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
}
