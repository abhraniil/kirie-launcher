package dev.kirie.launcher.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceContextTest {
    @Test fun onlyAsManyWordsAsTinyasrKeepsTheFirstOnesWinning() {
        val names = (1..40).map { "Appname$it" }
        assertEquals(names.take(32).joinToString(", "), VoiceEngine.context(names))
    }

    @Test fun namesAreSplitIntoWordsWorthExpecting() {
        assertEquals(
            "Google, Pay, Maps, व्हाट्सएप",
            VoiceEngine.context(listOf("Google Pay", "Google Maps", "X", "व्हाट्सएप")),
        )
    }
}
