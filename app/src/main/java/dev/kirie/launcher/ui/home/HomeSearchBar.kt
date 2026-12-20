package dev.kirie.launcher.ui.home

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarLogo
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.settings.Seal
import dev.kirie.launcher.ui.theme.KirieTheme

private val G_BLUE = Color(0xFF4285F4)
private val G_RED = Color(0xFFEA4335)
private val G_YELLOW = Color(0xFFFBBC05)
private val G_GREEN = Color(0xFF34A853)

/**
 * The home search bar. The default PIXEL style copies the Pixel launcher's bar: a pill tinted
 * from the wallpaper colours (Android 12+) that follows light/dark mode, with the four-colour
 * Google G, and Google's colour mic and Lens buttons. The other styles are Kirie's own fills.
 * Size, corners, outline, shadow and the extra buttons on the right all come from settings.
 * What a tap on the bar opens is up to the caller ([onSearch]); each button calls [onExtra].
 */
@Composable
fun HomeSearchBar(
    settings: LauncherSettings,
    onSearch: () -> Unit,
    onExtra: (HomeBarExtra) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val context = LocalContext.current
    val alpha = settings.homeBarOpacity / 100f
    val pixel = settings.homeBarStyle == HomeBarStyle.PIXEL
    val colourful = !settings.homeBarMono
    // Auto labels are dark over a light wallpaper; white on the see-through bar would vanish too.
    val darkOnGlass = settings.homeBarStyle == HomeBarStyle.GLASS && LocalIconStyle.current.darkLabels
    val (fill, content) = when (settings.homeBarStyle) {
        HomeBarStyle.PIXEL -> pixelColors(isSystemInDarkTheme()).let { (f, c) -> f.copy(alpha = alpha) to c }
        HomeBarStyle.GLASS -> Color.White.copy(alpha = 0.22f * alpha + 0.04f) to if (darkOnGlass) Color(LabelColor.INK.argb) else Color.White
        HomeBarStyle.LIGHT -> Color(0xFFF3F1EE).copy(alpha = alpha) to Color(0xFF4A5053)
        HomeBarStyle.DARK -> Color(0xFF1C1F21).copy(alpha = alpha) to Color(0xFFE8E6E3)
        HomeBarStyle.ACCENT -> colors.accent.copy(alpha = alpha) to colors.onAccent
    }
    val height = settings.homeBarHeight.dp
    val shape = RoundedCornerShape(minOf(settings.homeBarCorner.dp, height / 2))
    // Buttons whose app is missing (Lens, Play Store) are left out. Re-checked when settings change.
    val extras = remember(settings.homeBarButtons) {
        settings.homeBarButtons.filter { it.on && extraAvailable(context, it.extra) }.map { it.extra }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (settings.homeBarShadow) Modifier.shadow(6.dp, shape, clip = false) else Modifier)
            .clip(shape)
            .background(fill)
            .then(if (settings.homeBarOutline) Modifier.border(1.2.dp, content.copy(alpha = 0.55f), shape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = "Search", onClick = onSearch)
            .padding(start = if (pixel) 16.dp else 14.dp, end = 4.dp),
    ) {
        when (settings.homeBarLogo) {
            HomeBarLogo.ENGINE -> EngineMark(settings.webEngine, content, colourful)
            HomeBarLogo.KIRIE -> Seal(26.dp)
            HomeBarLogo.MAGNIFIER -> Magnifier(content, Modifier.size(20.dp))
            HomeBarLogo.NONE -> Unit
        }
        if (pixel) {
            // The Pixel bar has no hint text: just the G on the left and the buttons on the right.
            Spacer(Modifier.weight(1f))
        } else {
            Text(
                "Search",
                color = content.copy(alpha = 0.72f),
                // On glass, a soft shadow keeps the white text readable over light wallpaper.
                style = TextStyle(
                    fontSize = 16.sp,
                    shadow = if (settings.homeBarStyle == HomeBarStyle.GLASS && !darkOnGlass) Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 4f) else null,
                ),
                modifier = Modifier
                    .padding(start = if (settings.homeBarLogo == HomeBarLogo.NONE) 6.dp else 12.dp)
                    .weight(1f),
            )
        }
        extras.forEach { extra ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(when (extra) { HomeBarExtra.DATE -> 56.dp; HomeBarExtra.WEATHER -> 64.dp; else -> 44.dp }, 44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = extraLabel(extra), onClick = { onExtra(extra) }),
            ) { BarExtraIcon(extra, content, colourful) }
        }
        if (extras.isEmpty()) Spacer(Modifier.width(10.dp))
    }
}

/** Whether [extra] can work on this phone: Lens and Play Store need their apps. */
fun extraAvailable(context: Context, extra: HomeBarExtra): Boolean = when (extra) {
    HomeBarExtra.LENS -> SystemActions.lensIntent(context) != null
    HomeBarExtra.PLAY_STORE -> SystemActions.playStoreIntent(context) != null
    else -> true
}

fun extraLabel(extra: HomeBarExtra): String = when (extra) {
    HomeBarExtra.VOICE -> "Voice search"
    HomeBarExtra.LENS -> "Google Lens"
    HomeBarExtra.DATE -> "Date"
    HomeBarExtra.PLAY_STORE -> "Play Store"
    HomeBarExtra.DRAWER -> "App drawer"
    HomeBarExtra.WEATHER -> "Weather"
}

/** The icon for one of the bar's buttons, also used by the settings list. */
@Composable
fun BarExtraIcon(extra: HomeBarExtra, color: Color, colourful: Boolean) {
    when (extra) {
        HomeBarExtra.VOICE -> Mic(color, colourful, Modifier.size(24.dp))
        HomeBarExtra.LENS -> Lens(color, colourful, Modifier.size(24.dp))
        HomeBarExtra.DATE -> DateChip(color)
        HomeBarExtra.PLAY_STORE -> PlayStoreIcon(color, colourful)
        HomeBarExtra.DRAWER -> AppsGrid(color, Modifier.size(20.dp))
        HomeBarExtra.WEATHER -> WeatherChip(color)
    }
}

/** The sky as a small icon and the temperature, like "⛅ 21°". Before a place is set: the icon alone. */
@Composable
private fun WeatherChip(color: Color) {
    val weather = rememberWeather()
    val f = weather.forecast
    Row(verticalAlignment = Alignment.CenterVertically) {
        val sky = f?.let { dev.kirie.launcher.weather.WeatherCodec.sky(it.code) } ?: dev.kirie.launcher.weather.Sky.PARTLY
        // The sky icon keeps its colours even on a monochrome bar: a grey sun reads as a moon.
        // Dark content means a light bar, where the pale moon and white clouds need deeper tones.
        WeatherIcon(sky, f?.isDay ?: true, Modifier.size(22.dp), onLight = color.luminance() < 0.5f)
        if (f != null) {
            Text(
                dev.kirie.launcher.weather.WeatherCodec.degrees(f.tempC, weather.fahrenheit),
                color = color,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(start = 3.dp),
            )
        }
    }
}

/** Today's weekday and day, like "Sat 13". Updates when the composition does (each home visit). */
@Composable
private fun DateChip(color: Color) {
    val text = remember(java.time.LocalDate.now()) {
        java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEE d"))
    }
    Text(text, color = color, maxLines = 1, softWrap = false, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium))
}

/** The Play Store's own icon (or a plain triangle when monochrome). */
@Composable
private fun PlayStoreIcon(color: Color, colourful: Boolean) {
    val context = LocalContext.current
    val bitmap = remember(colourful) {
        if (!colourful) null else runCatching {
            context.packageManager.getApplicationIcon(SystemActions.PLAY_STORE).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = Modifier.size(24.dp))
    } else {
        Canvas(Modifier.size(20.dp)) {
            val p = Path().apply {
                moveTo(size.width * 0.2f, size.height * 0.08f)
                lineTo(size.width * 0.9f, size.height * 0.5f)
                lineTo(size.width * 0.2f, size.height * 0.92f)
                close()
            }
            drawPath(p, color, style = Stroke(1.9.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

/** Nine dots: the app drawer. */
@Composable
private fun AppsGrid(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val step = size.minDimension / 3
        for (i in 0..2) for (j in 0..2) {
            drawCircle(color, radius = step * 0.2f, center = Offset(step * (i + 0.5f), step * (j + 0.5f)))
        }
    }
}

/** Fill and icon colour of the Pixel bar: wallpaper-tinted neutrals on Android 12+, Google's greys before. */
@Composable
private fun pixelColors(dark: Boolean): Pair<Color, Color> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) {
            colorResource(android.R.color.system_neutral1_800) to colorResource(android.R.color.system_neutral1_100)
        } else {
            colorResource(android.R.color.system_neutral1_50) to colorResource(android.R.color.system_neutral1_700)
        }
    } else if (dark) {
        Color(0xFF303134) to Color(0xFFE8EAED)
    } else {
        Color(0xFFF1F3F4) to Color(0xFF5F6368)
    }

/** The engine's mark: Google gets its real four-colour G, others their letter on a coloured disc. */
@Composable
private fun EngineMark(engine: WebEngine, fallback: Color, colourful: Boolean) {
    if (engine == WebEngine.GOOGLE) {
        GoogleG(Modifier.size(24.dp), if (colourful) null else fallback)
        return
    }
    if (engine.mark.isEmpty()) {
        Magnifier(fallback, Modifier.size(20.dp))
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(26.dp)
            .background(Color(engine.argb), CircleShape),
    ) { Text(engine.mark, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)) }
}

/** Google's G, drawn as four arcs and the blue crossbar; all in [mono] when given. */
@Composable
fun GoogleG(modifier: Modifier, mono: Color? = null) {
    Canvas(modifier) {
        val s = size.minDimension
        val sw = s * 0.2f
        val r = s / 2 - sw / 2
        val c = Offset(size.width / 2, size.height / 2)
        val topLeft = Offset(c.x - r, c.y - r)
        val arc = Size(r * 2, r * 2)
        fun seg(color: Color, start: Float, sweep: Float) =
            drawArc(mono ?: color, start, sweep, useCenter = false, topLeft = topLeft, size = arc, style = Stroke(sw))
        // Compose angles run clockwise from 3 o'clock. The gap at upper right is the G's mouth.
        seg(G_RED, 212f, 105f)
        seg(G_YELLOW, 148f, 66f)
        seg(G_GREEN, 40f, 110f)
        seg(G_BLUE, -1f, 43f)
        drawRect(mono ?: G_BLUE, Offset(c.x - s * 0.02f, c.y - sw / 2), Size(r + sw / 2 + s * 0.02f, sw))
    }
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

/** A microphone; [colourful] paints it in Google's colours like the Pixel bar's. */
@Composable
private fun Mic(color: Color, colourful: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val capsule = if (colourful) G_BLUE else color
        // Capsule head.
        drawRoundRect(capsule, Offset(9 * u, 2 * u), Size(6 * u, 13 * u), CornerRadius(3 * u))
        // Cradle: yellow on the lower left, red round the bottom and right.
        val stroke = Stroke(2 * u)
        val tl = Offset(6 * u, 6 * u)
        val sz = Size(12 * u, 12 * u)
        drawArc(if (colourful) G_YELLOW else color, 135f, 45f, false, tl, sz, style = stroke)
        drawArc(if (colourful) G_RED else color, 0f, 136f, false, tl, sz, style = stroke)
        // Stem.
        drawRect(if (colourful) G_GREEN else color, Offset(11 * u, 18.5f * u), Size(2 * u, 3.5f * u))
    }
}

/** Google Lens: a broken rounded frame, a blue lens in the middle and a green dot at lower right. */
@Composable
private fun Lens(color: Color, colourful: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(2 * u)
        val tl = Offset(4 * u, 4 * u)
        val sz = Size(16 * u, 16 * u)
        val corner = CornerRadius(4.5f * u)
        // Three corners of the frame, each clipped to its quarter; the lower right is left open.
        clipRect(0f, 0f, 14 * u, 12 * u) { drawRoundRect(if (colourful) G_BLUE else color, tl, sz, corner, style = stroke) }
        clipRect(15 * u, 0f, size.width, 13 * u) { drawRoundRect(if (colourful) G_YELLOW else color, tl, sz, corner, style = stroke) }
        clipRect(0f, 14 * u, 12 * u, size.height) { drawRoundRect(if (colourful) G_RED else color, tl, sz, corner, style = stroke) }
        drawCircle(if (colourful) G_BLUE else color, radius = 3 * u, center = Offset(12 * u, 12.5f * u))
        drawCircle(if (colourful) G_GREEN else color, radius = 2 * u, center = Offset(18 * u, 18 * u))
    }
}
