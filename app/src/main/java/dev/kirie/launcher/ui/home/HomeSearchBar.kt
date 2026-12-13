package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeBarLogo
import dev.kirie.launcher.data.HomeBarShape
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.ui.settings.Seal
import dev.kirie.launcher.ui.theme.KirieTheme

private val BAR_HEIGHT = 50.dp

/**
 * The Pixel-style search bar on the home screen. Its shape, fill, opacity, logo and mic follow
 * the settings. Tapping it opens Kirie's search with the keyboard up; the mic asks for a spoken
 * query and sends it straight to the chosen engine.
 */
@Composable
fun HomeSearchBar(
    settings: LauncherSettings,
    onSearch: () -> Unit,
    onVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val alpha = settings.homeBarOpacity / 100f
    val (fill, content) = when (settings.homeBarStyle) {
        HomeBarStyle.GLASS -> Color.White.copy(alpha = 0.22f * alpha + 0.04f) to Color.White
        HomeBarStyle.LIGHT -> Color(0xFFF3F1EE).copy(alpha = alpha) to Color(0xFF4A5053)
        HomeBarStyle.DARK -> Color(0xFF1C1F21).copy(alpha = alpha) to Color(0xFFE8E6E3)
        HomeBarStyle.ACCENT -> colors.accent.copy(alpha = alpha) to colors.onAccent
    }
    val shape = when (settings.homeBarShape) {
        HomeBarShape.PILL -> RoundedCornerShape(BAR_HEIGHT / 2)
        HomeBarShape.ROUNDED -> RoundedCornerShape(14.dp)
        HomeBarShape.SQUARE -> RoundedCornerShape(4.dp)
    }
    val engine = settings.webEngine
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .clip(shape)
            .background(fill)
            .clickable(role = Role.Button, onClickLabel = "Search", onClick = onSearch)
            .padding(start = 14.dp, end = 4.dp),
    ) {
        when (settings.homeBarLogo) {
            HomeBarLogo.ENGINE -> EngineMark(engine, content)
            HomeBarLogo.KIRIE -> Seal(26.dp)
            HomeBarLogo.MAGNIFIER -> Magnifier(content, Modifier.size(20.dp))
            HomeBarLogo.NONE -> Unit
        }
        Text(
            "Search",
            color = content.copy(alpha = 0.72f),
            // On glass, a soft shadow keeps the white text readable over light wallpaper.
            style = TextStyle(
                fontSize = 16.sp,
                shadow = if (settings.homeBarStyle == HomeBarStyle.GLASS) Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 4f) else null,
            ),
            modifier = Modifier
                .padding(start = if (settings.homeBarLogo == HomeBarLogo.NONE) 6.dp else 12.dp)
                .weight(1f),
        )
        if (settings.homeBarMic) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Search by voice", onClick = onVoice),
            ) { Mic(content, Modifier.size(20.dp)) }
        } else {
            Spacer(Modifier.width(10.dp))
        }
    }
}

/** The engine's own letter in its colour; Google's G gets its four colours. */
@Composable
private fun EngineMark(engine: WebEngine, fallback: Color) {
    if (engine.mark.isEmpty()) {
        Magnifier(fallback, Modifier.size(20.dp))
        return
    }
    val style = if (engine == WebEngine.GOOGLE) {
        TextStyle(
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            brush = Brush.sweepGradient(
                listOf(Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853), Color(0xFF4285F4), Color(0xFF4285F4), Color(0xFFEA4335)),
            ),
        )
    } else {
        TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(26.dp)
            .then(if (engine == WebEngine.GOOGLE) Modifier else Modifier.background(Color(engine.argb), CircleShape)),
    ) { Text(engine.mark, style = style) }
}

@Composable
private fun Magnifier(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 2.dp.toPx()
        val r = size.minDimension * 0.32f
        val c = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color, radius = r, center = c, style = Stroke(stroke))
        drawLine(color, Offset(c.x + r * 0.75f, c.y + r * 0.75f), Offset(size.width * 0.9f, size.height * 0.9f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun Mic(color: Color, modifier: Modifier) {
    Canvas(modifier) { drawMic(color) }
}

private fun DrawScope.drawMic(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = 1.9.dp.toPx()
    // Capsule head.
    val capW = w * 0.36f
    val capH = h * 0.56f
    drawRoundRect(color, Offset((w - capW) / 2, h * 0.04f), Size(capW, capH), CornerRadius(capW / 2))
    // Cradle arc, stem and base.
    val arcW = w * 0.62f
    drawArc(
        color, startAngle = 0f, sweepAngle = 180f, useCenter = false,
        topLeft = Offset((w - arcW) / 2, h * 0.24f), size = Size(arcW, h * 0.5f),
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    drawLine(color, Offset(w / 2, h * 0.74f), Offset(w / 2, h * 0.92f), stroke, StrokeCap.Round)
}
