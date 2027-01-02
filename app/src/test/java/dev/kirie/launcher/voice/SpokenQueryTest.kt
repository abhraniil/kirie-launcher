package dev.kirie.launcher.voice

import dev.kirie.launcher.search.ClockQuery
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenQueryTest {
    private fun read(s: String) = SpokenQueries.read(s)

    @Test fun sentenceMarksComeOff() {
        assertEquals("Weather in Pune", read("Weather in Pune.").text)
        assertEquals("Spotify", read("  Spotify?  ").text)
        assertEquals("Call Ananya", read("Call Ananya...").text)
        assertEquals("मौसम", read("मौसम।").text)
    }

    @Test fun openAsksForAnApp() {
        assertEquals("WhatsApp", read("Open WhatsApp.").openApp)
        assertEquals("Google Pay", read("please launch the Google Pay app").openApp)
        assertEquals("Open WhatsApp", read("Open WhatsApp.").text)
        assertNull(read("WhatsApp").openApp)
        assertNull(read("open").openApp)
    }

    @Test fun hindiOpenAsksForAnApp() {
        assertEquals("व्हाट्सएप", read("व्हाट्सएप खोलो").openApp)
        assertEquals("यूट्यूब", read("यूट्यूब ओपन करो।").openApp)
        assertEquals("स्पॉटिफ़ाई", read("ओपन स्पॉटिफ़ाई").openApp)
    }

    @Test fun spokenSumsBecomeSums() {
        assertEquals("12 × 7", read("What is 12 times 7?").text)
        assertEquals("12 × 7", read("what is twelve times seven").text)
        assertEquals("250 + 30", read("two hundred fifty plus thirty").text)
        assertEquals("15% of 80", read("fifteen percent of eighty").text)
        assertEquals("9 × 6", read("nine into six").text)
        assertEquals("100 ÷ 4", read("one hundred divided by four").text)
    }

    @Test fun timersAndAlarmsGetDigits() {
        assertEquals("Set a timer for 5 minutes", read("Set a timer for five minutes.").text)
        assertEquals("wake me at 6:30 am", read("wake me at 6:30 a.m.").text)
        assertEquals("alarm 7 pm", read("alarm seven p.m.").text)
    }

    @Test fun conversionsGetDigits() {
        assertEquals("10 kilometers in miles", read("Ten kilometers in miles.").text)
        assertEquals("25 kg to pounds", read("twenty-five kg to pounds").text)
    }

    @Test fun namesKeepTheirWords() {
        assertEquals("One Drive", read("One Drive").text)
        assertEquals("Four Pics One Word", read("Four Pics One Word.").text)
    }

    @Test fun numberWords() {
        assertEquals("21", NumberWords.toDigits("twenty one"))
        assertEquals("105", NumberWords.toDigits("one hundred and five"))
        assertEquals("2300", NumberWords.toDigits("two thousand three hundred"))
        assertEquals("1 2 3", NumberWords.toDigits("one two three"))
        assertEquals("20 20", NumberWords.toDigits("twenty twenty"))
        assertEquals("7?", NumberWords.toDigits("seven?"))
        assertEquals("rock and roll", NumberWords.toDigits("rock and roll"))
    }

    @Test fun alarmTimesSaidApartAreRead() {
        assertEquals("set an alarm for 7:30", read("set an alarm for seven thirty").text)
        assertEquals("wake me at 6:15 am", read("wake me at six fifteen a.m.").text)
        assertEquals("alarm 7:05", read("alarm seven oh five").text)
        assertEquals("alarm at 7", read("alarm at seven o'clock").text)
        assertEquals(7, ClockQuery.alarm(read("Set an alarm for seven forty five.").text)?.hour)
    }

    @Test fun decimalsBecomeDecimals() {
        assertEquals("2.5 × 4", SpokenQueries.forSearch("two point five times four", Locale.US))
        assertEquals("3.14 + 1", SpokenQueries.forSearch("three point one four plus one", Locale.US))
        assertEquals("2,5 kg to pounds", SpokenQueries.forSearch("two point five kg to pounds", Locale.GERMANY))
    }
}
