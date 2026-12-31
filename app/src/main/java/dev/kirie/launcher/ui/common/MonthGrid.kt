package dev.kirie.launcher.ui.common

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields

/** The days of [month] in weeks that begin on [firstDay] (1 is Monday), with null where another month's days would be. */
internal fun weeksOf(month: YearMonth, firstDay: Int): List<List<LocalDate?>> {
    val before = (month.atDay(1).dayOfWeek.value - firstDay + 7) % 7
    val days = List(before) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    return days.chunked(7).map { week -> week + List(7 - week.size) { null } }
}

/** A calendar to choose a day in, on the page itself. */
@Composable
internal fun MonthGrid(selected: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    // As text, because a month can't be saved as it is.
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(selected ?: today).toString()) }
    val month = YearMonth.parse(shown)
    val weeks = remember(month, firstDay) { weeksOf(month, firstDay.value) }
    val small = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = colors.muted, textAlign = TextAlign.Center)
    val name = remember(month, locale) { month.atDay(1).format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "LLLLyyyy"), locale)) }
    val spoken = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name,
                maxLines = 1,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.ink),
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            IconButton({ shown = month.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Month before", tint = colors.ink) }
            IconButton({ shown = month.plusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month", tint = colors.ink) }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp).clearAndSetSemantics { }) {
            repeat(7) { i -> Text(firstDay.plus(i.toLong()).getDisplayName(java.time.format.TextStyle.NARROW, locale), style = small, modifier = Modifier.weight(1f)) }
        }
        // Always six weeks high, so the sheet doesn't jump from month to month.
        repeat(6) { w ->
            Row(Modifier.fillMaxWidth().height(40.dp)) {
                repeat(7) { d ->
                    val day = weeks.getOrNull(w)?.get(d)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val on = day == selected
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .then(if (on) Modifier.background(colors.accent) else if (day == today) Modifier.border(1.5.dp, colors.muted, CircleShape) else Modifier)
                                    .selectable(on, role = Role.RadioButton) { onPick(day) }
                                    .semantics { contentDescription = day.format(spoken) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${day.dayOfMonth}",
                                    maxLines = 1,
                                    style = TextStyle(fontFamily = Brand, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp, color = if (on) colors.onAccent else colors.ink),
                                    modifier = Modifier.clearAndSetSemantics { },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
