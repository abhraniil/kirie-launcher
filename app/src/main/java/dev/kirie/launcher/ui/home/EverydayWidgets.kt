package dev.kirie.launcher.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Counter
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.pressScaleOf
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.settings.SwitchRow
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle as DayStyle

/** Where the Suggested apps widget gets its apps: the ones people usually open around now. */
internal class AppSuggestions(
    /** Changes when the choice of apps does (one is added to the home screen, hidden or uninstalled), not at every launch. */
    val version: Any = Unit,
    /** The best apps for an hour of the day: (hour, how many). */
    val pick: (Int, Int) -> List<AppInfo> = { _, _ -> emptyList() },
    val open: (AppInfo, Rect) -> Unit = { _, _ -> },
    /** Every app as it is now, so a new name or icon style shows without choosing again. */
    val current: List<AppInfo> = emptyList(),
)

internal val LocalAppSuggestions = compositionLocalOf { AppSuggestions() }

/** The apps you usually open around this time that aren't on the home screen already. */
@Composable
internal fun SuggestedWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val suggestions = LocalAppSuggestions.current
    val latest by rememberUpdatedState(suggestions)
    val hour = remember(rememberMinute()) { LocalTime.now().hour }
    var apps by remember { mutableStateOf(emptyList<AppInfo>()) }
    // Only when the home screen comes back, or they would change under the finger that opens one.
    LifecycleResumeEffect(suggestions.version, hour) {
        apps = latest.pick(hour, SUGGESTED_MAX)
        onPauseOrDispose { }
    }
    WidgetFrame(item, drag, draggable, "Suggested apps", menuActions, onLongPress, {}, clickLabel = "Suggested apps") {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (apps.isEmpty()) EmptyFace(Icons.Rounded.Apps, "Suggested apps", "The ones you use around this time")
            else {
                val fresh = remember(suggestions.current) { suggestions.current.associateBy { it.key } }
                SuggestedFace(apps.map { fresh[it.key] ?: it }, latest.open)
            }
        }
    }
}

/** As many apps as fit, names under them where there is room. */
@Composable
internal fun SuggestedFace(apps: List<AppInfo>, onOpen: (AppInfo, Rect) -> Unit) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp)) {
        val columns = (maxWidth / 76.dp).toInt().coerceIn(1, 6)
        val rows = (maxHeight / 88.dp).toInt().coerceIn(1, 3)
        val rowHeight = maxHeight / rows
        val named = rowHeight >= 68.dp
        val icon = minOf(rowHeight - if (named) 30.dp else 8.dp, maxWidth / columns - 14.dp, 56.dp).coerceAtLeast(24.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            apps.take(columns * rows).chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { app ->
                        key(app.key) {
                            val bounds = rememberLiveBounds()
                            val press = remember { MutableInteractionSource() }
                            val scale = pressScaleOf(press)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clickable(press, indication = null, role = Role.Button, onClick = rememberTap { onOpen(app, bounds.current()) })
                                    .semantics { contentDescription = app.label },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Image(app.icon, contentDescription = null, modifier = Modifier.size(icon).liveBounds(bounds).graphicsLayer { scaleX = scale.value; scaleY = scale.value })
                                if (named) Text(
                                    app.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = widgetText(12.dp.caption(), look.bright),
                                    modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp).clearAndSetSemantics { },
                                )
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val SUGGESTED_MAX = 18

/** What is coming up in the calendar this week. */
@Composable
internal fun AgendaWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val now = rememberMinute()
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        asked++
        if (!allowed) Toast.makeText(context, "Allow Calendar for Kirie in Android's settings to see your events here", Toast.LENGTH_LONG).show()
    }
    // Read again each minute, as the permission may have been given or taken in Android's settings.
    val allowed = remember(now, asked) { hasCalendar(context) }
    val events = rememberAgenda(allowed, now)
    WidgetFrame(
        item, drag, draggable, "Coming up", menuActions, onLongPress,
        { if (allowed) SystemActions.openCalendar(context) else ask.launch(Manifest.permission.READ_CALENDAR) },
        clickLabel = if (allowed) "Open calendar" else "Show your events",
    ) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (!allowed) EmptyFace(Icons.Rounded.EventNote, "Coming up", "Tap to show your events")
            else AgendaFace(events.orEmpty(), now) { openEvent(context, it) }
        }
    }
}

/** Today's date beside the next events; only the events on a narrow card. */
@Composable
internal fun AgendaFace(events: List<AgendaEvent>, now: Long, onOpen: (AgendaEvent) -> Unit) {
    val look = widgetLook()
    val today = remember(now) { dateOf(now) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 110.dp
        val pad = if (low) 10.dp else 18.dp
        val fits = ((maxHeight - pad * 2 + 10.dp) / AgendaRow).toInt().coerceAtLeast(1)
        val dated = maxWidth >= 250.dp
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = pad), verticalAlignment = if (low || events.isEmpty()) Alignment.CenterVertically else Alignment.Top) {
            if (dated) Column(Modifier.width(72.dp)) {
                Text(
                    today.dayOfWeek.getDisplayName(DayStyle.SHORT, LocalConfiguration.current.locales[0]),
                    maxLines = 1, softWrap = false,
                    style = widgetText(15.dp.caption(), look.strong, FontWeight.Bold),
                )
                Text("${today.dayOfMonth}", maxLines = 1, softWrap = false, style = widgetText((if (low) 26.dp else 40.dp).numeral(), look.bright, FontWeight.Bold, line = 1.05f))
            }
            AgendaList(events, now, max = fits, modifier = Modifier.weight(1f), onOpen = onOpen)
        }
    }
}

private enum class Control(val icon: ImageVector, val label: String) {
    TORCH(Icons.Rounded.FlashlightOn, "Torch"),
    INTERNET(Icons.Rounded.Wifi, "Internet"),
    BLUETOOTH(Icons.Rounded.Bluetooth, "Bluetooth"),
    SOUND(Icons.AutoMirrored.Rounded.VolumeUp, "Volume"),
    ALARM(Icons.Rounded.Alarm, "Alarms"),
}

/** The switches people reach for most. Android lets apps turn on only the torch; the rest open Android's own panel. */
@Composable
internal fun ControlsWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val torch = rememberTorch()
    WidgetFrame(item, drag, draggable, "Quick controls", menuActions, onLongPress, { open(context, Intent(Settings.ACTION_SETTINGS)) }, clickLabel = "Open Android's settings") {
        Glass(pill = true) {
            ControlsFace(torch.on) { which ->
                when (which) {
                    0 -> torch.toggle()
                    1 -> open(context, Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIFI_SETTINGS))
                    2 -> open(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    3 -> runCatching {
                        // Android's own volume slider, right over the home screen.
                        context.getSystemService(AudioManager::class.java)?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                    }
                    else -> SystemActions.openClock(context)
                }
            }
        }
    }
}

private fun open(context: Context, intent: Intent) = SystemActions.startIntent(context, intent, "Can't open that setting")

/** A row of round buttons; [onPress] gets the button's place. The torch is lit while it is on. */
@Composable
internal fun ControlsFace(torchOn: Boolean, onPress: (Int) -> Unit) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fits = (maxWidth / 68.dp).toInt().coerceIn(1, Control.entries.size)
        Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Control.entries.take(fits).forEach { control ->
                val lit = control == Control.TORCH && torchOn
                val fill by animateColorAsState(if (lit) look.strong else look.soft, KirieMotion.effects(), label = "control")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(fill)
                        .clickable(role = Role.Button, onClick = rememberTap { onPress(control.ordinal) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        control.icon,
                        contentDescription = if (control != Control.TORCH) control.label else if (torchOn) "Torch on" else "Torch off",
                        tint = if (lit) look.onStrong else look.bright,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

/** Something to count: glasses of water, laps, points. */
@Composable
internal fun CounterWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val counter = remember(stored) { Counter.decode(stored) }
    val today = dateOf(rememberMinute())
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    val save = { next: Counter -> WidgetStore.set(context, item.id, next.encode()) }
    WidgetFrame(item, drag, draggable, counter.name.ifBlank { "Counter" }, menuActions, onLongPress, { editing = true }, clickLabel = "Edit counter") {
        Glass(square = item.isSquare, corners = CardCorners) { CounterFace(counter, today) { save(counter.add(it, today)) } }
    }
    if (editing) CounterDialog(counter, today, save) { editing = false }
}

/** The count with a button on either side, or under it where the card is tall. */
@Composable
internal fun CounterFace(counter: Counter, today: LocalDate, onAdd: (Int) -> Unit) {
    val look = widgetLook()
    val count = "${counter.on(today)}"
    val name = counter.name.ifBlank { "Counter" }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val button = @Composable { icon: ImageVector, what: String, by: Int, modifier: Modifier ->
            Box(
                modifier
                    .clip(KirieShapes.Pill)
                    .background(if (by > 0) look.strong else look.soft)
                    .clickable(role = Role.Button, onClick = rememberTap { onAdd(by) }),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = what, tint = if (by > 0) look.onStrong else look.bright, modifier = Modifier.size(24.dp)) }
        }
        when {
            // Four small cells: the name, the count and both buttons, all a little smaller.
            w < 140.dp && w >= 76.dp && h < 140.dp && h >= 76.dp -> Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.strong, FontWeight.Bold))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(count, maxLines = 1, softWrap = false, style = widgetText(minOf(h * 0.26f, (w - 16.dp) / (count.length * 0.64f)).numeral(), look.bright, FontWeight.Bold, line = 1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    button(Icons.Rounded.Remove, "Take one away", -1, Modifier.weight(1f).height(30.dp))
                    button(Icons.Rounded.Add, "Add one", 1, Modifier.weight(1f).height(30.dp))
                }
            }
            // One cell: the count itself is the button.
            w < 150.dp && h < 120.dp && w < h * 1.6f -> Box(
                Modifier.fillMaxSize().clickable(role = Role.Button, onClickLabel = "Add one", onClick = rememberTap { onAdd(1) }),
                contentAlignment = Alignment.Center,
            ) { Text(count, maxLines = 1, softWrap = false, style = widgetText(minOf(h * 0.44f, w * 0.8f / count.length.coerceAtLeast(2) / 0.64f).numeral(), look.bright, FontWeight.Bold, line = 1f)) }
            h < 120.dp -> Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val side = minOf(h - if (h < 60.dp) 12.dp else 20.dp, 52.dp, w * 0.3f)
                val room = w - 20.dp - side * 2 - 8.dp
                button(Icons.Rounded.Remove, "Take one away", -1, Modifier.size(side))
                Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(count, maxLines = 1, softWrap = false, style = widgetText(minOf(h * 0.4f, 32.dp, room / (count.length * 0.64f)).numeral(), look.bright, FontWeight.Bold, line = 1.05f))
                    if (h >= 84.dp) Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
                }
                button(Icons.Rounded.Add, "Add one", 1, Modifier.size(side))
            }
            else -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.strong, FontWeight.Bold))
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    val size = minOf((h - 100.dp) * 0.8f, (w - 32.dp) / (count.length * 0.64f), 72.dp)
                    Text(count, maxLines = 1, softWrap = false, style = widgetText(size.numeral(), look.bright, FontWeight.Bold, line = 1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    button(Icons.Rounded.Remove, "Take one away", -1, Modifier.weight(1f).height(40.dp))
                    button(Icons.Rounded.Add, "Add one", 1, Modifier.weight(1f).height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun CounterDialog(counter: Counter, today: LocalDate, onChange: (Counter) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(counter.name) }
    val named = { counter.copy(name = name.trim().take(40)) }
    val leave = {
        if (named() != counter) onChange(named())
        onDismiss()
    }
    WidgetDialog(
        "Counter", leave,
        side = { if (counter.on(today) != 0) TextAction("Back to 0") { onChange(named().reset()) } },
    ) {
        PaperField(
            name, { name = it }, "Water, laps, points…",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            onDone = leave,
        )
        SwitchRow("Start at 0 every day", "", counter.daily) { onChange(named().copy(count = counter.on(today), daily = it, day = today.toEpochDay())) }
    }
}
