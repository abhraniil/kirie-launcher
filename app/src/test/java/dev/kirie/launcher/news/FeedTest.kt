package dev.kirie.launcher.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedTest {
    private fun parse(xml: String) = Feed.parse(xml.toByteArray())

    @Test fun rss() {
        val items = parse(
            """<?xml version="1.0"?><rss version="2.0"><channel><title>Daily</title>
            <item><title>One</title><link>https://a.example/1</link><pubDate>Thu, 31 Dec 2026 10:00:00 GMT</pubDate></item>
            <item><title></title><link>https://a.example/2</link></item></channel></rss>""",
        )
        assertEquals(listOf("One"), items.map { it.title })
        assertEquals("Daily", items.single().source)
        assertTrue(items.single().at > 0)
    }

    @Test fun atom() {
        val items = parse(
            """<feed xmlns="http://www.w3.org/2005/Atom"><title>Blog</title>
            <entry><title>Two</title><link rel="self" href="https://b.example/self"/><link rel="alternate" href="https://b.example/2"/>
            <updated>2026-12-31T10:00:00Z</updated></entry></feed>""",
        )
        assertEquals("https://b.example/2", items.single().link)
    }

    @Test fun documentTypesAndRubbishGiveNothing() {
        assertEquals(emptyList<Headline>(), parse("""<!DOCTYPE x [<!ENTITY a "aaaa">]><rss><channel><item><title>&a;</title></item></channel></rss>"""))
        assertEquals(emptyList<Headline>(), parse("<html><body>not a feed"))
    }

    @Test fun addressesAreAlwaysHttps() {
        assertEquals("https://example.com/feed", Feed.address(" example.com/feed "))
        assertEquals("https://example.com/feed", Feed.address("http://example.com/feed"))
        assertNull(Feed.address("news"))
        assertNull(Feed.address("two words.com"))
    }

    @Test fun aDocumentTypeCantHideInUtf16OrBehindALongComment() {
        val doctype = """<!DOCTYPE x [<!ENTITY a "aaaa">]><rss><channel><item><title>&a;</title><link>https://a.example/1</link></item></channel></rss>"""
        assertTrue(Feed.hasDocumentType(("\uFEFF" + doctype).toByteArray(Charsets.UTF_16LE)))
        assertTrue(Feed.hasDocumentType(doctype.toByteArray(Charsets.UTF_16BE)))
        assertTrue(Feed.hasDocumentType(("<!--" + "x".repeat(5000) + "-->" + doctype).toByteArray()))
        assertEquals(emptyList<Headline>(), Feed.parse(("\uFEFF" + doctype).toByteArray(Charsets.UTF_16LE)))
    }
}
