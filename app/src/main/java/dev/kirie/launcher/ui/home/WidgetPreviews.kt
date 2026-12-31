package dev.kirie.launcher.ui.home

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Counter
import dev.kirie.launcher.data.Countdown
import dev.kirie.launcher.data.Habit
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.Person
import dev.kirie.launcher.data.SunDay
import dev.kirie.launcher.data.Todo
import dev.kirie.launcher.data.TodoList
import dev.kirie.launcher.data.WorldClock
import dev.kirie.launcher.media.CoverColour
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.weather.DayForecast
import dev.kirie.launcher.weather.Forecast
import dev.kirie.launcher.weather.HourForecast
import dev.kirie.launcher.weather.Sky
import dev.kirie.launcher.weather.WeatherPlace
import dev.kirie.launcher.weather.WeatherState
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Kinds that keep to a square or a pill and leave the rest of their cells to the wallpaper. */
private val Squares = setOf(
    KirieWidget.ANALOG_CLOCK, KirieWidget.SWEEP_CLOCK, KirieWidget.CALENDAR, KirieWidget.BATTERY_RING,
    KirieWidget.NOTE, KirieWidget.WEATHER, KirieWidget.SCREEN_TIME, KirieWidget.TORCH,
    KirieWidget.TODO, KirieWidget.HABIT, KirieWidget.COUNTDOWN, KirieWidget.PHOTO, KirieWidget.SUN, KirieWidget.STACKED_CLOCK, KirieWidget.COUNTER,
    KirieWidget.ORBIT_CLOCK, KirieWidget.POSTER_CLOCK,
)
private val Pills = setOf(KirieWidget.BATTERY, KirieWidget.NEXT_ALARM, KirieWidget.TIMER, KirieWidget.CONTROLS)

/** How big a widget is on a typical phone (4 × 5 cells), without the empty space round squares and pills. */
internal fun previewSize(kind: KirieWidget): DpSize {
    val width = CellWidth * (if (kind.spanX == 0) 4 else kind.spanX)
    return DpSize(
        width,
        when (kind) {
            in Squares -> width
            in Pills -> PillHeight + 12.dp
            else -> CellHeight * kind.spanY
        },
    )
}

/** As [previewSize], for a widget that covers [cells] on the home screen. */
internal fun widgetSize(kind: KirieWidget, cells: DpSize): DpSize = when (kind) {
    in Squares -> minOf(cells.width, cells.height).let { DpSize(it, it) }
    in Pills -> DpSize(cells.width, minOf(cells.height, PillHeight + 12.dp))
    else -> cells
}

/**
 * The widget itself with made-up data, drawn at its real size and shrunk by [scale] as a whole:
 * the density is scaled, so text stays sharp and everything keeps its proportions. [name] is what a habit
 * or a countdown is called.
 */
@Composable
internal fun WidgetPreview(kind: KirieWidget, scale: Float, modifier: Modifier = Modifier, size: DpSize = previewSize(kind), name: String = "") {
    val density = LocalDensity.current.density * scale
    CompositionLocalProvider(
        LocalDensity provides Density(density, 1f),
        LocalLargeCards provides false,
        // On the gallery's backdrop text is always white.
        LocalIconStyle provides remember { IconStyle() },
    ) {
        Box(modifier.size(size).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { Face(kind, name) }
    }
}

@Composable
private fun Face(kind: KirieWidget, name: String) {
    val now = remember { System.currentTimeMillis() }
    when (kind) {
        KirieWidget.APP_PANEL, KirieWidget.CARD_CLOCK, KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
        KirieWidget.WEEK, KirieWidget.AGE, KirieWidget.BATTERY_BAR, KirieWidget.TILES, KirieWidget.PHONE_STATUS,
        -> LookSample(kind, now, name)
        KirieWidget.NOTIFICATIONS -> Glass(corners = CardCorners) { LinesFace("Notifications", listOf("Sam" to "Lunch at one?", "Mail" to "Your ticket is ready")) }
        KirieWidget.NEWS -> Glass(corners = CardCorners) { LinesFace("News", listOf("The Daily" to "Rain clears by the weekend", "Science" to "A new map of the sea floor")) }
        KirieWidget.CLOCK -> TextClock(now)
        KirieWidget.ANALOG_CLOCK -> ShapeClockFace(now)
        KirieWidget.SWEEP_CLOCK -> DialClockFace(remember { mutableLongStateOf(now) })
        KirieWidget.SECONDS_CLOCK -> Glass { SecondsClockFace(remember { mutableLongStateOf(now) }) }
        KirieWidget.WORLD_CLOCK -> Glass(corners = CardCorners) { WorldClockFace(remember { WorldClock.defaults(now) }, now, showDay = false) }
        KirieWidget.CALENDAR -> Glass(look = widgetLook().onAccent()) { DateFace(now, null) }
        KirieWidget.MONTH -> Glass { MonthFace(now, null) }
        KirieWidget.BATTERY -> Glass(pill = true) { BatteryPill(SampleBattery) }
        KirieWidget.BATTERY_RING -> Glass(round = true) { BatteryRing(SampleBattery) }
        KirieWidget.PROGRESS -> Glass { ProgressFace(now, showLeft = false) }
        KirieWidget.NEXT_ALARM -> Glass(pill = true) { NextAlarmFace(now + 7 * 3_600_000L, now) }
        KirieWidget.TORCH -> TorchFace(on = true)
        KirieWidget.NOTE -> Glass { NoteFace("Groceries\nMilk\nBread\nCoffee") }
        KirieWidget.TODO -> Glass(corners = CardCorners) { TodoFace(SampleTodo) {} }
        KirieWidget.HABIT -> Glass(corners = CardCorners) { HabitFace(remember(now, name) { sampleHabit(dateOf(now), name.ifEmpty { "Read" }) }, dateOf(now)) }
        KirieWidget.COUNTDOWN -> Glass(corners = CardCorners) { CountdownFace(Countdown(name.ifEmpty { "Holiday" }, dateOf(now).plusDays(24)), dateOf(now)) }
        KirieWidget.PEOPLE -> Glass(corners = CardCorners) { PeopleFace(SamplePeople) {} }
        KirieWidget.PHOTO -> {
            val accent = KirieTheme.colors.accent
            PhotoFace(remember(accent) { sampleCover(accent).image }, PhotoShape.FLOWER)
        }
        KirieWidget.YEAR -> Glass(corners = CardCorners) { YearFace(now) }
        KirieWidget.SUN -> {
            val noon = remember { dateOf(now).atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
            val hour = 3_600_000L
            Glass(corners = CardCorners) { SunFace(SunDay(noon - 5 * hour, noon + 6 * hour), SunDay(null, null), noon + 2 * hour) }
        }
        KirieWidget.SUGGESTED -> {
            val apps = LocalAppsByPackage.current
            Glass(corners = CardCorners) { SuggestedFace(remember(apps) { apps.values.sortedBy { it.label }.take(4) }) { _, _ -> } }
        }
        KirieWidget.AGENDA -> Glass(corners = CardCorners) { AgendaFace(remember(now) { sampleEvents(now) }, now) {} }
        KirieWidget.CONTROLS -> Glass(pill = true) { ControlsFace(torchOn = true) {} }
        KirieWidget.COUNTER -> Glass(corners = CardCorners) { CounterFace(Counter("Water", 5), dateOf(now)) {} }
        KirieWidget.TIMER -> Glass(pill = true) { TimerFace {} }
        KirieWidget.STACKED_CLOCK -> StackedClockFace(now)
        KirieWidget.WORD_CLOCK -> WordClockFace(now)
        KirieWidget.STICKER_CLOCK -> StickerClockFace(now)
        KirieWidget.FLIP_CLOCK -> FlipClockFace(now)
        KirieWidget.DOT_CLOCK -> DotClockFace(now)
        KirieWidget.TAPE_CLOCK -> TapeClockFace(now)
        KirieWidget.ORBIT_CLOCK -> OrbitClockFace(now)
        KirieWidget.POSTER_CLOCK -> PosterClockFace(now)
        KirieWidget.GLANCE -> GlanceFace(now, Sky.PARTLY, isDay = true, "21°", "Lunch · in 40 min", isAlarm = false)
        KirieWidget.WEATHER, KirieWidget.FORECAST -> Glass(look = skyLook(Sky.PARTLY, true)) { WeatherFace(remember { sampleWeather(now) }, now) }
        KirieWidget.NOW_PLAYING -> {
            val accent = KirieTheme.colors.accent
            val cover = remember(accent) { sampleCover(accent) }
            PlayerCard(
                PlayerState("Paper Lanterns", "Night Train", cover, playing = true, canSkipBack = true, canSkipNext = true, progress = remember { mutableFloatStateOf(0.42f) }),
                allowed = true,
                actions = PlayerActions({}, {}, {}, shuffle = {}),
            )
        }
        KirieWidget.SCREEN_TIME -> {
            val apps = LocalAppsByPackage.current
            val rows = remember(apps) { apps.values.sortedBy { it.label }.take(3).zip(listOf(62, 38, 21).map { it * 60_000L }) }
            Glass { ScreenTimeFace(125 * 60_000L, rows) }
        }
    }
}

/** The text clock as it stands on the wallpaper (the widget itself is ClockWidget). */
@Composable
private fun TextClock(now: Long) {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(DateFormat.format(if (is24) "HH:mm" else "h:mm", now).toString(), maxLines = 1, style = widgetText(104.dp.numeral(), Color.White, FontWeight.SemiBold, line = 1f))
        Text(DateFormat.format("EEEE, d MMMM", now).toString(), maxLines = 1, style = widgetText(17.dp.numeral(), Color.White))
    }
}

private val SampleBattery = BatteryState(level = 82, charging = false, full = false, chargeLeftMillis = -1L)

private val SampleTodo = TodoList(listOf(Todo("Water the plants"), Todo("Call Ana"), Todo("Buy bread", done = true)))
private val SamplePeople = listOf(Person("Ana", "1"), Person("Ben", "2"), Person("Mia", "3"), Person("Leo", "4"))

private fun sampleEvents(now: Long): List<AgendaEvent> {
    val minute = 60_000L
    return listOf(
        AgendaEvent(1, "Lunch with Ana", now + 40 * minute, now + 100 * minute, false),
        AgendaEvent(2, "Dentist", now + 26 * 60 * minute, now + 27 * 60 * minute, false),
        AgendaEvent(3, "Train to the coast", now + 51 * 60 * minute, now + 53 * 60 * minute, false),
        AgendaEvent(4, "Dinner with Mia", now + 75 * 60 * minute, now + 77 * 60 * minute, false),
    )
}

/** Most days of the last weeks, and the last six without a gap. */
private fun sampleHabit(today: LocalDate, name: String) =
    Habit(name, (0L..90L).filter { it < 6 || it % 5 != 1L && it % 11 != 3L }.mapTo(HashSet()) { today.toEpochDay() - it })

private fun sampleWeather(now: Long): WeatherState {
    val today = LocalDate.now()
    val hour = LocalTime.now().hour
    val codes = listOf(1, 0, 2, 3, 61, 2, 0)
    val temps = listOf(22.0, 23.0, 23.0, 21.0, 19.0, 18.0, 17.0)
    return WeatherState(
        place = WeatherPlace("Lisbon", "", 0.0, 0.0),
        forecast = Forecast(
            tempC = 21.0, code = 2, isDay = true, highC = 24.0, lowC = 15.0,
            days = codes.mapIndexed { i, code -> DayForecast(today.plusDays(i.toLong()).toString(), code, temps[i], temps[i] - 7) },
            fetchedAt = now,
            hours = codes.mapIndexed { i, code -> HourForecast(now + (i + 1) * 3_600_000L, (hour + i + 1) % 24, temps[i], code, isDay = true, wet = 0) },
        ),
    )
}

/** A made-up record sleeve: a low sun in the accent colour. */
private fun sampleCover(accent: Color): CoverArt {
    val side = 240f
    val art = Bitmap.createBitmap(side.toInt(), side.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(art)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, side, 0xFF1B2440.toInt(), accent.toArgb(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, side, side, paint)
    paint.shader = null
    paint.color = 0xFFFFE3B8.toInt()
    canvas.drawCircle(side * 0.5f, side * 0.56f, side * 0.24f, paint)
    paint.color = 0xFF1B2440.toInt()
    canvas.drawRect(0f, side * 0.68f, side, side, paint)
    return CoverArt(art.asImageBitmap(), CoverColour.wash(art)?.asImageBitmap(), accent.toArgb())
}

internal val CellWidth = 93.dp
internal val CellHeight = 118.dp
