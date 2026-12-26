package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetStoreTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test fun doneThingsGoLastAndKeepTheirPlaceInTheList() {
        val list = TodoList().add(" Milk ").add("").add("Bread").add("Eggs").toggle(0)
        assertEquals(listOf("Bread", "Eggs", "Milk"), list.ordered.map { it.value.text })
        assertEquals(0, list.ordered.last().index)
        assertEquals(2, list.left)
        assertEquals(list, TodoList.decode(list.encode()))
        assertEquals(listOf("Bread", "Eggs"), list.withoutDone().items.map { it.text })
    }

    @Test fun brokenDataIsAnEmptyWidget() {
        assertEquals(TodoList(), TodoList.decode("not json"))
        assertEquals(Habit(), Habit.decode(null))
        assertEquals(Countdown(), Countdown.decode("{\"day\":\"x\"}"))
        assertEquals(emptyList<Person>(), People.decode("[]"))
    }

    @Test fun aStreakLastsUntilADayIsMissed() {
        val base = Habit("Read").toggle(today.minusDays(4)).toggle(today.minusDays(2)).toggle(today.minusDays(1))
        // Today isn't over yet.
        assertEquals(2, base.streak(today))
        assertEquals(3, base.toggle(today).streak(today))
        assertEquals(0, base.streak(today.plusDays(1)))
        assertFalse(base.toggle(today).toggle(today).isDone(today))
        assertEquals(base, Habit.decode(base.encode()))
    }

    @Test fun countsToTheNextBirthday() {
        val birthday = Countdown("Ana", LocalDate.of(1990, 1, 2), yearly = true)
        assertEquals(LocalDate.of(2027, 1, 2), birthday.target(today))
        assertEquals(7L, birthday.daysLeft(today))
        assertEquals(0L, birthday.daysLeft(LocalDate.of(2027, 1, 2)))
        assertEquals(LocalDate.of(2027, 2, 28), Countdown("Leap", LocalDate.of(2024, 2, 29), true).target(today))
        assertEquals(-1L, Countdown("Christmas", LocalDate.of(2026, 12, 25)).daysLeft(today))
        assertNull(Countdown("Someday").daysLeft(today))
        assertEquals(birthday, Countdown.decode(birthday.encode()))
    }

    @Test fun peopleKeepTheirNumbers() {
        val people = listOf(Person("Ana Maria Silva", "+351 1", "content://x"), Person("Bo", "2"))
        assertEquals(people, People.decode(People.encode(people)))
        assertEquals(listOf("AS", "B"), people.map { it.initials })
        assertEquals("😀", Person("😀", "3").initials)
    }

    @Test fun toneFolderSwipeAndWidgetDataSurviveABackup() {
        val home = Slot.Home(0, 0, 0)
        val todo = HomeItem.Builtin(KirieWidget.TODO, home, 2, 2, "t", WidgetTone.BLACK)
        val layout = HomeLayout(listOf(todo, HomeItem.Folder("Work", listOf("a", "b"), Slot.Dock(0), "f", swipeOpens = true)))
        val back = Backup.parse(Backup.build(org.json.JSONObject(), layout, emptyMap(), widgets = mapOf("t" to "x")).toString())!!
        assertEquals(layout.items, back.layout.items)
        assertEquals(mapOf("t" to "x"), back.widgets)
    }

    @Test fun recoloursAWidgetInsideAStack() {
        val home = Slot.Home(0, 0, 0)
        val stack = HomeItem.Stack(listOf(HomeItem.Builtin(KirieWidget.TODO, home, 2, 2, "t"), HomeItem.Builtin(KirieWidget.NOTE, home, 2, 2, "n")), home, 2, 2)
        val changed = HomeLayout(listOf(stack)).mapBuiltin("n") { it.copy(tone = WidgetTone.WHITE) }.items.single() as HomeItem.Stack
        assertEquals(listOf(WidgetTone.AUTO, WidgetTone.WHITE), changed.widgets.map { (it as HomeItem.Builtin).tone })
        assertTrue(KirieWidget.NOTE.takesTone)
        assertFalse(KirieWidget.PHOTO.takesTone)
    }

    @Test
    fun `a daily counter starts at 0 again the next day`() {
        val monday = LocalDate.of(2026, 12, 28)
        val counter = Counter("Water", daily = true).add(1, monday).add(1, monday)
        assertEquals(2, counter.on(monday))
        assertEquals(0, counter.on(monday.plusDays(1)))
        assertEquals(1, counter.add(1, monday.plusDays(1)).on(monday.plusDays(1)))
        assertEquals(counter, Counter.decode(counter.encode()))
    }

    @Test
    fun `an ordinary counter goes on, and never under 0`() {
        val day = LocalDate.of(2026, 12, 28)
        assertEquals(1, Counter().add(1, day).on(day.plusDays(9)))
        assertEquals(0, Counter().add(-1, day).on(day))
    }
}
