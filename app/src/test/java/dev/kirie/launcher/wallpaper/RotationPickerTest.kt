package dev.kirie.launcher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class RotationPickerTest {
    private val keys = listOf("a", "b", "c")

    @Test fun inOrderWrapsRound() {
        assertEquals("a", RotationPicker.next(keys, "", shuffle = false))
        assertEquals("b", RotationPicker.next(keys, "a", shuffle = false))
        assertEquals("a", RotationPicker.next(keys, "c", shuffle = false))
        // A photo removed from the folder: start again from the first.
        assertEquals("a", RotationPicker.next(keys, "gone", shuffle = false))
    }

    @Test fun shuffleNeverRepeatsTheLastPhoto() {
        val random = Random(7)
        repeat(200) { assertNotEquals("b", RotationPicker.next(keys, "b", shuffle = true, random = random)) }
    }

    @Test fun singleAndEmpty() {
        assertEquals("a", RotationPicker.next(listOf("a"), "a", shuffle = true))
        assertNull(RotationPicker.next(emptyList(), "", shuffle = true))
    }

    @Test fun findsImagesInHtml() {
        val html = """
            <html><head><meta property="og:image" content="/img/hero.jpg"></head>
            <body><img src="https://cdn.example.com/a.png?w=2000&amp;q=80"><img src="data:image/png;base64,xx">
            <a href="https://example.com/page.html">x</a> https://example.com/b.webp</body></html>
        """.trimIndent()
        assertEquals(
            listOf("https://example.com/img/hero.jpg", "https://cdn.example.com/a.png?w=2000&q=80", "https://example.com/b.webp"),
            RotationPicker.imageLinks(html, "https://example.com/gallery/"),
        )
    }

    @Test fun findsImagesInJsonAndRss() {
        val json = """{"items":[{"url":"https:\/\/x.org\/1.jpg"},{"url":"https://x.org/2.JPEG"}]}"""
        assertEquals(listOf("https://x.org/1.jpg", "https://x.org/2.JPEG"), RotationPicker.imageLinks(json, "https://x.org/api"))
        val rss = """<rss><item><enclosure url="https://f.net/photo?id=9" type="image/jpeg"/></item></rss>"""
        assertEquals(listOf("https://f.net/photo?id=9"), RotationPicker.imageLinks(rss, "https://f.net/feed"))
    }

    @Test fun mediaWikiThumbnailsGetWallpaperSizes() {
        val html = """<img src="https://thumb.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/120px-Ani_Walls.jpg?utm_source=commons.wikimedia.org&amp;utm_campaign=gallery">
            <img src="https://thumb.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/120px-Ani_Walls.jpg?utm_source=x">"""
        val links = RotationPicker.imageLinks(html, "https://commons.wikimedia.org/wiki/Category:X")
        assertEquals(listOf("https://thumb.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/120px-Ani_Walls.jpg"), links)
        assertEquals(
            listOf(
                "https://thumb.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/1920px-Ani_Walls.jpg",
                "https://thumb.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/1280px-Ani_Walls.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/7/71/Ani_Walls.jpg",
            ),
            RotationPicker.variants(links[0]),
        )
        assertEquals(listOf("https://x.org/a.jpg"), RotationPicker.variants("https://x.org/a.jpg"))
    }

    @Test fun jsonLinksWithoutFileEnding() {
        val json = """[{"id":"0","url":"https://unsplash.com/photos/abc","download_url":"https://picsum.photos/id/0/5000/3333"},
            {"id":"1","url":"https://unsplash.com/photos/def","download_url":"https://picsum.photos/id/1/5000/3333"}]"""
        assertEquals(
            listOf("https://picsum.photos/id/0/5000/3333", "https://picsum.photos/id/1/5000/3333"),
            RotationPicker.imageLinks(json, "https://picsum.photos/v2/list"),
        )
    }

    @Test fun skipsSvgLogos() {
        val html = """
            <img src="https://upload.wikimedia.org/wikipedia/commons/thumb/4/4c/Wikisource-logo.svg/40px-Wikisource-logo.svg.png">
            <img src="/static/logo.svg">
            <img src="https://upload.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/120px-Ani_Walls.jpg">
        """
        assertEquals(
            listOf("https://upload.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/120px-Ani_Walls.jpg"),
            RotationPicker.imageLinks(html, "https://commons.wikimedia.org/wiki/Main_Page"),
        )
    }

    @Test fun oneFileAtSeveralSizesCountsOnce() {
        val html = """
            <img src="https://upload.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/500px-Ani_Walls.jpg">
            <img src="https://upload.wikimedia.org/wikipedia/commons/thumb/7/71/Ani_Walls.jpg/1280px-Ani_Walls.jpg">
        """
        assertEquals(1, RotationPicker.imageLinks(html, "https://commons.wikimedia.org/wiki/Main_Page").size)
    }

    @Test fun retriesNeverLandOnTheCurrentPhoto() {
        val keys = listOf("a", "b", "c")
        // In order from the current photo "b": c, then a, never b again.
        assertEquals("c", RotationPicker.nextUntried(keys, "b", "b", emptySet(), shuffle = false))
        assertEquals("a", RotationPicker.nextUntried(keys, "b", "c", setOf("c"), shuffle = false))
        assertEquals(null, RotationPicker.nextUntried(keys, "b", "a", setOf("c", "a"), shuffle = false))
        repeat(20) { seed ->
            val pick = RotationPicker.nextUntried(keys, "b", "c", setOf("c"), shuffle = true, random = Random(seed))
            assertEquals("a", pick)
        }
        // A single photo is still used.
        assertEquals("a", RotationPicker.nextUntried(listOf("a"), "a", "a", emptySet(), shuffle = true))
    }

    @Test fun webLinkCheck() {
        org.junit.Assert.assertTrue(RotationPicker.isWebLink("https://picsum.photos/1080/2400"))
        org.junit.Assert.assertFalse(RotationPicker.isWebLink("https:/https://commons.wikimedia.org/wiki/X"))
        org.junit.Assert.assertFalse(RotationPicker.isWebLink("ftp://x.org/a.jpg"))
        org.junit.Assert.assertFalse(RotationPicker.isWebLink("https://localhost/a.jpg"))
    }
}
