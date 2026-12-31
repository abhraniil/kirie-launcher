package dev.kirie.launcher.ui.home

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.WordTime
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.theme.KirieTheme
import java.util.Calendar

/* Clocks that stand on the wallpaper without a card, and the row of timers. */

/** Colours for words straight on the wallpaper: they follow Auto labels, ink on a light one. */
private class WallpaperInk(val ink: Color, val accent: Color, val shadow: Shadow?)

@Composable
private fun wallpaperInk(): WallpaperInk {
    val dark = LocalIconStyle.current.darkLabels
    val accent = KirieTheme.colors.accent
    return remember(dark, accent) {
        WallpaperInk(
            ink = if (dark) Color(LabelColor.INK.argb) else Color.White,
            accent = tonalLook(accent, dark = !dark).strong,
            shadow = if (dark) null else Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 12f),
        )
    }
}

private fun TextStyle.on(ink: WallpaperInk) = copy(shadow = ink.shadow)

/** The hour over the minutes, as big as fits. */
@Composable
internal fun StackedClockFace(now: Long) {
    val ink = wallpaperInk()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val spoken = DateFormat.getTimeFormat(LocalContext.current).format(now)
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        // Two digits are about 1.28 of their size wide. The digits of both lines are 1.5 of it tall;
        // the text itself is taller, with empty room over and under them, so it may stick out.
        val size = minOf(maxHeight / 1.8f, maxWidth / 1.4f, 200.dp)
        Text(
            buildAnnotatedString {
                append(DateFormat.format(if (is24) "HH" else "hh", now).toString() + "\n")
                withStyle(SpanStyle(color = ink.accent)) { append(DateFormat.format("mm", now).toString()) }
            },
            softWrap = false,
            style = widgetText(size.numeral(), ink.ink, FontWeight.Bold, line = 0.8f).on(ink).copy(textAlign = TextAlign.Center),
            modifier = Modifier.wrapContentHeight(unbounded = true),
        )
    }
}

/** The time in words, the hour in the accent colour, and the date under it. */
@Composable
internal fun WordClockFace(now: Long) {
    val ink = wallpaperInk()
    val time = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val (before, hour) = WordTime.say(time.get(Calendar.HOUR_OF_DAY), time.get(Calendar.MINUTE))
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        // On one cell "past" and "to" get a line of their own, which leaves room for bigger letters.
        val narrow = maxWidth < 130.dp
        val pad = if (narrow) 4.dp else 12.dp
        // The longest line is "twenty-five past", about eight times its size; three lines and the date.
        val size = if (narrow) minOf(maxHeight / 4.6f, (maxWidth - pad * 2) / 6f) else minOf(maxHeight / 4.1f, (maxWidth - pad * 2) / 8f, 64.dp)
        // The whole date, a short one, or none: whatever the width has room for.
        val date = when {
            narrow -> null
            maxWidth >= 234.dp -> "EEEEdMMMM"
            else -> "EEEdMMM"
        }
        Column(Modifier.padding(horizontal = pad)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append("It’s\n") }
                    if (before.isNotEmpty()) append(if (narrow) before.replace(' ', '\n') + "\n" else "$before\n")
                    withStyle(SpanStyle(color = ink.accent)) { append(hour) }
                },
                style = widgetText(size.numeral(), ink.ink, FontWeight.Bold, line = 1.08f).on(ink),
            )
            if (date != null) Text(
                DateFormat.format(DateFormat.getBestDateTimePattern(LocalConfiguration.current.locales[0], date), now).toString(),
                maxLines = 1,
                style = widgetText(16.dp.caption(), ink.ink).on(ink),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

private val TimerMinutes = listOf(5, 10, 25)

/** One tap starts a timer in the phone's own clock app. */
@Composable
internal fun TimerWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    WidgetFrame(item, drag, draggable, "Timers", menuActions, onLongPress, {
        launchClock(context, Intent(AlarmClock.ACTION_SHOW_TIMERS))
    }) {
        Glass(pill = true) {
            TimerFace { minutes ->
                val timer = Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60).putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                if (launchClock(context, timer)) Toast.makeText(context, "$minutes minute timer started", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private fun launchClock(context: Context, intent: Intent): Boolean {
    val ok = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok) Toast.makeText(context, "Your clock app can't do this", Toast.LENGTH_SHORT).show()
    return ok
}

@Composable
internal fun TimerFace(onStart: (Int) -> Unit) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = 8.dp
        val round = maxHeight - pad * 2
        val roomy = maxWidth > 150.dp
        val fits = ((maxWidth - round - pad * 2) / 72.dp).toInt().coerceIn(1, TimerMinutes.size)
        Row(Modifier.fillMaxSize().padding(pad), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (roomy) Box(Modifier.size(round).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(round * 0.5f))
            }
            TimerMinutes.take(fits).forEach { minutes ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(look.soft)
                        .clickable(role = Role.Button, onClickLabel = "Start a $minutes minute timer", onClick = rememberTap { onStart(minutes) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        buildAnnotatedString {
                            append("$minutes")
                            withStyle(SpanStyle(fontSize = 13.dp.caption(), fontWeight = FontWeight.Medium, color = look.dim)) { append(" min") }
                        },
                        maxLines = 1,
                        softWrap = false,
                        style = widgetText(20.dp.numeral(), look.bright, FontWeight.Bold),
                    )
                }
            }
        }
    }
}
