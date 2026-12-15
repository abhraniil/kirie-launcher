package dev.kirie.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class WikipediaTest {
    @Test
    fun parsesTitleSearch() {
        val json = """{"pages":[
            {"id":1,"key":"Kolkata","title":"Kolkata","excerpt":"Kolkata","description":"Capital of West Bengal, India","thumbnail":{"url":"//upload.wikimedia.org/x.jpg"}},
            {"id":2,"key":"Kolkata_Knight_Riders","title":"Kolkata Knight Riders","excerpt":"x","description":null,"thumbnail":null}
        ]}"""
        val r = Wikipedia.parse(json, "en")
        assertEquals(2, r.size)
        assertEquals("Capital of West Bengal, India", r[0].description)
        assertEquals("", r[1].description)
        assertEquals("Kolkata_Knight_Riders", r[1].key)
        assertTrue(Wikipedia.parse("""{"pages":[]}""", "en").isEmpty())
        assertTrue(Wikipedia.parse("""{}""", "en").isEmpty())
    }

    @Test
    fun languageCodes() {
        assertEquals("de", Wikipedia.language(Locale.GERMANY))
        assertEquals("he", Wikipedia.language(Locale("iw")))
        assertEquals("en", Wikipedia.language(Locale.ROOT))
    }

    @Test
    fun searchUrlEncodes() {
        assertEquals("https://en.wikipedia.org/w/rest.php/v1/search/title?limit=3&q=new+york", Wikipedia.searchUrl(" new york ", "en", 3))
    }
}
