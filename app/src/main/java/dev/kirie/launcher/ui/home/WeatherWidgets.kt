package dev.kirie.launcher.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.weather.Sky
import dev.kirie.launcher.weather.WeatherCodec
import dev.kirie.launcher.weather.WeatherPlace
import dev.kirie.launcher.weather.WeatherRepository
import dev.kirie.launcher.weather.WeatherState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The weather widgets bring their own sky instead of the tonal card: a gradient that follows
 * the sky outside (blue by day, grey under cloud and rain, deep blue at night), with white
 * text on it, as on Pixel's weather widgets. White clouds would vanish on a pale card anyway.
 */
internal fun skyLook(sky: Sky, isDay: Boolean): WidgetLook {
    val (top, bottom) = when {
        !isDay && sky == Sky.STORM -> 0xFF2A2D44 to 0xFF14162A
        !isDay -> 0xFF27357A to 0xFF101848
        sky == Sky.CLEAR -> 0xFF5AB2FF to 0xFF2B78E4
        sky == Sky.PARTLY -> 0xFF6AA8F0 to 0xFF3C74C9
        sky == Sky.SNOW -> 0xFF9DB7D6 to 0xFF6886AD
        sky == Sky.STORM -> 0xFF545A78 to 0xFF2E3250
        else -> 0xFF7F95B2 to 0xFF52677F
    }
    return WidgetLook(
        fill = Brush.verticalGradient(listOf(Color(top), Color(bottom))),
        bright = Color.White,
        dim = Color.White.copy(alpha = 0.78f),
        faint = Color.White.copy(alpha = 0.22f),
        strong = Color.White,
        onStrong = Color(bottom),
        soft = Color.White.copy(alpha = 0.16f),
        dark = true,
    )
}
private val Sans = FontFamily.SansSerif

/**
 * The weather, kept fresh while Kirie is on screen: on each return to the home screen (and every
 * few minutes while it stays there) a new forecast is fetched if the saved one is over half an hour old.
 */
@Composable
internal fun rememberWeather(): WeatherState {
    val context = LocalContext.current
    val repo = remember { WeatherRepository.init(context) }
    val state by repo.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, state.configured) {
        if (!state.configured) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                repo.refresh(context)
                delay(5 * 60_000L)
            }
        }
    }
    return state
}

/** Opens a full forecast: the Google app's weather card if it is there, else a web search. */
internal fun openWeather(context: android.content.Context, state: WeatherState) {
    val query = "weather " + (state.place?.name?.takeIf { it != "Current location" } ?: "")
    if (!SystemActions.googleSearchFor(context, query)) SystemActions.webSearch(context, query)
}

@Composable
internal fun WeatherWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    val weather = rememberWeather()
    var choosing by remember { mutableStateOf(false) }
    WidgetFrame(item, drag, draggable, "Weather", menuActions, onLongPress, {
        if (weather.configured) openWeather(context, weather) else choosing = true
    }) {
        val f = weather.forecast
        val look = remember(f?.code, f?.isDay) { if (f == null) skyLook(Sky.PARTLY, true) else skyLook(WeatherCodec.sky(f.code), f.isDay) }
        Glass(look = look, square = item.kind == KirieWidget.WEATHER) {
            if (!weather.configured) SetUpWeather()
            else if (item.kind == KirieWidget.FORECAST) ForecastCard(weather) else NowCard(weather)
        }
    }
    if (choosing) WeatherPlaceDialog { choosing = false }
}

@Composable
private fun SetUpWeather() {
    val look = widgetLook()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        WeatherIcon(Sky.PARTLY, isDay = true, modifier = Modifier.size(44.dp))
        Text("Weather", maxLines = 1, style = TextStyle(fontFamily = Sans, fontSize = 15.sp, color = look.bright), modifier = Modifier.padding(top = 6.dp))
        Text("Tap to choose a place", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontSize = 11.sp, color = look.dim))
    }
}

/** Big temperature, the sky as a colour icon, today's high and low, and where. */
@Composable
private fun NowCard(weather: WeatherState) {
    val look = widgetLook()
    val f = weather.forecast
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
        val k = (maxWidth / 130.dp).coerceIn(1f, 1.4f)
        val big = with(LocalDensity.current) { min(maxHeight.toPx() * 0.34f, maxWidth.toPx() * 0.3f).toSp() }
        val iconSize = maxHeight * 0.3f
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (f == null) "--°" else WeatherCodec.degrees(f.tempC, weather.fahrenheit),
                    maxLines = 1,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = big, lineHeight = big, color = look.bright),
                    modifier = Modifier.weight(1f),
                )
                if (f != null) WeatherIcon(WeatherCodec.sky(f.code), f.isDay, Modifier.size(iconSize))
                else if (weather.loading) CircularProgressIndicator(color = look.dim, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    if (f == null) weather.error.ifEmpty { "Loading…" } else WeatherCodec.describe(f.code),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp * k, color = look.bright),
                )
                Text(
                    buildString {
                        if (f != null) append("↑ ${WeatherCodec.degrees(f.highC, weather.fahrenheit)}  ↓ ${WeatherCodec.degrees(f.lowC, weather.fahrenheit)}  ")
                        append(weather.place?.name ?: "")
                    },
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Sans, fontSize = 11.sp * k, color = look.dim),
                )
            }
        }
    }
}

/** Now on the left; the next four days as columns on the right. */
@Composable
private fun ForecastCard(weather: WeatherState) {
    val look = widgetLook()
    val f = weather.forecast
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Grow everything with the card (a 4 × 2 spot is much taller than the 100dp this was drawn for),
        // but only as far as the width allows five columns.
        val k = minOf(maxHeight / 100.dp, maxWidth / 270.dp).coerceIn(1f, 1.6f)
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp * k, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1.3f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                if (f != null) WeatherIcon(WeatherCodec.sky(f.code), f.isDay, Modifier.size(34.dp * k))
                Text(
                    if (f == null) "--°" else WeatherCodec.degrees(f.tempC, weather.fahrenheit),
                    maxLines = 1,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 30.sp * k, lineHeight = 32.sp * k, color = look.bright),
                )
                Text(
                    if (f == null) weather.error.ifEmpty { "Loading…" } else WeatherCodec.describe(f.code),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp * k, color = look.bright),
                )
                Text(weather.place?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Sans, fontSize = 11.sp * k, color = look.dim))
            }
            val days = f?.days?.drop(1)?.take(4).orEmpty()
            days.forEach { day ->
                val name = remember(day.date) {
                    runCatching { LocalDate.parse(day.date).dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()) }.getOrDefault("")
                }
                Column(Modifier.weight(0.6f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp * k)) {
                    Text(name, maxLines = 1, style = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp * k, color = look.dim))
                    WeatherIcon(WeatherCodec.sky(day.code), isDay = true, modifier = Modifier.size(24.dp * k))
                    Text(WeatherCodec.degrees(day.highC, weather.fahrenheit), maxLines = 1, style = TextStyle(fontFamily = Sans, fontSize = 13.sp * k, color = look.bright))
                    Text(WeatherCodec.degrees(day.lowC, weather.fahrenheit), maxLines = 1, style = TextStyle(fontFamily = Sans, fontSize = 11.sp * k, color = look.dim))
                }
            }
        }
    }
}

// Icon colours: warm sun, pale moon, soft white clouds, bright rain and a gold bolt.
private val SunCore = Color(0xFFFFC53D)
private val SunEdge = Color(0xFFFF8A3D)
private val MoonColor = Color(0xFFE9E4FF)
private val CloudFront = Color(0xFFF4F7FB)
private val CloudBack = Color(0xFFB8C2D0)
private val StormCloud = Color(0xFF8A94A6)
private val RainColor = Color(0xFF4FC3F7)
private val SnowColor = Color(0xFFE3F2FD)
private val BoltColor = Color(0xFFFFD54F)

/**
 * The pale moon, white clouds and snow vanish on a light surface (the Pixel or Light search
 * bar), so there they take deeper tones; sun, rain and bolt keep theirs.
 */
private class IconPalette(val moon: Color, val cloudFront: Color, val cloudBack: Color, val stormCloud: Color, val snow: Color)

private val OnDark = IconPalette(MoonColor, CloudFront, CloudBack, StormCloud, SnowColor)
private val OnLight = IconPalette(
    moon = Color(0xFF6E6AC8),
    cloudFront = Color(0xFFA9B6C6),
    cloudBack = Color(0xFF7D8A9C),
    stormCloud = Color(0xFF5F6878),
    snow = Color(0xFF64A6E0),
)

/**
 * A colourful weather icon, drawn rather than loaded so it stays crisp at any size.
 * Set [onLight] when it sits on a light surface, so the moon and clouds stay visible.
 */
@Composable
internal fun WeatherIcon(sky: Sky, isDay: Boolean, modifier: Modifier = Modifier, onLight: Boolean = false) {
    val p = if (onLight) OnLight else OnDark
    Canvas(modifier) {
        val s = size.minDimension
        when (sky) {
            Sky.CLEAR -> if (isDay) sun(Offset(s * 0.5f, s * 0.5f), s * 0.24f, rays = true) else moon(Offset(s * 0.5f, s * 0.5f), s * 0.3f, p.moon)
            Sky.PARTLY -> {
                if (isDay) sun(Offset(s * 0.36f, s * 0.36f), s * 0.18f, rays = true) else moon(Offset(s * 0.36f, s * 0.36f), s * 0.22f, p.moon)
                cloud(s * 0.24f, s * 0.42f, s * 0.68f, p.cloudFront)
            }
            Sky.CLOUDY -> {
                cloud(s * 0.06f, s * 0.22f, s * 0.6f, p.cloudBack)
                cloud(s * 0.26f, s * 0.36f, s * 0.68f, p.cloudFront)
            }
            Sky.FOG -> {
                cloud(s * 0.16f, s * 0.12f, s * 0.68f, p.cloudBack)
                listOf(0.66f, 0.78f, 0.9f).forEachIndexed { i, y ->
                    val inset = if (i == 1) 0.1f else 0.18f
                    drawLine(p.cloudFront, Offset(s * inset, s * y), Offset(s * (1 - inset), s * y), s * 0.06f, StrokeCap.Round)
                }
            }
            Sky.DRIZZLE, Sky.RAIN -> {
                cloud(s * 0.12f, s * 0.1f, s * 0.76f, p.cloudFront)
                val heavy = sky == Sky.RAIN
                listOf(0.3f, 0.5f, 0.7f).forEach { x ->
                    val len = if (heavy) 0.2f else 0.09f
                    drawLine(RainColor, Offset(s * x, s * 0.7f), Offset(s * (x - 0.06f), s * (0.7f + len)), s * 0.065f, StrokeCap.Round)
                }
            }
            Sky.SNOW -> {
                cloud(s * 0.12f, s * 0.1f, s * 0.76f, p.cloudFront)
                listOf(0.3f to 0.76f, 0.5f to 0.88f, 0.7f to 0.76f).forEach { (x, y) -> flake(Offset(s * x, s * y), s * 0.07f, p.snow) }
            }
            Sky.STORM -> {
                cloud(s * 0.12f, s * 0.08f, s * 0.76f, p.stormCloud)
                val bolt = Path().apply {
                    moveTo(s * 0.54f, s * 0.56f)
                    lineTo(s * 0.38f, s * 0.78f)
                    lineTo(s * 0.5f, s * 0.78f)
                    lineTo(s * 0.42f, s * 0.98f)
                    lineTo(s * 0.66f, s * 0.7f)
                    lineTo(s * 0.54f, s * 0.7f)
                    lineTo(s * 0.62f, s * 0.56f)
                    close()
                }
                drawPath(bolt, BoltColor)
            }
        }
    }
}

private fun DrawScope.sun(c: Offset, r: Float, rays: Boolean) {
    if (rays) {
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val from = Offset(c.x + cos(a).toFloat() * r * 1.38f, c.y + sin(a).toFloat() * r * 1.38f)
            val to = Offset(c.x + cos(a).toFloat() * r * 1.72f, c.y + sin(a).toFloat() * r * 1.72f)
            drawLine(SunCore, from, to, r * 0.22f, StrokeCap.Round)
        }
    }
    drawCircle(Brush.radialGradient(listOf(SunCore, SunEdge), center = Offset(c.x - r * 0.3f, c.y - r * 0.3f), radius = r * 1.6f), r, c)
}

private fun DrawScope.moon(c: Offset, r: Float, color: Color) {
    val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.55f, c.y - r * 0.4f), r * 0.85f)) }
    drawPath(Path.combine(PathOperation.Difference, full, bite), color)
}

/** A cloud [w] wide with its top-left near ([x], [y]): a flat base and three bumps. */
private fun DrawScope.cloud(x: Float, y: Float, w: Float, color: Color) {
    val h = w * 0.62f
    drawRoundRect(color, Offset(x, y + h * 0.48f), Size(w, h * 0.52f), CornerRadius(h * 0.26f))
    drawCircle(color, h * 0.3f, Offset(x + w * 0.28f, y + h * 0.6f))
    drawCircle(color, h * 0.42f, Offset(x + w * 0.54f, y + h * 0.46f))
    drawCircle(color, h * 0.26f, Offset(x + w * 0.78f, y + h * 0.66f))
}

private fun DrawScope.flake(c: Offset, r: Float, color: Color) {
    for (i in 0 until 3) {
        val a = Math.toRadians(i * 60.0)
        val dx = cos(a).toFloat() * r
        val dy = sin(a).toFloat() * r
        drawLine(color, Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), r * 0.36f, StrokeCap.Round)
    }
}

/**
 * Picks where the weather is for: search a town by name, or follow the phone's location
 * (asks for the rough-location permission; Kirie never asks for precise location).
 */
@Composable
internal fun WeatherPlaceDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val scope = rememberCoroutineScope()
    val repo = remember { WeatherRepository.init(context) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherPlace>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun useLocation() {
        repo.setUseLocation(true)
        scope.launch { repo.refresh(context, force = true) }
        onDismiss()
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) useLocation() else message = "Location permission was refused. Search for your town instead."
    }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        delay(350)
        searching = true
        val found = runCatching { repo.search(q) }
        // A newer query replaced this one: let it report instead.
        found.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
        searching = false
        results = found.getOrDefault(emptyList())
        message = when {
            found.isFailure -> "Can't search right now. Check your connection."
            results.isEmpty() -> "No places called \"$q\""
            else -> ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 22.dp, end = 12.dp, top = 22.dp, bottom = 10.dp)) {
                Text("Weather place", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = colors.ink))
                Text(
                    "Search for a town, or follow where your phone is.",
                    style = TextStyle(fontFamily = Gothic, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 8.dp, end = 10.dp, bottom = 14.dp),
                )
                PaperField(query, { query = it; message = "" }, "Town or city", Modifier.padding(end = 10.dp))
                PlaceRow("Use my location", "Follows your phone, roughly", accent = true) {
                    if (WeatherRepository.hasLocationPermission(context)) useLocation()
                    else askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                if (searching) {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(results, key = { "${it.latitude},${it.longitude}" }) { place ->
                        PlaceRow(place.name, place.detail) {
                            repo.setPlace(place)
                            scope.launch { repo.refresh(context, force = true) }
                            onDismiss()
                        }
                    }
                }
                if (message.isNotEmpty()) {
                    Text(message, style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.accent), modifier = Modifier.padding(top = 6.dp, end = 10.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    Text(
                        "Close",
                        style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onDismiss).padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
                Text(
                    "Weather data by Open-Meteo.com",
                    style = TextStyle(fontFamily = Gothic, fontSize = 11.sp, color = colors.muted),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaceRow(title: String, detail: String, accent: Boolean = false, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, end = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = if (accent) colors.accent else colors.ink))
        if (detail.isNotEmpty()) Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, color = colors.muted))
    }
}
