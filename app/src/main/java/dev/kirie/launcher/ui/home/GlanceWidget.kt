package dev.kirie.launcher.ui.home

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The next thing on the calendar, for At a glance. */
private data class GlanceEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

private val GlanceShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)

/**
 * At a glance, as on Pixel phones: straight on the wallpaper, no card. The date in large light
 * type; under it the next calendar event in the coming 12 hours ("Dentist · 14:00", "Now: Standup"),
 * or else the next alarm within 12 hours. Tap opens that event, or the calendar. Without calendar
 * permission it offers to show events; the date still works.
 */
@Composable
internal fun GlanceWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit,
) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(hasCalendar(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    // Ticks each minute while the home screen is in front.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            allowed = hasCalendar(context)
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000 - now % 60_000 + 50)
            }
        }
    }
    val event by produceState<GlanceEvent?>(null, allowed, now / 60_000) {
        value = if (!allowed) null else withContext(Dispatchers.IO) { nextEvent(context, now) }
    }
    val alarm = remember(now) {
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.takeIf { it - now in 0..12 * 3_600_000L }
    }
    val accent = KirieTheme.colors.accent
    // No card behind the text, so it follows Auto labels: ink on a light wallpaper.
    val darkText = LocalIconStyle.current.darkLabels
    val ink = if (darkText) Color(LabelColor.INK.argb) else Color.White
    val shadow = if (darkText) null else GlanceShadow

    WidgetFrame(item, drag, draggable, "At a glance", menuActions, onLongPress, onClick = {
        val e = event
        when {
            e != null -> SystemActions.startIntent(
                context,
                Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end),
                "No calendar app found",
            )
            !allowed && !askedBefore(context) -> {
                markAsked(context)
                ask.launch(Manifest.permission.READ_CALENDAR)
            }
            else -> SystemActions.openCalendar(context)
        }
    }) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                DateFormat.format("EEEE, d MMMM", now).toString(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 24.sp, color = ink, shadow = shadow),
            )
            val e = event
            val line: String? = when {
                e != null -> eventLine(context, e, now)
                alarm != null -> null
                !allowed && !askedBefore(context) -> "Tap to show your next event"
                else -> null
            }
            if (line != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Box(Modifier.size(8.dp).background(accent, CircleShape))
                    Text(
                        line,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, color = ink, shadow = shadow),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            } else if (alarm != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
                    Text(
                        DateFormat.format(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", alarm).toString(),
                        maxLines = 1,
                        style = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, color = ink, shadow = shadow),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

private fun hasCalendar(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

// Asked once from the widget; after that a tap just opens the calendar (Settings can grant it later).
private fun askedBefore(context: Context) = context.getSharedPreferences("kirie_glance", Context.MODE_PRIVATE).getBoolean("asked", false)
private fun markAsked(context: Context) = context.getSharedPreferences("kirie_glance", Context.MODE_PRIVATE).edit().putBoolean("asked", true).apply()

/** "Now: Standup", "Dentist · 14:00", "Tomorrow · Flight 09:10", "Today: Holiday". */
private fun eventLine(context: Context, e: GlanceEvent, now: Long): String {
    if (e.allDay) return "Today: ${e.title}"
    if (e.begin <= now) return "Now: ${e.title}"
    val time = DateFormat.format(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", e.begin).toString()
    val minutes = (e.begin - now) / 60_000
    val whenText = when {
        minutes < 60 -> "in $minutes min"
        android.text.format.DateUtils.isToday(e.begin) -> time
        else -> "Tomorrow $time"
    }
    return "${e.title} · $whenText"
}

/**
 * The event to show: one happening now or starting in the next 12 hours (timed events first),
 * else an all-day event today. Declined and cancelled events are left out.
 */
private fun nextEvent(context: Context, now: Long): GlanceEvent? = try {
    val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
    ContentUris.appendId(builder, now - 24 * 3_600_000L)
    ContentUris.appendId(builder, now + 12 * 3_600_000L)
    context.contentResolver.query(
        builder.build(),
        arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        ),
        "${CalendarContract.Instances.END} > ? AND ${CalendarContract.Instances.STATUS} != ? AND " +
            "${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ? AND ${CalendarContract.Instances.VISIBLE} = 1",
        arrayOf(now.toString(), CalendarContract.Events.STATUS_CANCELED.toString(), CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED.toString()),
        "${CalendarContract.Instances.BEGIN} ASC",
    )?.use { c ->
        val events = buildList {
            while (c.moveToNext()) {
                val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: continue
                add(GlanceEvent(c.getLong(0), title, c.getLong(2), c.getLong(3), c.getInt(4) == 1))
            }
        }
        events.firstOrNull { !it.allDay } ?: events.firstOrNull { it.allDay && isTodayUtc(it.begin, now) }
    }
} catch (e: Exception) {
    null
}

/** All-day events start at UTC midnight of their date. */
private fun isTodayUtc(begin: Long, now: Long): Boolean {
    val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = begin }
    val local = java.util.Calendar.getInstance().apply { timeInMillis = now }
    return utc.get(java.util.Calendar.YEAR) == local.get(java.util.Calendar.YEAR) &&
        utc.get(java.util.Calendar.DAY_OF_YEAR) == local.get(java.util.Calendar.DAY_OF_YEAR)
}
