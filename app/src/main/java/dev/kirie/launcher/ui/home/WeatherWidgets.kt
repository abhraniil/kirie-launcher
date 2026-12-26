package dev.kirie.launcher.ui.home

import android.Manifest
import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.weather.DayForecast
import dev.kirie.launcher.weather.HourForecast
import dev.kirie.launcher.weather.Sky
import dev.kirie.launcher.weather.WeatherCodec
import dev.kirie.launcher.weather.WeatherPlace
import dev.kirie.launcher.weather.WeatherRepository
import dev.kirie.launcher.weather.WeatherState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * The weather widgets bring their own sky instead of the tonal card: a gradient that follows
 * the sky outside (blue by day, grey under cloud and rain, deep blue at night), with white
 * text on it, as on Pixel's weather widgets. White clouds would vanish on a pale card anyway.
 * The tones are deep enough for the small print: at least 4.5:1, also for [WidgetLook.dim].
 */
internal fun skyLook(sky: Sky, isDay: Boolean): WidgetLook {
    val (top, bottom) = when {
        !isDay && sky == Sky.STORM -> 0xFF2A2D44 to 0xFF14162A
        !isDay -> 0xFF101848 to 0xFF27357A
        sky == Sky.CLEAR -> 0xFF0F4FA8 to 0xFF1766C2
        sky == Sky.PARTLY -> 0xFF1F4A8A to 0xFF2A5FA8
        sky == Sky.SNOW -> 0xFF3A526F to 0xFF4F6A8C
        sky == Sky.STORM -> 0xFF2E3250 to 0xFF545A78
        else -> 0xFF44546A to 0xFF5A6B80
    }
    return WidgetLook(
        fill = Brush.verticalGradient(listOf(Color(top), Color(bottom))),
        bright = Color.White,
        dim = Color.White.copy(alpha = 0.86f),
        faint = Color.White.copy(alpha = 0.22f),
        strong = Color.White,
        onStrong = Color(bottom),
        soft = Color.White.copy(alpha = 0.16f),
        container = Color.White.copy(alpha = 0.3f),
        dark = true,
    )
}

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
        val look = LocalWidgetLook.current ?: remember(f?.code, f?.isDay) { if (f == null) skyLook(Sky.PARTLY, true) else skyLook(WeatherCodec.sky(f.code), f.isDay) }
        Glass(look = look, square = item.isSquare, corners = CardCorners) {
            if (weather.configured) WeatherFace(weather, rememberMinute()) else SetUpWeather()
        }
    }
    if (choosing) WeatherPlaceDialog { choosing = false }
}

@Composable
private fun SetUpWeather() {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        val low = maxHeight < 100.dp
        val icon = minOf(maxHeight * (if (low) 0.8f else 0.5f), 96.dp)
        val words = @Composable {
            Text("Weather", maxLines = 1, softWrap = false, style = widgetText(18.dp.caption(), look.bright, FontWeight.Bold))
            Text("Choose a place", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
        }
        // One cell wide: no room for the title, so the icon, and under it what to do if it is tall.
        if (maxWidth < 100.dp) Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WeatherIcon(Sky.PARTLY, isDay = true, modifier = Modifier.size(minOf(this@BoxWithConstraints.maxWidth, icon)), onLight = !widgetLook().dark)
            if (!low) Text("Choose a place", maxLines = 3, textAlign = TextAlign.Center, style = widgetText(13.dp.caption(), look.dim))
        } else if (low) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(Sky.PARTLY, isDay = true, modifier = Modifier.size(icon), onLight = !widgetLook().dark)
            Column(Modifier.padding(start = 10.dp)) { words() }
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            WeatherIcon(Sky.PARTLY, isDay = true, modifier = Modifier.size(icon), onLight = !widgetLook().dark)
            Column { words() }
        }
    }
}

/**
 * The weather at any size. Small: the temperature and a big icon. Wider: the coming hours too.
 * Taller: the coming days, each with a bar from its low to its high.
 */
@Composable
internal fun WeatherFace(weather: WeatherState, now: Long) {
    val f = weather.forecast
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hours = remember(f, now) { f?.hoursAfter(now).orEmpty() }
    val days = remember(f, now) { f?.daysAfter(LocalDate.now().toString()).orEmpty() }
    // Rain on the way matters more than what the sky looks like, which the icon shows anyway.
    val words = remember(f, now, is24, weather.error) {
        if (f == null) weather.error.ifEmpty { "Loading…" } else WeatherCodec.wetSoon(f, now, is24) ?: WeatherCodec.describe(f.code)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth
        when {
            // A single cell: just the icon and the temperature.
            w < 120.dp -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                NowIcon(weather, minOf(w * 0.5f, h * 0.45f))
                Temperature(weather, minOf(w * 0.34f, h * 0.34f))
            }
            h < 130.dp -> LowWeather(weather, words, h, w)
            w < 240.dp -> Column(Modifier.fillMaxSize()) {
                val side = minOf(w, h)
                SquareWeather(weather, words, side, Modifier.fillMaxWidth().height(if (days.isEmpty()) h else side))
                val rows = ((h - side - 8.dp) / DayHeight).toInt()
                if (rows > 0 && days.isNotEmpty()) DayRows(weather, days.take(rows), Modifier.weight(1f).padding(horizontal = 16.dp))
            }
            else -> {
                // Grows with the card up to a point; from there on days fill the space.
                val k = (h / 224.dp).coerceIn(0.72f, 1.15f)
                val threeWide = w < 320.dp
                Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp * k), verticalArrangement = Arrangement.SpaceBetween) {
                    if (threeWide) NarrowHeader(weather, words, k, tall = h >= 240.dp) else WideHeader(weather, words, k)
                    val columns = (w / 58.dp).toInt().coerceIn(4, 8)
                    if (hours.isNotEmpty()) HourStrip(weather, hours.take(columns), is24, k)
                    // Without hours, days take that space too.
                    val taken = (if (hours.isEmpty()) 124.dp else 224.dp) * k + if (threeWide) 44.dp else 0.dp
                    val rows = ((h - taken) / DayHeight).toInt().coerceAtMost(6)
                    if (rows > 0 && days.isNotEmpty()) DayRows(weather, days.take(rows))
                }
            }
        }
    }
}

@Composable
private fun Temperature(weather: WeatherState, size: Dp) {
    Text(
        weather.forecast?.let { WeatherCodec.degrees(it.tempC, weather.fahrenheit) } ?: "--°",
        maxLines = 1,
        softWrap = false,
        style = widgetText(size.numeral(), widgetLook().bright, FontWeight.Bold, line = 1.05f),
    )
}

/** Now, as an icon, or a spinner until there is a forecast. */
@Composable
private fun NowIcon(weather: WeatherState, size: Dp) {
    val f = weather.forecast
    when {
        f != null -> WeatherIcon(WeatherCodec.sky(f.code), f.isDay, Modifier.size(size), onLight = !widgetLook().dark)
        weather.loading -> Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = widgetLook().dim, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
    }
}

private fun highLow(weather: WeatherState): String = weather.forecast?.let {
    "${WeatherCodec.degrees(it.highC, weather.fahrenheit)} / ${WeatherCodec.degrees(it.lowC, weather.fahrenheit)}"
}.orEmpty()

/** One row of cells. */
@Composable
private fun LowWeather(weather: WeatherState, words: String, h: Dp, w: Dp) {
    val look = widgetLook()
    val narrow = w < 240.dp
    val threeWide = w < 320.dp
    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        NowIcon(weather, if (narrow) h * 0.5f else h * 0.64f)
        if (narrow) {
            Column(Modifier.padding(start = 10.dp)) {
                Temperature(weather, h * 0.36f)
                Text(words, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim))
            }
        } else {
            Box(Modifier.padding(start = if (threeWide) 8.dp else 12.dp, end = if (threeWide) 10.dp else 16.dp)) { Temperature(weather, h * if (threeWide) 0.4f else 0.46f) }
            Column(Modifier.weight(1f)) {
                Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText((if (threeWide) 14.dp else 16.dp).caption(), look.bright, FontWeight.SemiBold))
                Text(
                    listOf(highLow(weather), if (threeWide) "" else weather.place?.name.orEmpty()).filter { it.isNotEmpty() }.joinToString(" · "),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim),
                )
            }
        }
    }
}

/** The icon big in the corner, the temperature big under it. */
@Composable
private fun SquareWeather(weather: WeatherState, words: String, side: Dp, modifier: Modifier) {
    val look = widgetLook()
    Box(modifier.padding(16.dp)) {
        Text(
            weather.place?.name.orEmpty(),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = widgetText(13.dp.caption(), look.dim),
            modifier = Modifier.padding(end = side * 0.42f),
        )
        Box(Modifier.align(Alignment.TopEnd)) { NowIcon(weather, side * 0.42f) }
        Column(Modifier.align(Alignment.BottomStart)) {
            Temperature(weather, side * 0.32f)
            Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.bright, FontWeight.SemiBold))
            Text(highLow(weather), maxLines = 1, style = widgetText(13.dp.caption(), look.dim))
        }
    }
}

@Composable
private fun WideHeader(weather: WeatherState, words: String, k: Float) {
    val look = widgetLook()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Temperature(weather, 60.dp * k)
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
            Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.SemiBold))
            Text(highLow(weather), maxLines = 1, style = widgetText(13.dp.caption(), look.dim))
            Text(weather.place?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
        }
        NowIcon(weather, 72.dp * k)
    }
}

/** Three cells leave no room for words between the temperature and the icon: they go below, or take the icon's place. */
@Composable
private fun NarrowHeader(weather: WeatherState, words: String, k: Float, tall: Boolean) {
    val look = widgetLook()
    val place = weather.place?.name.orEmpty()
    if (tall) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Temperature(weather, 60.dp * k)
                NowIcon(weather, 64.dp * k)
            }
            Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.SemiBold))
            Text(
                listOf(highLow(weather), place).filter { it.isNotEmpty() }.joinToString(" · "),
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim),
            )
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Temperature(weather, 56.dp * k)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(15.dp.caption(), look.bright, FontWeight.SemiBold))
                Text(highLow(weather), maxLines = 1, style = widgetText(13.dp.caption(), look.dim))
                Text(place, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
            }
        }
    }
}

/** The coming hours beside each other, on a slightly deeper band. */
@Composable
private fun HourStrip(weather: WeatherState, hours: List<HourForecast>, is24: Boolean, k: Float) {
    val look = widgetLook()
    Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.14f), RoundedCornerShape(20.dp)).padding(vertical = 10.dp * k)) {
        hours.forEach { hour ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp * k)) {
                Text(WeatherCodec.hourLabel(hour.hour, is24), maxLines = 1, softWrap = false, style = widgetText(12.dp.numeral(), look.dim))
                WeatherIcon(WeatherCodec.sky(hour.code), hour.isDay, Modifier.size(28.dp * k), onLight = !widgetLook().dark)
                Text(WeatherCodec.degrees(hour.tempC, weather.fahrenheit), maxLines = 1, softWrap = false, style = widgetText(15.dp.numeral(), look.bright, FontWeight.Bold))
            }
        }
    }
}

/** A row for each day, its bar placed between the coldest and warmest of them all. */
@Composable
private fun DayRows(weather: WeatherState, days: List<DayForecast>, modifier: Modifier = Modifier) {
    val look = widgetLook()
    val coldest = days.minOf { it.lowC }
    val span = (days.maxOf { it.highC } - coldest).coerceAtLeast(1.0)
    Column(modifier) {
        days.forEach { day ->
            val name = remember(day.date) {
                runCatching { LocalDate.parse(day.date).dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.getDefault()) }.getOrDefault("")
            }
            val from = ((day.lowC - coldest) / span).toFloat()
            val to = ((day.highC - coldest) / span).toFloat()
            Row(Modifier.fillMaxWidth().height(DayHeight), verticalAlignment = Alignment.CenterVertically) {
                Text(name, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.numeral(), look.bright, FontWeight.SemiBold), modifier = Modifier.width(38.dp))
                WeatherIcon(WeatherCodec.sky(day.code), isDay = true, modifier = Modifier.size(24.dp), onLight = !widgetLook().dark)
                Text(WeatherCodec.degrees(day.lowC, weather.fahrenheit), maxLines = 1, softWrap = false, textAlign = TextAlign.End, style = widgetText(14.dp.numeral(), look.dim), modifier = Modifier.width(32.dp))
                Canvas(Modifier.weight(1f).padding(horizontal = 8.dp).height(6.dp)) {
                    val r = size.height / 2
                    val run = size.width - size.height
                    if (run > 0f) {
                        drawLine(look.faint, Offset(r, r), Offset(r + run, r), size.height, StrokeCap.Round)
                        drawLine(look.bright, Offset(r + run * from, r), Offset(r + run * to, r), size.height, StrokeCap.Round)
                    }
                }
                Text(WeatherCodec.degrees(day.highC, weather.fahrenheit), maxLines = 1, softWrap = false, style = widgetText(14.dp.numeral(), look.bright, FontWeight.Bold), modifier = Modifier.width(32.dp))
            }
        }
    }
}

private val DayHeight = 32.dp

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
    cloudFront = Color(0xFF6F8096),
    cloudBack = Color(0xFF5E6B7E),
    stormCloud = Color(0xFF4A5262),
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
    val repo = remember { WeatherRepository.init(context) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherPlace>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    fun useLocation() {
        repo.setUseLocation(true)
        repo.refreshSoon(context)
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
        DismissOnHome(onDismiss)
        KirieSheet {
            Column(Modifier.padding(start = 24.dp, end = 14.dp, top = 24.dp, bottom = 16.dp)) {
                Text("Weather place", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink))
                Text(
                    "Search for a town, or follow where your phone is.",
                    style = TextStyle(fontFamily = Brand, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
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
                            repo.refreshSoon(context)
                            onDismiss()
                        }
                    }
                }
                if (message.isNotEmpty()) {
                    Text(message, style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.ink), modifier = Modifier.padding(top = 6.dp, end = 10.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    Text(
                        "Close",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink),
                        modifier = Modifier.clip(KirieShapes.Pill).clickable(role = Role.Button, onClick = onDismiss).padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
                Text(
                    "Weather data by Open-Meteo.com",
                    style = TextStyle(fontFamily = Brand, fontSize = 12.sp, color = colors.muted),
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
            .clip(KirieShapes.Inner)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = if (accent) colors.accent else colors.ink))
        if (detail.isNotEmpty()) Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted))
    }
}
