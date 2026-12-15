package dev.kirie.launcher.search

import dev.kirie.launcher.search.PlaceQuery.Kind
import dev.kirie.launcher.search.PlaceQuery.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceQueryTest {
    @Test fun directions() {
        assertEquals(Place(Kind.DIRECTIONS, "Kyoto Station"), PlaceQuery.parse("Directions to Kyoto Station"))
        assertEquals(Place(Kind.DIRECTIONS, "work"), PlaceQuery.parse("navigate to  work"))
        assertEquals(Place(Kind.DIRECTIONS, "home"), PlaceQuery.parse("navigate home"))
    }

    @Test fun maps() {
        assertEquals(Place(Kind.MAP, "Osaka"), PlaceQuery.parse("map Osaka"))
        assertEquals(Place(Kind.MAP, "the nearest pharmacy"), PlaceQuery.parse("where is the nearest pharmacy?"))
        assertEquals(Place(Kind.MAP, "coffee"), PlaceQuery.parse("coffee near me"))
    }

    @Test fun ordinaryQueriesAreIgnored() {
        assertNull(PlaceQuery.parse("maps"))
        assertNull(PlaceQuery.parse("map "))
        assertNull(PlaceQuery.parse("navigation"))
        assertNull(PlaceQuery.parse("chrome"))
        assertNull(PlaceQuery.parse("near me"))
    }
}
