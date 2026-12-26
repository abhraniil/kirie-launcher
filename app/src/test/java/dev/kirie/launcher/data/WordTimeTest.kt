package dev.kirie.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WordTimeTest {
    @Test fun saysTheTimeAsPeopleDo() {
        fun say(h: Int, m: Int) = WordTime.say(h, m).let { (a, b) -> "$a $b".trim() }
        assertEquals("ten o’clock", say(10, 2))
        assertEquals("five past ten", say(10, 3))
        assertEquals("quarter past three", say(15, 15))
        assertEquals("twenty-five past ten", say(22, 27))
        assertEquals("half past twelve", say(0, 30))
        assertEquals("twenty-five to one", say(12, 33))
        assertEquals("five to twelve", say(23, 57))
        assertEquals("twelve o’clock", say(23, 58))
    }
}
