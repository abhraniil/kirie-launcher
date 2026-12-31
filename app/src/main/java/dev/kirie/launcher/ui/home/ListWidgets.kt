package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Habit
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.TodoList
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.settings.Hue
import dev.kirie.launcher.ui.settings.NoteText
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields

internal fun dateOf(now: Long): LocalDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()

/** Things to do: tick them on the card, tap the card to change the list. */
@Composable
internal fun TodoWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val list = remember(stored) { TodoList.decode(stored) }
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    val save = { next: TodoList -> WidgetStore.set(context, item.id, next.encode()) }
    WidgetFrame(item, drag, draggable, "To-do list", menuActions, onLongPress, { editing = true }) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (list.items.isEmpty()) EmptyFace(Icons.Rounded.Checklist, "To-do", "Tap to add something") else TodoFace(list) { save(list.toggle(it)) }
        }
    }
    if (editing) TodoDialog(list, save) { editing = false }
}

/** As many lines as fit, what's left to do first. [onToggle] gets the line's place in the whole list. */
@Composable
internal fun TodoFace(list: TodoList, onToggle: (Int) -> Unit) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 120.dp
        val top = if (low) 8.dp else 16.dp
        val small = maxWidth < 130.dp
        val header = if (low) 0.dp else 32.dp
        val fits = ((maxHeight - top * 2 - header + 4.dp) / TodoRow).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize().padding(horizontal = if (small) 10.dp else 16.dp, vertical = top), verticalArrangement = if (low) Arrangement.Center else Arrangement.Top) {
            if (!low) {
                Row(Modifier.height(header), verticalAlignment = Alignment.Top) {
                    Text("To-do", maxLines = 1, softWrap = false, style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold), modifier = Modifier.weight(1f).alignByBaseline())
                    Text(if (list.left == 0) "All done" else "${list.left} left", maxLines = 1, softWrap = false, style = widgetText(14.dp.caption(), look.strong, FontWeight.SemiBold), modifier = Modifier.alignByBaseline())
                }
            }
            list.ordered.take(fits).forEach { (index, todo) ->
                val tick = rememberTap { onToggle(index) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(TodoRow)
                        .clip(KirieShapes.Pill)
                        .toggleable(todo.done, role = Role.Checkbox) { tick() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TickCircle(todo.done, if (small) 16.dp else 20.dp, line = look.dim, fill = look.strong, tick = look.onStrong)
                    Text(
                        todo.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = widgetText((if (small) 13.dp else 15.dp).caption(), if (todo.done) look.dim else look.bright).copy(textDecoration = if (todo.done) TextDecoration.LineThrough else null),
                        modifier = Modifier.padding(start = if (small) 6.dp else 10.dp),
                    )
                }
            }
        }
    }
}

private val TodoRow = 36.dp

@Composable
private fun TodoDialog(list: TodoList, onChange: (TodoList) -> Unit, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    var draft by rememberSaveable { mutableStateOf("") }
    // What was typed but not yet added must not be lost by leaving.
    val leave = {
        if (draft.isNotBlank()) onChange(list.add(draft))
        onDismiss()
    }
    WidgetDialog(
        "To-do", leave,
        side = { if (list.items.any { it.done }) TextAction("Clear done") { onChange(list.withoutDone()) } },
    ) {
        PaperField(
            draft, { draft = it }, "Add something to do",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            onDone = {
                onChange(list.add(draft))
                draft = ""
            },
        )
        LazyColumn(Modifier.heightIn(max = 288.dp).padding(top = 8.dp)) {
            items(list.ordered) { (index, todo) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(KirieShapes.Inner)
                            .toggleable(todo.done, role = Role.Checkbox) { onChange(list.toggle(index)) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TickCircle(todo.done, 22.dp, line = colors.muted, fill = Hue.GREEN.color, tick = if (colors.dark) Color.Black else Color.White, modifier = Modifier.padding(start = 4.dp))
                        Text(
                            todo.text,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            style = rowText(if (todo.done) colors.muted else colors.ink).copy(textDecoration = if (todo.done) TextDecoration.LineThrough else null),
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                    }
                    RemoveButton(todo.text) { onChange(list.remove(index)) }
                }
            }
        }
    }
}

/** One habit: a tap ticks today, and the dots show the weeks behind it. */
@Composable
internal fun HabitWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val habit = remember(stored) { Habit.decode(stored) }
    val today = dateOf(rememberMinute())
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    val named = habit.name.isNotBlank()
    val save = { next: Habit -> WidgetStore.set(context, item.id, next.encode()) }
    WidgetFrame(
        item, drag, draggable, habit.name.ifBlank { "Habit" },
        if (named) listOf(IconMenuAction("Edit habit") { editing = true }) + menuActions else menuActions,
        onLongPress,
        { if (named) save(habit.toggle(today)) else editing = true },
        clickLabel = if (!named) "Choose a habit" else if (habit.isDone(today)) "Take today's tick away" else "Tick today",
    ) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (named) HabitFace(habit, today) else EmptyFace(Icons.Rounded.EventRepeat, "Habit", "Something to do every day")
        }
    }
    if (editing) HabitDialog(habit.name, { save(habit.copy(name = it)) }) { editing = false }
}

/** The name and today's tick, a column of dots for each week, and the days in a row. */
@Composable
internal fun HabitFace(habit: Habit, today: LocalDate) {
    val look = widgetLook()
    val done = habit.isDone(today)
    val streak = habit.streak(today)
    val words = when {
        streak == 0 -> "Tap to tick today"
        streak == 1 -> "1 day"
        else -> "$streak days in a row"
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 120.dp
        val tick = @Composable { TickCircle(done, 28.dp, line = look.dim, fill = look.strong, tick = look.onStrong) }
        if (low && maxWidth < 130.dp && maxHeight >= 72.dp) {
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(habit.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.bright, FontWeight.Bold))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (streak == 1) "1 day" else "$streak days", maxLines = 1, softWrap = false, style = widgetText(12.dp.caption(), look.dim), modifier = Modifier.weight(1f))
                    tick()
                }
            }
        } else if (low) {
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(habit.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold))
                    Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
                }
                tick()
            }
        } else {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(habit.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold), modifier = Modifier.weight(1f).padding(end = 8.dp))
                    tick()
                }
                HabitDots(habit, today, Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp))
                Text(words, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), if (streak > 0) look.strong else look.dim, FontWeight.SemiBold))
            }
        }
    }
}

/** A week per column, this one last, a dot per day. */
@Composable
private fun HabitDots(habit: Habit, today: LocalDate, modifier: Modifier) {
    val look = widgetLook()
    val row = (today.dayOfWeek.value - WeekFields.of(LocalConfiguration.current.locales[0]).firstDayOfWeek.value + 7) % 7
    Canvas(modifier) {
        val step = size.height / 7
        val dot = step * 0.37f
        val weeks = ((size.width - dot * 2) / step).toInt() + 1
        val across = if (weeks > 1) (size.width - dot * 2) / (weeks - 1) else 0f
        for (week in 0 until weeks) for (day in 0 until 7) {
            val ago = (weeks - 1 - week) * 7 + row - day
            if (ago < 0) continue
            val at = Offset(dot + week * across, step * (day + 0.5f))
            when {
                habit.isDone(today.minusDays(ago.toLong())) -> drawCircle(look.strong, dot, at)
                ago == 0 -> drawCircle(look.strong, dot * 0.84f, at, style = Stroke(dot * 0.32f))
                else -> drawCircle(look.faint, dot, at)
            }
        }
    }
}

@Composable
private fun HabitDialog(name: String, onName: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(name) }
    val latest by rememberUpdatedState(text)
    val leave = {
        if (latest.isNotBlank()) onName(latest.trim().take(40))
        onDismiss()
    }
    WidgetDialog("Habit", leave) {
        PaperField(
            text, { text = it }, "Read, walk, drink water…",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            onDone = leave,
        )
        NoteText("Tap the widget each day you do it. Its long-press menu changes the name.")
    }
}
