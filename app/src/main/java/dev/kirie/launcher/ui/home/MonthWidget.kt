package dev.kirie.launcher.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Calendar

/** One month laid out in weeks: how many empty cells come before the 1st, and how many days there are. */
internal data class MonthShape(val lead: Int, val days: Int, val today: Int, val firstDayOfWeek: Int) {
    val weeks: Int get() = (lead + days + 6) / 7

    /** The [Calendar] weekday of column [column], 0 to 6. */
    fun weekday(column: Int): Int = (firstDayOfWeek - 1 + column) % 7 + 1
}

internal fun monthShape(now: Long): MonthShape {
    val c = Calendar.getInstance().apply { timeInMillis = now }
    val today = c.get(Calendar.DAY_OF_MONTH)
    val days = c.getActualMaximum(Calendar.DAY_OF_MONTH)
    c.set(Calendar.DAY_OF_MONTH, 1)
    return MonthShape((c.get(Calendar.DAY_OF_WEEK) - c.firstDayOfWeek + 7) % 7, days, today, c.firstDayOfWeek)
}

/**
 * This month, today in a solid circle. Low, wide cards put the date and the next event beside
 * the grid; tall ones list the next events under it.
 */
@Composable
internal fun MonthFace(now: Long, events: List<AgendaEvent>?) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        val h = maxHeight
        val w = maxWidth
        when {
            h < 110.dp || w < 140.dp -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { DateBlock(now, minOf(w, h)) }
            w >= h * 1.4f -> Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(0.62f).fillMaxHeight().padding(end = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    DateBlock(now, minOf(w * 0.34f, h * 0.7f))
                    if (events != null && h > 170.dp) AgendaList(events, now, 1)
                }
                MonthGrid(now, title = false, Modifier.weight(1f).fillMaxHeight())
            }
            events != null && events.isNotEmpty() && h >= 330.dp -> Column(Modifier.fillMaxSize()) {
                // The grid keeps what it needs to breathe; the rest goes to events.
                val rows = ((h - 300.dp) / AgendaRow).toInt().coerceIn(1, 4)
                MonthGrid(now, title = true, Modifier.weight(1f).fillMaxWidth())
                AgendaList(events, now, rows, Modifier.padding(top = 10.dp, start = 6.dp))
            }
            else -> MonthGrid(now, title = true, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun MonthGrid(now: Long, title: Boolean, modifier: Modifier) {
    val look = widgetLook()
    val month = monthShape(now)
    val names = remember(month.firstDayOfWeek) {
        val c = Calendar.getInstance()
        (0 until 7).map { i ->
            c.set(Calendar.DAY_OF_WEEK, month.weekday(i))
            DateFormat.format("EEEEE", c).toString()
        }
    }
    BoxWithConstraints(modifier) {
        val header = if (title) minOf(maxHeight * 0.14f, 40.dp) else 0.dp
        val row = (maxHeight - header) / (month.weeks + 0.8f)
        val cell = minOf(maxWidth / 7, row)
        val number = (cell * 0.46f).coerceIn(12.dp, 18.dp)
        val dot = (cell * 0.94f).coerceAtMost(40.dp)
        Column(Modifier.fillMaxSize()) {
            if (title) Row(Modifier.height(header).padding(start = 8.dp)) {
                Text(DateFormat.format("MMMM", now).toString(), maxLines = 1, style = widgetText((header * 0.66f).numeral(), look.strong, FontWeight.Bold))
                Text(DateFormat.format(" yyyy", now).toString(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText((header * 0.66f).numeral(), look.dim))
            }
            Row(Modifier.fillMaxWidth().height(row * 0.8f), verticalAlignment = Alignment.CenterVertically) {
                names.forEach { name ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(name, maxLines = 1, style = widgetText((number * 0.86f).coerceAtLeast(12.dp).numeral(), look.dim, FontWeight.SemiBold))
                    }
                }
            }
            for (week in 0 until month.weeks) {
                Row(Modifier.fillMaxWidth().height(row), verticalAlignment = Alignment.CenterVertically) {
                    for (column in 0 until 7) {
                        val day = week * 7 + column - month.lead + 1
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (day in 1..month.days) {
                                val today = day == month.today
                                val weekend = month.weekday(column).let { it == Calendar.SATURDAY || it == Calendar.SUNDAY }
                                Box(
                                    Modifier.size(dot).then(if (today) Modifier.background(look.strong, CircleShape) else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "$day",
                                        maxLines = 1,
                                        softWrap = false,
                                        style = widgetText(
                                            number.numeral(),
                                            if (today) look.onStrong else if (day < month.today || weekend) look.dim else look.bright,
                                            if (today) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
