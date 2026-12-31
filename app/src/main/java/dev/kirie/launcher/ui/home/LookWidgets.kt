package dev.kirie.launcher.ui.home

import android.app.ActivityManager
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppPanel
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalAppsByKey
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.settings.AppSwitchDialog
import dev.kirie.launcher.weather.WeatherCodec
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

/*
 * The widgets made for the starter looks. Each can also be added from the widget gallery, except the
 * app card, which needs apps chosen for it first.
 */

@Composable
internal fun LookWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current

    @Composable
    fun framed(title: String, onClick: () -> Unit, content: @Composable () -> Unit) =
        WidgetFrame(item, drag, draggable, title, menuActions, onLongPress, onClick) { content() }

    when (item.kind) {
        KirieWidget.APP_PANEL -> AppPanelWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.AGE -> AgeWidget(item, drag, draggable, menuActions, onLongPress)
        KirieWidget.CARD_CLOCK -> framed("Clock", { SystemActions.openClock(context) }) { Glass { CardClockFace(rememberMinute()) } }
        KirieWidget.TILE_CLOCK -> framed("Clock", { SystemActions.openClock(context) }) { TileClockFace(rememberMinute()) }
        KirieWidget.PIXEL_CLOCK -> framed("Clock", { SystemActions.openClock(context) }) { PixelClockFace(rememberMinute(), rememberBattery().share) }
        KirieWidget.DATE_LINE -> framed("Clock", { SystemActions.openClock(context) }) { DateLineFace(rememberMinute()) }
        KirieWidget.MONTH_WORD -> framed("Calendar", { SystemActions.openCalendar(context) }) {
            val weather = rememberWeather()
            val f = weather.forecast.takeIf { weather.configured }
            MonthWordFace(
                rememberMinute(),
                sky = f?.let { WeatherCodec.describe(it.code) },
                range = f?.let { "${WeatherCodec.degrees(it.lowC, weather.fahrenheit)} / ${WeatherCodec.degrees(it.highC, weather.fahrenheit)}" },
            )
        }
        KirieWidget.WEEK -> framed("Calendar", { SystemActions.openCalendar(context) }) { Glass(corners = CardCorners) { WeekFace(rememberMinute()) } }
        KirieWidget.BATTERY_BAR -> framed("Battery", { SystemActions.openBatterySettings(context) }) { Glass(corners = CardCorners) { BatteryBarFace(rememberBattery()) } }
        KirieWidget.TILES -> framed("Wi-Fi and Bluetooth", { openWifi(context) }) {
            // Read every few seconds while seen: there is nothing to listen to without more permissions.
            val tick = rememberTime(3_000).longValue
            val wifi = remember(tick) { Settings.Global.getInt(context.contentResolver, Settings.Global.WIFI_ON, 0).let { it == 1 || it == 2 } }
            val bluetooth = remember(tick) { Settings.Global.getInt(context.contentResolver, Settings.Global.BLUETOOTH_ON, 0) == 1 }
            TilesFace(wifi, bluetooth, rememberTap { openWifi(context) }, rememberTap { SystemActions.startIntent(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Can't open that setting") })
        }
        KirieWidget.PHONE_STATUS -> framed("Phone status", { openStorage(context) }) {
            val tick = rememberTime(5_000).longValue
            val status = remember(tick) { phoneStatus(context) }
            Glass(corners = CardCorners) { PhoneStatusFace(status) }
        }
        else -> Unit
    }
}

private fun openWifi(context: Context) = SystemActions.startIntent(
    context, Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS), "Can't open that setting",
)

private fun openStorage(context: Context) =
    SystemActions.startIntent(context, Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), "Can't open that setting")

/** The widget with made-up contents, for the gallery and pictures. [name] is unused but for app cards. */
@Composable
internal fun LookSample(kind: KirieWidget, now: Long, name: String) {
    when (kind) {
        KirieWidget.APP_PANEL -> {
            val apps = LocalAppsByPackage.current
            Glass(corners = CardCorners) { AppPanelFace(name, remember(apps) { apps.values.sortedBy { it.label }.take(6) }) { _, _ -> } }
        }
        KirieWidget.CARD_CLOCK -> Glass { CardClockFace(now) }
        KirieWidget.TILE_CLOCK -> TileClockFace(now)
        KirieWidget.PIXEL_CLOCK -> PixelClockFace(now, 0.82f)
        KirieWidget.DATE_LINE -> DateLineFace(now)
        KirieWidget.MONTH_WORD -> MonthWordFace(now, "Partly cloudy", "15° / 24°")
        KirieWidget.WEEK -> Glass(corners = CardCorners) { WeekFace(now) }
        KirieWidget.AGE -> Glass(corners = CardCorners) { AgeFace(LocalDate.now().minusYears(24).minusDays(100), now) }
        KirieWidget.BATTERY_BAR -> Glass(corners = CardCorners) { BatteryBarFace(BatteryState(82, false, false, -1L)) }
        KirieWidget.TILES -> TilesFace(wifi = true, bluetooth = false, {}, {})
        KirieWidget.PHONE_STATUS -> Glass(corners = CardCorners) { PhoneStatusFace(PhoneStatus(0.62f, "48 GB", 0.54f, "3.6 GB", music = false)) }
        else -> Unit
    }
}

// App card

@Composable
private fun AppPanelWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val panel = remember(stored) { AppPanel.decode(stored) }
    val byKey = LocalAppsByKey.current
    val open = LocalAppSuggestions.current.open
    val apps = remember(panel, byKey) { panel.apps.mapNotNull { byKey[it] } }
    var choosing by rememberSaveable(item.id) { mutableStateOf(false) }
    WidgetFrame(
        item, drag, draggable, panel.name.ifEmpty { "Apps" },
        listOf(IconMenuAction("Choose apps") { choosing = true }) + menuActions,
        onLongPress, { if (apps.isEmpty()) choosing = true }, clickLabel = "Apps",
    ) {
        Glass(corners = CardCorners) {
            if (apps.isEmpty()) EmptyFace(Icons.Rounded.Apps, "Apps", "Tap to choose")
            else AppPanelFace(panel.name, apps) { app, bounds -> open(app, bounds) }
        }
    }
    if (choosing) {
        val all = remember(byKey) { byKey.values.sortedBy { it.label.lowercase() } }
        AppSwitchDialog(
            "Choose apps", all, panel.apps.toSet(), "On the card", "Not on the card",
            // Read afresh, so quick taps don't undo each other.
            { app, _ -> WidgetStore.set(context, item.id, AppPanel.decode(WidgetStore.get(context, item.id)).toggle(app.key).encode()) },
        ) { choosing = false }
    }
}

/** A named wide card shows its name and overlapping round icons; any other a grid of icons. */
@Composable
internal fun AppPanelFace(name: String, apps: List<AppInfo>, onOpen: (AppInfo, Rect) -> Unit) {
    val look = widgetLook()
    // Also while the pictures of a look are still being drawn.
    if (apps.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth
        if (name.isNotEmpty() && w >= 240.dp) {
            val face = min(h - 22.dp, 52.dp).coerceAtLeast(28.dp)
            val step = face - 10.dp
            val fits = ((w - 120.dp - face) / step).toInt().plus(1).coerceIn(1, apps.size.coerceAtMost(5))
            Row(Modifier.fillMaxSize().padding(start = 22.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(18.dp.caption(), look.bright, FontWeight.Bold))
                    if (h >= 56.dp) Text("${apps.size} apps", maxLines = 1, style = widgetText(12.dp.caption(), look.dim))
                }
                Box(Modifier.width(face + step * (fits - 1)).height(face)) {
                    apps.take(fits).forEachIndexed { i, app ->
                        key(app.key) {
                            Box(Modifier.offset(x = step * i).size(face).clip(CircleShape).background(look.soft), contentAlignment = Alignment.Center) {
                                PanelIcon(app, face - 8.dp, onOpen)
                            }
                        }
                    }
                }
            }
        } else {
            val rows = if (h >= 84.dp && apps.size > 3 && w < 46.dp * apps.size) 2 else 1
            val columns = minOf((apps.size + rows - 1) / rows, (w / 40.dp).toInt().coerceAtLeast(1))
            val icon = min(min((h - 12.dp) / rows - 6.dp, (w - 16.dp) / columns - 8.dp), 46.dp).coerceAtLeast(20.dp)
            Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                apps.take(columns * rows).chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { app -> key(app.key) { PanelIcon(app, icon, onOpen) } }
                        repeat(columns - row.size) { Spacer(Modifier.size(icon)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelIcon(app: AppInfo, size: Dp, onOpen: (AppInfo, Rect) -> Unit) {
    val bounds = rememberLiveBounds()
    Image(
        app.icon,
        contentDescription = app.label,
        modifier = Modifier.size(size).clickable(
            remember { MutableInteractionSource() }, indication = null, role = Role.Button,
            onClick = rememberTap { onOpen(app, bounds.current()) },
        ),
    )
}

// Clocks and dates

private fun clock(context: Context, now: Long): String {
    val is24 = DateFormat.is24HourFormat(context)
    return DateFormat.format(if (is24) "HH:mm" else "h:mm", now).toString()
}

private fun dateOf(now: Long, skeleton: String): String =
    DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton), now).toString()

/** The time large in the middle of a card, the date under it. */
@Composable
internal fun CardClockFace(now: Long) {
    val look = widgetLook()
    val time = clock(LocalContext.current, now)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = min(maxHeight * 0.52f, maxWidth * 0.26f)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time, maxLines = 1, softWrap = false, style = widgetText(size.numeral(), look.bright, FontWeight.Bold, line = 1.05f))
            if (this@BoxWithConstraints.maxHeight >= 80.dp) {
                Text(dateOf(now, "EEEMMMMd"), maxLines = 1, style = widgetText(16.dp.caption(), look.dim, FontWeight.SemiBold))
            }
        }
    }
}

/** Hours and minutes on two soft tiles, amber and mint, the date under them. */
@Composable
internal fun TileClockFace(now: Long) {
    val time = clock(LocalContext.current, now)
    val dark = LocalIconStyle.current.darkLabels
    BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "$time, ${dateOf(now, "EEEEMMMMd")}" }) {
        val dated = maxHeight >= 72.dp
        val tile = min(maxHeight - if (dated) 24.dp else 6.dp, maxWidth * 0.3f)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(time.substringBefore(':') to Color(0xFFFFE0A3), time.substringAfter(':') to Color(0xFFCDEBC2)).forEach { (text, colour) ->
                    Box(Modifier.size(tile * 1.3f, tile).background(colour, RoundedCornerShape(tile * 0.3f)), contentAlignment = Alignment.Center) {
                        Text(text, maxLines = 1, softWrap = false, style = widgetText((tile * 0.66f).numeral(), Color(0xFF221C0E), FontWeight.ExtraBold, line = 1f))
                    }
                }
            }
            if (dated) Text(
                dateOf(now, "EEEEdMMMM"),
                maxLines = 1,
                style = widgetText(13.dp.caption(), if (dark) Color(LabelColor.INK.argb) else Color.White, FontWeight.SemiBold),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Digits and the colon on a grid 5 wide and 7 high, row by row. */
private val Blocks = mapOf(
    '0' to "01110100011001110101110011000101110",
    '1' to "00100011000010000100001000010001110",
    '2' to "01110100010000100010001000100011111",
    '3' to "11110000010000101110000010000111110",
    '4' to "00010001100101010010111110001000010",
    '5' to "11111100001111000001000011000101110",
    '6' to "00110010001000011110100011000101110",
    '7' to "11111000010001000100010000100001000",
    '8' to "01110100011000101110100011000101110",
    '9' to "01110100011000101111000010001001100",
    ':' to "00000001000010000000001000010000000",
)

/** The time in chunky blocks, the date on a yellow tag and the battery as a health bar. */
@Composable
internal fun PixelClockFace(now: Long, battery: Float) {
    val time = clock(LocalContext.current, now)
    val date = dateOf(now, "EEEMMMd").uppercase()
    val night = Color(0xFF1C2A4A)
    Column(
        Modifier.fillMaxSize().padding(start = 14.dp, top = 6.dp).clearAndSetSemantics { contentDescription = "$time, $date" },
        verticalArrangement = Arrangement.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            // Each character is 5 blocks and a gap of one.
            val block = min(maxWidth / (time.length * 6 + 1), min(maxHeight - 40.dp, 92.dp) / 8)
            Canvas(Modifier.size(block * (time.length * 6), block * 8)) {
                val u = block.toPx()
                fun draw(dx: Float, dy: Float, colour: Color) = time.forEachIndexed { i, c ->
                    val bits = Blocks[c] ?: return@forEachIndexed
                    bits.forEachIndexed { b, bit ->
                        if (bit == '1') drawRect(colour, Offset((i * 6 + b % 5) * u + dx, (b / 5) * u + dy), Size(u + 0.5f, u + 0.5f))
                    }
                }
                draw(u * 0.6f, u * 0.6f, night)
                draw(0f, 0f, Color.White)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(
                date,
                maxLines = 1,
                style = widgetText(12.dp.caption(), night, FontWeight.ExtraBold),
                modifier = Modifier.background(Color(0xFFFFD257), RoundedCornerShape(5.dp)).padding(horizontal = 10.dp, vertical = 3.dp),
            )
            Text("HP", maxLines = 1, style = widgetText(12.dp.caption(), night, FontWeight.ExtraBold), modifier = Modifier.padding(start = 14.dp, end = 6.dp))
            Canvas(Modifier.size(84.dp, 12.dp)) {
                val round = CornerRadius(3.dp.toPx())
                drawRoundRect(night, cornerRadius = round)
                val edge = 2.dp.toPx()
                drawRect(
                    if (battery <= 0.15f) Color(0xFFFF6B6B) else Color(0xFF6BE07A),
                    Offset(edge, edge), Size((size.width - edge * 2) * battery.coerceIn(0f, 1f), size.height - edge * 2),
                )
            }
        }
    }
}

/** "31 December | 14:05" on one line, a short rule under it, straight on the wallpaper. */
@Composable
internal fun DateLineFace(now: Long) {
    val time = clock(LocalContext.current, now)
    val dark = LocalIconStyle.current.darkLabels
    val ink = if (dark) Color(LabelColor.INK.argb) else Color.White
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val size = min(min(maxWidth / 14, maxHeight * 0.34f), 30.dp)
        val shadow = if (dark) null else Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 10f)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${dateOf(now, "MMMMd")}  |  $time", maxLines = 1, style = widgetText(size.numeral(), ink, FontWeight.SemiBold).copy(shadow = shadow))
            Box(Modifier.padding(top = 8.dp).size(28.dp, 3.dp).background(ink.copy(alpha = 0.85f), CircleShape))
        }
    }
}

/** The month as one big word, with the date and, when a place is set, the weather in small capitals. */
@Composable
internal fun MonthWordFace(now: Long, sky: String?, range: String?) {
    val dark = LocalIconStyle.current.darkLabels
    val ink = if (dark) Color(LabelColor.INK.argb) else Color.White
    val month = dateOf(now, "LLL").lowercase().trimEnd('.')
    val lines = listOfNotNull(dateOf(now, "EEEEd"), sky, range)
    val dots = listOf(Color(0xFF6FC3A6), Color(0xFFF2D25C), Color.White)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 130.dp
        val big = if (low) maxHeight * 0.5f else min(maxHeight * 0.5f, maxWidth * 0.3f)
        val word = @Composable {
            Text(month, maxLines = 1, softWrap = false, style = widgetText(big.numeral(), ink, FontWeight.ExtraBold, line = 1f).copy(letterSpacing = (-0.02).em))
        }
        val words = @Composable {
            Column {
                lines.forEachIndexed { i, line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(dots[i], CircleShape))
                        Text(line.uppercase(), maxLines = 1, style = widgetText(11.dp.caption(), ink, FontWeight.Bold).copy(letterSpacing = 0.15.em), modifier = Modifier.padding(start = 7.dp))
                    }
                }
            }
        }
        if (low) Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            word()
            Box(Modifier.padding(start = 16.dp)) { words() }
        } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            word()
            words()
        }
    }
}

/** This week, day by day, today on a scalloped disc. */
@Composable
internal fun WeekFace(now: Long) {
    val look = widgetLook()
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val fields = WeekFields.of(Locale.getDefault())
    val first = today.with(fields.dayOfWeek(), 1L)
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
        val titled = maxHeight >= 70.dp
        val disc = min(min(maxWidth / 7 - 4.dp, maxHeight - if (titled) 36.dp else 16.dp), 34.dp).coerceAtLeast(16.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            if (titled) Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
                Text(dateOf(now, "LLLL"), maxLines = 1, style = widgetText(16.dp.caption(), look.bright, FontWeight.Bold))
                Text("Week ${today.get(fields.weekOfWeekBasedYear())}", maxLines = 1, style = widgetText(11.dp.caption(), look.dim), modifier = Modifier.padding(start = 8.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { i ->
                    val day = first.plusDays(i.toLong())
                    val isToday = day == today
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(disc), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                if (isToday) drawPath(cookiePath(Offset(size.width / 2, size.height / 2), size.minDimension / 2, lobes = 10, depth = 0.1f), look.strong)
                                else drawCircle(look.soft)
                            }
                            Text("${day.dayOfMonth}", maxLines = 1, style = widgetText((disc * 0.42f).numeral(), if (isToday) look.onStrong else look.bright, FontWeight.Bold))
                        }
                        Text(day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()), maxLines = 1, style = widgetText(10.dp.caption(), look.dim))
                    }
                }
            }
        }
    }
}

// Age

@Composable
private fun AgeWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val born = remember(stored) { stored?.toLongOrNull()?.let(LocalDate::ofEpochDay) }
    fun choose() {
        val start = born ?: LocalDate.of(2000, 1, 1)
        DatePickerDialog(context, { _, y, m, d -> WidgetStore.set(context, item.id, LocalDate.of(y, m + 1, d).toEpochDay().toString()) }, start.year, start.monthValue - 1, start.dayOfMonth)
            .apply { datePicker.maxDate = System.currentTimeMillis() }
            .show()
    }
    WidgetFrame(
        item, drag, draggable, "Age",
        if (born == null) menuActions else listOf(IconMenuAction("Change birthday", ::choose)) + menuActions,
        onLongPress, ::choose, clickLabel = "Set birthday",
    ) {
        Glass(corners = CardCorners) {
            if (born == null) EmptyFace(Icons.Rounded.Cake, "Age", "Tap to set")
            else AgeFace(born, rememberTime(1_000).longValue)
        }
    }
}

/** Years lived, to six places, so it can be seen to grow. */
@Composable
internal fun AgeFace(born: LocalDate, now: Long) {
    val look = widgetLook()
    val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault())
    var years = ChronoUnit.YEARS.between(born, at.toLocalDate())
    if (born.plusYears(years).isAfter(at.toLocalDate())) years--
    val last = born.plusYears(years).atStartOfDay()
    val part = ChronoUnit.SECONDS.between(last, at).toDouble() / ChronoUnit.SECONDS.between(last, born.plusYears(years + 1).atStartOfDay())
    val fraction = "." + (part.coerceIn(0.0, 0.999999) * 1_000_000).toInt().toString().padStart(6, '0')
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val big = min(min(maxHeight * 0.42f, maxWidth * 0.18f), 34.dp)
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.Center) {
            Text("Age", maxLines = 1, style = widgetText(12.dp.caption(), look.dim))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$years", maxLines = 1, style = widgetText(big.numeral(), look.bright, FontWeight.ExtraBold, line = 1f))
                Text(fraction, maxLines = 1, softWrap = false, style = widgetText((big * 0.5f).numeral(), look.strong, FontWeight.Bold, line = 1.15f))
            }
        }
    }
}

// Battery, switches and the phone

@Composable
internal fun BatteryBarFace(battery: BatteryState) {
    val look = widgetLook()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            (if (battery.charging) "CHARGING " else "BATTERY ") + battery.percent,
            maxLines = 1,
            style = widgetText(12.dp.caption(), look.bright, FontWeight.Bold).copy(letterSpacing = 0.1.em),
        )
        Canvas(Modifier.padding(top = 8.dp).fillMaxWidth().height(10.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(look.faint, cornerRadius = round)
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFFF2B55C), Color(0xFFD6336C))),
                size = Size((size.width * battery.share).coerceAtLeast(size.height), size.height),
                cornerRadius = round,
            )
        }
    }
}

/** Two tiles that say whether Wi-Fi and Bluetooth are on. A tap opens Android's panel to switch them. */
@Composable
internal fun TilesFace(wifi: Boolean, bluetooth: Boolean, onWifi: () -> Unit, onBluetooth: () -> Unit) {
    Row(Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Tile("Wi-Fi", wifi, if (wifi) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, onWifi, Modifier.weight(1f))
        Tile("Bluetooth", bluetooth, if (bluetooth) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled, onBluetooth, Modifier.weight(1f))
    }
}

@Composable
private fun Tile(name: String, on: Boolean, icon: ImageVector, onClick: () -> Unit, modifier: Modifier) {
    val look = widgetLook()
    Box(modifier.height(min(PillHeight, 64.dp))) {
        Glass(Modifier.fillMaxSize(), corners = CardCorners) {
            Row(
                Modifier.fillMaxSize().clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "$name ${if (on) "on" else "off"}" }.padding(start = 16.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.bright, FontWeight.Bold))
                    Text(if (on) "On" else "Off", maxLines = 1, style = widgetText(11.dp.caption(), look.dim))
                }
                Icon(icon, contentDescription = null, tint = if (on) look.strong else look.dim, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Shares are of what is used; the texts say what is free. */
internal data class PhoneStatus(val storageUsed: Float, val storageFree: String, val memoryUsed: Float, val memoryFree: String, val music: Boolean)

private fun phoneStatus(context: Context): PhoneStatus {
    val storage = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    val total = storage?.totalBytes ?: 0L
    val free = storage?.availableBytes ?: 0L
    val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it) }
    fun used(free: Long, total: Long) = if (total > 0) (1f - free.toFloat() / total).coerceIn(0f, 1f) else 0f
    return PhoneStatus(
        used(free, total), gigabytes(free),
        used(memory.availMem, memory.totalMem), gigabytes(memory.availMem),
        context.getSystemService(AudioManager::class.java)?.isMusicActive == true,
    )
}

private fun gigabytes(bytes: Long): String {
    val gb = bytes / 1_000_000_000.0
    return if (gb >= 10) "${gb.roundToInt()} GB" else String.format(Locale.getDefault(), "%.1f GB", gb)
}

/** Three rings: music, free storage and free memory. */
@Composable
internal fun PhoneStatusFace(status: PhoneStatus) {
    Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Ring("Music", if (status.music) "Playing" else "Stopped", if (status.music) 1f else 0.7f, Color(0xFF3CD6B0), Modifier.weight(1f))
        Ring("Storage", "${status.storageFree} free", status.storageUsed, Color(0xFFB36BF0), Modifier.weight(1f))
        Ring("Memory", "${status.memoryFree} free", status.memoryUsed, Color(0xFFF07A7A), Modifier.weight(1f))
    }
}

@Composable
private fun Ring(name: String, value: String, share: Float, colour: Color, modifier: Modifier) {
    val look = widgetLook()
    BoxWithConstraints(modifier.fillMaxHeight().semantics(mergeDescendants = true) {}) {
        val ring = min(min(maxHeight - 34.dp, maxWidth - 16.dp), 40.dp).coerceAtLeast(16.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(ring)) {
                val width = size.minDimension * 0.14f
                val inset = Offset(width / 2, width / 2)
                val arc = Size(size.width - width, size.height - width)
                drawArc(look.faint, 0f, 360f, false, inset, arc, style = Stroke(width))
                drawArc(colour, -90f, 360f * share, false, inset, arc, style = Stroke(width, cap = StrokeCap.Round))
            }
            Text(name, maxLines = 1, style = widgetText(11.dp.caption(), look.bright, FontWeight.Bold), modifier = Modifier.padding(top = 4.dp))
            Text(value, maxLines = 1, softWrap = false, style = widgetText(10.dp.caption(), look.dim))
        }
    }
}
