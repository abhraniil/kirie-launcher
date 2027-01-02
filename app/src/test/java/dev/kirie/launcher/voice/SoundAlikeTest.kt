package dev.kirie.launcher.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SoundAlikeTest {
    private val apps = listOf(
        "WhatsApp", "Spotify", "Zomato", "Swiggy", "PhonePe", "Google Pay", "YouTube", "Instagram",
        "Telegram", "Maps", "Meesho", "Hotstar", "Settings", "Camera", "Calculator", "Google",
    )

    private fun match(said: String) = SoundAlike.bestMatch(said, apps) { it }

    @Test fun theNameAsWrittenWins() {
        assertEquals("Maps", match("maps"))
        assertEquals("Google Pay", match("Google pay"))
        assertEquals("Google", match("google"))
    }

    @Test fun namesHeardTheWayTheySound() {
        assertEquals("WhatsApp", match("What's app"))
        assertEquals("Spotify", match("Spotifai"))
        assertEquals("PhonePe", match("fone pay"))
        assertEquals("Swiggy", match("swigi"))
        assertEquals("YouTube", match("you tube"))
        // What the recognizer wrote for "open Meesho" in a test recording.
        assertEquals("Meesho", match("me show"))
    }

    @Test fun hindiNamesFindTheApp() {
        assertEquals("WhatsApp", match("व्हाट्सएप"))
        assertEquals("YouTube", match("यूट्यूब"))
        assertEquals("Zomato", match("ज़ोमैटो"))
        assertEquals("Swiggy", match("स्विगी"))
        assertEquals("PhonePe", match("फ़ोनपे"))
        assertEquals("Instagram", match("इंस्टाग्राम"))
        assertEquals("Hotstar", match("हॉटस्टार"))
        assertEquals("Spotify", match("स्पॉटिफ़ाई"))
    }

    @Test fun nothingCloseOpensNothing() {
        assertNull(match("banking"))
        assertNull(match("xyz"))
        assertNull(match(""))
    }

    @Test fun twoAppsThatSoundTheSameOpenNeither() {
        assertNull(SoundAlike.bestMatch("notes", listOf("Nots", "Nets")) { it })
    }

    @Test fun theStartOfALongerName() {
        assertEquals("Spotify Music", SoundAlike.bestMatch("Spotify", listOf("Spotify Music", "Settings")) { it })
    }

    @Test fun romanising() {
        assertEquals("vhatsep", SoundAlike.romanise("व्हाट्सएप"))
        assertEquals("kamal", SoundAlike.romanise("कमल"))
        assertEquals("123", SoundAlike.romanise("१२३"))
        assertEquals("Maps", SoundAlike.romanise("Maps"))
    }

    @Test fun keys() {
        assertEquals("vtsp", SoundAlike.key("whatsapp"))
        assertEquals("fnp", SoundAlike.key("phonepe"))
        assertEquals("vtsp", SoundAlike.key(SoundAlike.plain(SoundAlike.romanise("व्हाट्सएप"))))
    }
}
