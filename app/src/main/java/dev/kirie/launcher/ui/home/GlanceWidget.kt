package dev.kirie.launcher.ui.home

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.weather.Sky
import dev.kirie.launcher.weather.WeatherCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val GlanceShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 6f)

/**
 * At a glance, as on Pixel phones: straight on the wallpaper, no card. The date; under it the
 * weather, and the next calendar event in the coming 12 hours ("Dentist · 14:00", "Standup · Now"),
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
    val now = rememberMinute()
    // Read again each minute, as the permission may have been given in Settings meanwhile.
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }
    val allowed = remember(now, asked) { hasCalendar(context) }
    val event by produceState<AgendaEvent?>(null, allowed, now / 60_000) {
        value = if (!allowed) null else withContext(Dispatchers.IO) {
            // Something with a time comes before an all-day event, and tomorrow's all-day events can wait.
            val events = loadAgenda(context, now, 12)
            events.firstOrNull { !it.allDay } ?: events.firstOrNull { eventWhen(it, now, true) == "Today" }
        }
    }
    val alarm = remember(now) {
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.takeIf { it - now in 0..12 * 3_600_000L }
    }
    val weather = rememberWeather()
    val is24 = DateFormat.is24HourFormat(context)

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
        val e = event
        val f = weather.forecast
        GlanceFace(
            now = now,
            sky = f?.let { WeatherCodec.sky(it.code) },
            isDay = f?.isDay ?: true,
            temperature = f?.let { WeatherCodec.degrees(it.tempC, weather.fahrenheit) }.orEmpty(),
            line = when {
                e != null -> "${e.title} · ${eventWhen(e, now, is24)}"
                alarm != null -> DateFormat.format(if (is24) "HH:mm" else "h:mm a", alarm).toString()
                !allowed && !askedBefore(context) -> "Tap to show your next event"
                else -> ""
            },
            isAlarm = e == null && alarm != null,
        )
    }
}

/** The date, and under it whatever there is of the weather ([sky], null for none) and one [line]. */
@Composable
internal fun GlanceFace(now: Long, sky: Sky?, isDay: Boolean, temperature: String, line: String, isAlarm: Boolean) {
    // No card behind the text, so it follows Auto labels: ink on a light wallpaper.
    val darkText = LocalIconStyle.current.darkLabels
    val ink = if (darkText) Color(LabelColor.INK.argb) else Color.White
    val shadow = if (darkText) null else GlanceShadow
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        // A long weekday in a long language still has to fit beside its month.
        val date = minOf(maxWidth * 0.082f, 34.dp).coerceAtLeast(20.dp)
        val small = widgetText(16.dp.caption(), ink).copy(shadow = shadow)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Text(
                DateFormat.format("EEEE, d MMMM", now).toString(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = widgetText(date.numeral(), ink, FontWeight.Bold).copy(shadow = shadow),
            )
            if (sky != null || line.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    if (sky != null) {
                        WeatherIcon(sky, isDay, Modifier.size(24.dp), onLight = darkText)
                        Text(temperature, maxLines = 1, style = small, modifier = Modifier.padding(start = 6.dp, end = 14.dp))
                    }
                    if (isAlarm) Icon(Icons.Rounded.Alarm, contentDescription = "Alarm", tint = ink, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                    Text(line, maxLines = 1, overflow = TextOverflow.Ellipsis, style = small)
                }
            }
        }
    }
}

// Asked once from the widget; after that a tap just opens the calendar (Settings can grant it later).
private fun askedBefore(context: Context) = context.getSharedPreferences("kirie_glance", Context.MODE_PRIVATE).getBoolean("asked", false)
private fun markAsked(context: Context) = context.getSharedPreferences("kirie_glance", Context.MODE_PRIVATE).edit().putBoolean("asked", true).apply()
