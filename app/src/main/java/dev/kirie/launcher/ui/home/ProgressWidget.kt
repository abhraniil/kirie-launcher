package dev.kirie.launcher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.KirieMotion
import java.util.Calendar

/**
 * How much of today is gone: a big number, and a bar for every hour. Under it, smaller, the week,
 * the month and the year. All in one tone. [showLeft] says how long is left instead.
 */
@Composable
internal fun ProgressFace(now: Long, showLeft: Boolean) {
    val look = widgetLook()
    val spans = remember(now) { progressSpans(now) }
    val day = spans.first()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth
        // Below this the week, month and year don't fit under the bars.
        val low = h < 150.dp
        val number = if (low) minOf(h * 0.36f, w * 0.2f) else minOf(h * 0.3f, w * 0.26f)
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (low) h * 0.24f else 20.dp, vertical = if (low) h * 0.12f else 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Value(day, now, showLeft, widgetText(number.numeral(), look.bright, FontWeight.Bold, line = 1.05f))
                // Narrow cards have no room for the words; the bars say it.
                if (w > 220.dp) {
                    Text(
                        if (showLeft) "left today" else "of today",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = widgetText(16.dp.caption(), look.dim),
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            HourBars(day.fraction(now), Modifier.fillMaxWidth().height(if (low) h * 0.26f else h * 0.18f))
            if (!low) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (w > 220.dp) 16.dp else 8.dp)) {
                    spans.drop(1).forEach { span ->
                        Column(Modifier.weight(1f)) {
                            Text(span.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim))
                            Value(span, now, showLeft, widgetText((if (w > 220.dp) 20.dp else 15.dp).numeral(), look.bright, FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

/** "64%" or "8h", fading over from one to the other. */
@Composable
private fun Value(span: ProgressSpan, now: Long, showLeft: Boolean, style: TextStyle) {
    AnimatedContent(
        targetState = if (showLeft) timeLeftLabel(span.end - now) else "${(span.fraction(now) * 100).toInt()}%",
        transitionSpec = { fadeIn(KirieMotion.effects()) togetherWith fadeOut(KirieMotion.effects()) },
        label = "progressValue",
    ) { Text(it, maxLines = 1, softWrap = false, style = style) }
}

/** The day as 24 upright bars, filled up to now. */
@Composable
private fun HourBars(fraction: Float, modifier: Modifier) {
    val look = widgetLook()
    Canvas(modifier) {
        val gap = size.width / HOURS * 0.36f
        val bar = (size.width - gap * (HOURS - 1)) / HOURS
        val corner = CornerRadius(bar / 2)
        fun bars(color: Color) {
            for (i in 0 until HOURS) drawRoundRect(color, Offset(i * (bar + gap), 0f), Size(bar, size.height), corner)
        }
        bars(look.faint)
        clipRect(right = (fraction * HOURS).let { hours -> hours.toInt() * (bar + gap) + (hours - hours.toInt()) * bar }) { bars(look.strong) }
    }
}

private const val HOURS = 24

/** One bar of the Progress widget: a stretch of time from [start] to [end]. */
internal data class ProgressSpan(val label: String, val start: Long, val end: Long) {
    fun fraction(now: Long): Float = ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f)
}

/**
 * Today, this week, this month and this year. Ends are found with calendar arithmetic
 * rather than fixed 24-hour days, so days that change the clock are still right.
 */
internal fun progressSpans(now: Long): List<ProgressSpan> {
    val c = Calendar.getInstance().apply { timeInMillis = now }
    fun midnight(adjust: (Calendar) -> Unit): Calendar = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        adjust(this)
    }
    fun after(from: Calendar, field: Int, amount: Int): Long = (from.clone() as Calendar).apply { add(field, amount) }.timeInMillis
    val day = midnight {}
    val week = midnight {
        val back = (it.get(Calendar.DAY_OF_WEEK) - it.firstDayOfWeek + 7) % 7
        it.add(Calendar.DAY_OF_MONTH, -back)
    }
    val month = midnight { it.set(Calendar.DAY_OF_MONTH, 1) }
    val year = midnight { it.set(Calendar.DAY_OF_YEAR, 1) }
    return listOf(
        ProgressSpan("Day", day.timeInMillis, after(day, Calendar.DAY_OF_MONTH, 1)),
        ProgressSpan("Week", week.timeInMillis, after(week, Calendar.DAY_OF_MONTH, 7)),
        ProgressSpan("Month", month.timeInMillis, after(month, Calendar.MONTH, 1)),
        ProgressSpan("Year", year.timeInMillis, after(year, Calendar.YEAR, 1)),
    )
}

internal fun progressParts(now: Long): List<Pair<String, Float>> = progressSpans(now).map { it.label to it.fraction(now) }

/** "42m", "7h", "12d": short enough for the Progress widget's value column. */
internal fun timeLeftLabel(millis: Long): String {
    val minutes = (millis.coerceAtLeast(0) + 59_999) / 60_000
    return when {
        minutes < 60 -> "${minutes}m"
        minutes < 48 * 60 -> "${(minutes + 30) / 60}h"
        else -> "${(minutes + 12 * 60) / (24 * 60)}d"
    }
}
