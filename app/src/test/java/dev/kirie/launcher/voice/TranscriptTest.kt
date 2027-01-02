package dev.kirie.launcher.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptTest {
    @Test fun partialWordsShowAndThenSettle() {
        val t = Transcript()
        assertTrue(t.apply("""[{"type":"partial","open":[{"text":"Open","start":0.2,"end":0.4},{"text":"wide.","start":0.4,"end":0.5}],"tail":[]}]"""))
        assertEquals("Open wide.", t.text)
        assertEquals("", t.finalText)
        t.apply("""[{"type":"partial","open":[{"text":"Open","start":0.2,"end":0.7},{"text":"WhatsApp.","start":0.7,"end":1.0}],"tail":[]}]""")
        assertEquals("Open WhatsApp.", t.text)
        t.apply("""[{"type":"eou","at":2.4,"p":0.667},{"type":"commit","words":[{"text":"Open","start":0.2,"end":0.7},{"text":"WhatsApp.","start":0.7,"end":1.1}]},{"type":"partial","open":[],"tail":[]}]""")
        assertEquals("Open WhatsApp.", t.finalText)
        assertEquals("Open WhatsApp.", t.text)
        assertEquals(0.667f, t.endOfTurn, 0.001f)
    }

    @Test fun joinedWordsAndLineBreaks() {
        val t = Transcript()
        t.apply("""[{"type":"commit","words":[{"text":"don"},{"text":"'t","join":true},{"text":"\n","join":true},{"text":"go"}]}]""")
        assertEquals("don't go", t.text)
    }

    @Test fun replaceTakesOverEverything() {
        val t = Transcript()
        t.apply("""[{"type":"commit","words":[{"text":"a"}]}]""")
        t.apply("""[{"type":"replace","words":[{"text":"b"},{"text":"c"}]}]""")
        assertEquals("b c", t.text)
    }

    @Test fun nothingOrRubbishChangesNothing() {
        val t = Transcript()
        assertFalse(t.apply(null))
        assertFalse(t.apply("[]"))
        assertFalse(t.apply("not json"))
        assertTrue(t.isEmpty)
    }
}
