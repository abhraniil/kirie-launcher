package dev.kirie.launcher.ui.home

import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.WordTime
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.family
import java.time.DayOfWeek
import java.time.format.TextStyle as DayStyle
import java.time.temporal.WeekFields
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Six loud clocks with the date, straight on the wallpaper. Each is drawn on a board of its own
 * size and then scaled to whatever cells it has, so it looks the same large or small. They keep
 * their own typefaces and colours: that is their character.
 */

private val Cream = Color(0xFFF7F4EE)
private val Black = Color(0xFF151517)
private val Coral = Color(0xFFFF7A59)
private val Lime = Color(0xFFD8FF5A)
private val Sky = Color(0xFF9CC4FF)

/** Text straight on the wallpaper follows Auto labels: ink on a light one. */
private class Ink(val main: Color, val accent: Color, val shadow: Shadow?)

@Composable
private fun ink(): Ink {
    val dark = LocalIconStyle.current.darkLabels
    return remember(dark) {
        if (dark) Ink(Color(LabelColor.INK.argb), Color(0xFFC2452A), null)
        else Ink(Color.White, Coral, Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 2f), 12f))
    }
}

/** A [width] × [height] board, scaled to fit and centred. [spoken] is what TalkBack reads instead of the pieces. */
@Composable
private fun Board(width: Int, height: Int, spoken: String, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current.density
        val scale = minOf(maxWidth.value / width, maxHeight.value / height)
        CompositionLocalProvider(LocalDensity provides Density(density * scale, fontScale = 1f)) {
            Box(Modifier.requiredSize(width.dp, height.dp), contentAlignment = Alignment.Center, content = content)
        }
    }
}

private fun style(font: AppFont, size: Int, color: Color, weight: FontWeight = FontWeight.Bold, shadow: Shadow? = null) = TextStyle(
    fontFamily = font.family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = size.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    color = color,
    shadow = shadow,
    fontFeatureSettings = "tnum",
)

/** The hour and minute as the phone writes them (12 or 24 hour), and the spoken time and date. */
private class Now(val hour: String, val minute: String, val minuteOfHour: Int, val spoken: String)

@Composable
private fun read(now: Long): Now {
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    val minute = DateFormat.format("mm", now).toString()
    return Now(
        hour = DateFormat.format(if (is24) "HH" else "h", now).toString(),
        minute = minute,
        minuteOfHour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.MINUTE),
        spoken = DateFormat.getTimeFormat(context).format(now) + ", " + dateText(now, "EEEEdMMMM"),
    )
}

private fun dateText(now: Long, skeleton: String): String =
    DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton), now).toString()

/** 1 when [value] has just changed, falling back to 0: for a hop or a flip. Still on first sight. */
@Composable
private fun changed(value: Any): State<Float> {
    val move = remember { Animatable(0f) }
    val first = remember { mutableStateOf<Any?>(value) }
    LaunchedEffect(value) {
        if (first.value == value) return@LaunchedEffect
        first.value = value
        move.snapTo(1f)
        move.animateTo(0f, KirieMotion.spatial())
    }
    return move.asState()
}

// Stickers

/** Each digit a tilted sticker that hops when it changes, the date on a label under them. */
@Composable
internal fun StickerClockFace(time: Long) {
    val now = read(time)
    Board(316, 180, now.spoken) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                now.hour.forEachIndexed { i, digit -> Sticker(digit, if (i == 0 && now.hour.length > 1) Cream else Coral, if (i == 0) -8f else 6f, if (i == 0) 4 else -6) }
                Box(Modifier.width(6.dp))
                Sticker(now.minute[0], Lime, -5f, 6)
                Sticker(now.minute[1], Cream, 9f, -2)
            }
            Text(
                dateText(time, "EEEEdMMM"),
                maxLines = 1,
                style = style(AppFont.NUNITO, 18, Cream),
                modifier = Modifier.rotate(-3f).background(Black, CircleShape).padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun Sticker(digit: Char, color: Color, tilt: Float, drop: Int) {
    val hop = changed(digit)
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .offset(y = drop.dp)
            .graphicsLayer { translationY = -18.dp.toPx() * hop.value; rotationZ = tilt }
            .size(66.dp, 104.dp),
    ) {
        Box(Modifier.offset(y = 8.dp).size(66.dp, 96.dp).background(Color.Black.copy(alpha = 0.3f), shape))
        Box(Modifier.size(66.dp, 96.dp).background(color, shape), contentAlignment = Alignment.Center) {
            Text(digit.toString(), maxLines = 1, style = style(AppFont.NUNITO, 76, Black))
        }
    }
}

// Flip board

/** A station's flip board: the flaps turn over when they change. */
@Composable
internal fun FlipClockFace(time: Long) {
    val now = read(time)
    Board(286, 214, now.spoken) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Flap(now.hour, 130, 130, 104, Cream)
                Flap(now.minute, 130, 130, 104, Coral)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Flap(dateText(time, "EEE").uppercase(), 92, 54, 30, Cream)
                Flap(dateText(time, "d"), 62, 54, 30, Cream)
                Flap(dateText(time, "MMM").uppercase(), 92, 54, 30, Cream)
            }
        }
    }
}

@Composable
private fun Flap(text: String, width: Int, height: Int, size: Int, color: Color) {
    val turn = changed(text)
    Box(
        Modifier
            .graphicsLayer { rotationX = -80f * turn.value }
            .size(width.dp, height.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .background(Black, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, maxLines = 1, softWrap = false, style = style(AppFont.CONDENSED, size, color))
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF4A494B)))
    }
}

// Dot matrix

private val DotDigits = arrayOf(
    "111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
    "111100111001111", "111100111101111", "111001001001001", "111101111101111", "111101111001111",
)

/** The time in lit dots, today lit in the week under it, and the date. */
@Composable
internal fun DotClockFace(time: Long) {
    val now = read(time)
    val ink = ink()
    val locale = LocalConfiguration.current.locales[0]
    val today = Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.DAY_OF_WEEK)
    Board(280, 184, now.spoken) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                now.hour.forEach { DotDigit(it.digitToInt(), ink.main, ink.main) }
                Canvas(Modifier.size(15.dp, 87.dp)) {
                    listOf(1, 3).forEach { row -> drawCircle(ink.main, 7.5.dp.toPx(), Offset(size.width / 2, (row * 18 + 7.5f).dp.toPx())) }
                }
                now.minute.forEach { DotDigit(it.digitToInt(), ink.accent, ink.main) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val first = WeekFields.of(locale).firstDayOfWeek
                repeat(7) { i ->
                    val day = first.plus(i.toLong())
                    // Calendar counts from Sunday = 1, java.time from Monday = 1.
                    val lit = day == DayOfWeek.of((today + 5) % 7 + 1)
                    Box(Modifier.size(28.dp).background(if (lit) ink.accent else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Text(day.getDisplayName(DayStyle.NARROW, locale), maxLines = 1, style = style(AppFont.MONO, 14, if (lit) Black else ink.main, shadow = if (lit) null else ink.shadow))
                    }
                }
            }
            Text(dateText(time, "dMMM").uppercase(), maxLines = 1, style = style(AppFont.MONO, 18, ink.main, shadow = ink.shadow).copy(letterSpacing = 3.sp))
        }
    }
}

@Composable
private fun DotDigit(digit: Int, lit: Color, unlit: Color) {
    Canvas(Modifier.size(51.dp, 87.dp)) {
        DotDigits[digit].forEachIndexed { i, on ->
            val centre = Offset(((i % 3) * 18 + 7.5f).dp.toPx(), ((i / 3) * 18 + 7.5f).dp.toPx())
            drawCircle(if (on == '1') lit else unlit.copy(alpha = 0.14f), 7.5.dp.toPx(), centre)
        }
    }
}

// Tape words

/** The time in words, on strips of tape stuck at odd angles. */
@Composable
internal fun TapeClockFace(time: Long) {
    val now = read(time)
    val clock = Calendar.getInstance().apply { timeInMillis = time }
    val (before, hour) = WordTime.say(clock.get(Calendar.HOUR_OF_DAY), clock.get(Calendar.MINUTE))
    // "twenty-five to" goes on two strips; "one o’clock" keeps the hour big.
    val words = before.split(' ').filter { it.isNotEmpty() }
    val big = hour.substringBefore(' ').uppercase()
    val after = hour.substringAfter(' ', "")
    Board(300, 240, now.spoken) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            words.getOrNull(0)?.let { Tape(it, Cream, Black, -4f, 42) }
            words.getOrNull(1)?.let { Tape(it, Coral, Black, 5f, 34) }
            Tape(big, Black, Lime, -2f, 66)
            if (after.isNotEmpty()) Tape(after, Coral, Black, 4f, 34)
            Box(Modifier.height(8.dp))
            Tape(dateText(time, "EEEdMMM"), Sky, Black, 3f, 18)
        }
    }
}

@Composable
private fun Tape(text: String, fill: Color, color: Color, tilt: Float, size: Int) {
    Text(
        text,
        maxLines = 1,
        softWrap = false,
        style = style(AppFont.SPACE_GROTESK, size, color),
        modifier = Modifier.rotate(tilt).background(fill).padding(horizontal = 16.dp, vertical = 5.dp),
    )
}

// Orbit

/** The hour in the middle, the minutes going round it like a planet. */
@Composable
internal fun OrbitClockFace(time: Long) {
    val now = read(time)
    val ink = ink()
    // Counted on past 360, so on the hour it goes on round instead of spinning back.
    val turns = ((time + TimeZone.getDefault().getOffset(time)) / 3_600_000L) % 1_000
    val minute by animateFloatAsState(turns * 60f + now.minuteOfHour, KirieMotion.spatial(), label = "orbit")
    Board(264, 300, now.spoken) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(256.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(200.dp)) {
                    drawCircle(
                        ink.main.copy(alpha = 0.4f),
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 7.dp.toPx()))),
                    )
                }
                Text(now.hour, maxLines = 1, style = style(AppFont.SPACE_GROTESK, 112, ink.main, shadow = ink.shadow))
                val angle = Math.toRadians(now.minuteOfHour * 6.0)
                // Read while placing, so only the planet moves.
                Box(
                    Modifier
                        .graphicsLayer {
                            val a = Math.toRadians(minute * 6.0)
                            translationX = (100.dp.toPx() * (sin(a) - sin(angle))).toFloat()
                            translationY = (-100.dp.toPx() * (cos(a) - cos(angle))).toFloat()
                        }
                        .offset((100 * sin(angle)).roundToInt().dp, (-100 * cos(angle)).roundToInt().dp)
                        .size(56.dp)
                        .background(Lime, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(now.minute, maxLines = 1, style = style(AppFont.SPACE_GROTESK, 24, Black))
                }
            }
            Text(dateText(time, "EEEdMMM"), maxLines = 1, style = style(AppFont.SPACE_GROTESK, 20, ink.main, FontWeight.Medium, ink.shadow))
        }
    }
}

// Poster

/** Huge narrow digits on a slant, the minutes only outlined, the date running up the side. */
@Composable
internal fun PosterClockFace(time: Long) {
    val now = read(time)
    val ink = ink()
    val date = dateText(time, "EEEEdMMM").uppercase()
    Board(250, 330, now.spoken) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            // Turned on its side: measured as wide as the board is tall.
            Box(Modifier.size(30.dp, 320.dp), contentAlignment = Alignment.Center) {
                Text(
                    date,
                    maxLines = 1,
                    softWrap = false,
                    style = style(AppFont.CONDENSED, if (date.length > 20) 18 else 22, if (LocalIconStyle.current.darkLabels) ink.main else Sky, shadow = ink.shadow).copy(letterSpacing = 4.sp),
                    modifier = Modifier.requiredSize(320.dp, 30.dp).rotate(-90f).padding(top = 2.dp),
                    textAlign = TextAlign.Center,
                )
            }
            Column(Modifier.padding(start = 12.dp).graphicsLayer { rotationZ = -5f }, horizontalAlignment = Alignment.CenterHorizontally) {
                val digits = style(AppFont.CONDENSED, 170, ink.main, shadow = ink.shadow).copy(textGeometricTransform = TextGeometricTransform(scaleX = 0.85f))
                PosterLine(now.hour, digits)
                val outline = with(LocalDensity.current) { Stroke(4.dp.toPx()) }
                PosterLine(now.minute, digits.copy(color = ink.accent, shadow = null, drawStyle = outline))
            }
        }
    }
}

/** A line only as tall as its digits: the font's own line is far taller, and would cut the minutes off. */
@Composable
private fun PosterLine(text: String, style: TextStyle) {
    Box(Modifier.height(140.dp), contentAlignment = Alignment.Center) {
        Text(text, maxLines = 1, softWrap = false, style = style, modifier = Modifier.wrapContentHeight(unbounded = true))
    }
}
