package dev.kirie.launcher.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the widgets that hold something of your own (lists, habits, dates, people) keep, by widget id. */
object WidgetStore {
    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("kirie_widgets", Context.MODE_PRIVATE)

    fun get(context: Context, id: String): String? = prefs(context).getString(id, null)

    fun set(context: Context, id: String, value: String) = prefs(context).edit().putString(id, value).apply()

    fun remove(context: Context, id: String) = prefs(context).edit().remove(id).apply()

    /** What the widgets in [ids] keep, for a backup. */
    fun export(context: Context, ids: Collection<String>): Map<String, String> =
        ids.mapNotNull { id -> get(context, id)?.let { id to it } }.toMap()

    fun import(context: Context, widgets: Map<String, String>, replaceIds: Set<String> = emptySet()) {
        if (widgets.isEmpty() && replaceIds.isEmpty()) return
        val written = prefs(context).edit().apply {
            replaceIds.forEach(::remove)
            widgets.forEach { (id, value) -> putString(id, value) }
        }.commit()
        if (!written) throw java.io.IOException("Couldn't save restored widget data")
    }
}

private inline fun <T> readJson(text: String?, empty: T, read: (JSONObject) -> T): T =
    if (text.isNullOrBlank()) empty else runCatching { read(JSONObject(text)) }.getOrDefault(empty)

private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull(::optJSONObject)

/** One line of the To-do widget. */
data class Todo(val text: String, val done: Boolean = false)

data class TodoList(val items: List<Todo> = emptyList()) {
    /** What is left to do first, then what is done; each keeps the order it was written in. */
    val ordered: List<IndexedValue<Todo>> get() = items.withIndex().sortedBy { it.value.done }
    val left: Int get() = items.count { !it.done }

    fun toggle(index: Int) = copy(items = items.mapIndexed { i, t -> if (i == index) t.copy(done = !t.done) else t })
    fun add(text: String) = text.trim().take(MAX_TEXT).let { if (it.isEmpty() || items.size >= MAX) this else copy(items = items + Todo(it)) }
    fun remove(index: Int) = copy(items = items.filterIndexed { i, _ -> i != index })
    fun withoutDone() = copy(items = items.filterNot { it.done })

    fun encode(): String = JSONObject().put(
        "items",
        JSONArray().apply { items.forEach { put(JSONObject().put("t", it.text).put("d", it.done)) } },
    ).toString()

    companion object {
        const val MAX = 50
        private const val MAX_TEXT = 120

        fun decode(text: String?): TodoList = readJson(text, TodoList()) { o ->
            TodoList(o.optJSONArray("items").objects().map { Todo(it.optString("t"), it.optBoolean("d")) }.filter { it.text.isNotBlank() }.take(MAX))
        }
    }
}

/** Something to do every day, and the days it was done (as days since 1970). */
data class Habit(val name: String = "", val days: Set<Long> = emptySet()) {
    fun isDone(day: LocalDate) = day.toEpochDay() in days

    /** Ticks [day] or takes the tick away. Days too long ago to be drawn are let go. */
    fun toggle(day: LocalDate): Habit {
        val d = day.toEpochDay()
        return copy(days = (if (d in days) days - d else days + d).filterTo(HashSet()) { it > d - KEEP_DAYS })
    }

    /** Days in a row up to [today]. Not having done it yet today doesn't break the row. */
    fun streak(today: LocalDate): Int {
        var day = today.toEpochDay()
        if (day !in days) day--
        var count = 0
        while (day in days) { count++; day-- }
        return count
    }

    fun encode(): String = JSONObject().put("name", name).put("days", JSONArray(days.sorted())).toString()

    companion object {
        private const val KEEP_DAYS = 1100L

        fun decode(text: String?): Habit = readJson(text, Habit()) { o ->
            val days = o.optJSONArray("days") ?: JSONArray()
            Habit(o.optString("name"), (0 until days.length()).mapTo(HashSet()) { days.getLong(it) })
        }
    }
}

/** A day to look forward to (or to count from). [yearly] is for birthdays: it always means the next one. */
data class Countdown(val title: String = "", val date: LocalDate? = null, val yearly: Boolean = false) {
    /** The day counted to, seen from [today]. */
    fun target(today: LocalDate): LocalDate? {
        val d = date ?: return null
        if (!yearly) return d
        // From the date itself, so 29 February only moves to the 28th in years without one.
        val thisYear = d.withYear(today.year)
        return if (thisYear.isBefore(today)) d.withYear(today.year + 1) else thisYear
    }

    /** Days until it: 0 today, negative once it has passed. */
    fun daysLeft(today: LocalDate): Long? = target(today)?.let { ChronoUnit.DAYS.between(today, it) }

    fun encode(): String = JSONObject().put("title", title).put("yearly", yearly).apply { date?.let { put("day", it.toEpochDay()) } }.toString()

    companion object {
        fun decode(text: String?): Countdown = readJson(text, Countdown()) { o ->
            Countdown(o.optString("title"), if (o.has("day")) LocalDate.ofEpochDay(o.getLong("day")) else null, o.optBoolean("yearly"))
        }
    }
}

/** Someone on the People widget. [photo] is a contacts URI, readable only with access to contacts. */
data class Person(val name: String, val number: String, val photo: String = "") {
    val initials: String
        get() = name.split(' ').filter { it.isNotBlank() }.let { words ->
            // By code point, so a name that starts with an emoji isn't cut in half.
            listOfNotNull(words.firstOrNull(), words.drop(1).lastOrNull()).joinToString("") { String(Character.toChars(it.codePointAt(0))) }.uppercase()
        }
}

object People {
    const val MAX = 4

    fun encode(people: List<Person>): String = JSONObject().put(
        "people",
        JSONArray().apply { people.forEach { put(JSONObject().put("n", it.name).put("t", it.number).put("p", it.photo)) } },
    ).toString()

    fun decode(text: String?): List<Person> = readJson(text, emptyList()) { o ->
        o.optJSONArray("people").objects().map { Person(it.optString("n"), it.optString("t"), it.optString("p")) }.filter { it.number.isNotBlank() }.take(MAX)
    }
}

/** A tally. With [daily] it starts at 0 again each day; [day] is the day [count] is from. */
data class Counter(val name: String = "", val count: Int = 0, val daily: Boolean = false, val day: Long = 0L) {
    fun on(today: LocalDate): Int = if (daily && day != today.toEpochDay()) 0 else count
    fun add(by: Int, today: LocalDate) = copy(count = (on(today) + by).coerceIn(0, MAX), day = today.toEpochDay())
    fun reset() = copy(count = 0)

    fun encode(): String = JSONObject().put("name", name).put("count", count).put("daily", daily).put("day", day).toString()

    companion object {
        private const val MAX = 99_999

        fun decode(text: String?): Counter = readJson(text, Counter()) { o ->
            Counter(o.optString("name"), o.optInt("count").coerceIn(0, MAX), o.optBoolean("daily"), o.optLong("day"))
        }
    }
}
