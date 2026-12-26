package dev.kirie.launcher.ui.home

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.kirie.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/** Something on the calendar. All-day events begin and end at midnight UTC of their dates. */
internal data class AgendaEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

internal fun hasCalendar(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/**
 * What is on now or still to come of [events], up to [until], soonest first. An all-day event
 * counts for every day it covers where the phone is, not where UTC is.
 */
internal fun agenda(events: List<AgendaEvent>, now: Long, until: Long, zone: ZoneId = ZoneId.systemDefault()): List<AgendaEvent> {
    fun day(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val today = day(now).toEpochDay()
    val lastDay = day(until).toEpochDay()
    fun firstDay(e: AgendaEvent) = Math.floorDiv(e.begin, DAY_MILLIS)
    return events
        .filter { e ->
            if (e.allDay) firstDay(e) <= lastDay && Math.floorDiv(e.end - 1, DAY_MILLIS) >= today
            else e.end > now && e.begin <= until
        }
        .sortedBy { e ->
            if (e.allDay) java.time.LocalDate.ofEpochDay(maxOf(firstDay(e), today)).atStartOfDay(zone).toInstant().toEpochMilli() else e.begin
        }
}

/** Events on now or in the next [hours], from every calendar that is shown. Declined and cancelled ones are left out. */
internal fun loadAgenda(context: Context, now: Long, hours: Int): List<AgendaEvent> = try {
    val until = now + hours * 3_600_000L
    // A day either side: all-day events are kept in UTC, and [agenda] sorts out which ones count.
    val range = CalendarContract.Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(range, now - DAY_MILLIS)
    ContentUris.appendId(range, until + DAY_MILLIS)
    context.contentResolver.query(
        range.build(),
        arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        ),
        // Events from some calendars have no status at all.
        "(${CalendarContract.Instances.STATUS} IS NULL OR ${CalendarContract.Instances.STATUS} != ?) AND " +
            "${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ? AND ${CalendarContract.Instances.VISIBLE} = 1",
        arrayOf(CalendarContract.Events.STATUS_CANCELED.toString(), CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED.toString()),
        "${CalendarContract.Instances.BEGIN} ASC",
    )?.use { c ->
        val events = buildList {
            while (c.moveToNext()) {
                val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                add(AgendaEvent(c.getLong(0), title, c.getLong(2), c.getLong(3), c.getInt(4) == 1))
            }
        }
        agenda(events, now, until)
    }.orEmpty()
} catch (e: Exception) {
    emptyList()
}

/**
 * The coming week's events, read again each minute the widget is on screen. Null while they
 * aren't wanted, or when Kirie may not read the calendar (only At a glance and search ask for that).
 */
@Composable
internal fun rememberAgenda(wanted: Boolean, now: Long): List<AgendaEvent>? {
    val context = LocalContext.current
    val events by produceState<List<AgendaEvent>?>(null, wanted, now / 60_000) {
        value = if (!wanted || !hasCalendar(context)) null else withContext(Dispatchers.IO) { loadAgenda(context, now, 7 * 24) }
    }
    return events
}

/** Shows [e] in the calendar app. */
internal fun openEvent(context: Context, e: AgendaEvent) = SystemActions.startIntent(
    context,
    Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end),
    "No calendar app found",
)

/** "Now", "in 20 min", "14:00", "Tomorrow 09:10", "Fri 14:00", or just the day for all-day events. */
internal fun eventWhen(e: AgendaEvent, now: Long, is24: Boolean): String {
    if (e.allDay) {
        // Moved from UTC midnight to midnight here, so the day comes out right in every time zone.
        val start = java.time.LocalDate.ofEpochDay(Math.floorDiv(e.begin, DAY_MILLIS)).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return when {
            start <= now -> "Today"
            daysBetween(now, start) == 1 -> "Tomorrow"
            else -> DateFormat.format("EEE", start).toString()
        }
    }
    if (e.begin <= now) return "Now"
    val minutes = (e.begin - now + 59_999) / 60_000
    if (minutes < 60) return "in $minutes min"
    val time = DateFormat.format(if (is24) "HH:mm" else "h:mm a", e.begin).toString()
    return when (daysBetween(now, e.begin)) {
        0 -> time
        1 -> "Tomorrow $time"
        else -> "${DateFormat.format("EEE", e.begin)} $time"
    }
}

/** Up to [max] coming events under each other, each with an accent mark at its side. */
@Composable
internal fun AgendaList(events: List<AgendaEvent>, now: Long, max: Int, modifier: Modifier = Modifier, onOpen: ((AgendaEvent) -> Unit)? = null) {
    val look = widgetLook()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AgendaGap)) {
        if (events.isEmpty()) Text("Nothing this week", maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.dim))
        events.take(max).forEachIndexed { i, e ->
            val open = if (onOpen == null) Modifier else Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Open event", onClick = rememberTap { onOpen(e) })
            Row(open, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(30.dp).background(if (i == 0) look.strong else look.container, CircleShape))
                Column(Modifier.padding(start = 10.dp)) {
                    Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.bright, FontWeight.SemiBold))
                    Text(eventWhen(e, now, is24), maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim))
                }
            }
        }
    }
}

/** The room one event takes in an [AgendaList], with the gap after it. */
internal val AgendaRow = 48.dp
private val AgendaGap = 10.dp
private const val DAY_MILLIS = 86_400_000L
