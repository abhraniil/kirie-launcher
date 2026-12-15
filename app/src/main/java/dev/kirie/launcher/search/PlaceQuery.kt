package dev.kirie.launcher.search

import android.content.Intent
import android.net.Uri

/**
 * Understands map-style searches typed into the drawer, the way Pixel and
 * Spotlight do: "directions to the airport", "navigate home", "map Kyoto",
 * "coffee near me". Each becomes a quick action that hands off to whatever
 * maps app the phone has (a `geo:` link), or Google Maps' public URL for
 * directions, which opens the Maps app or the browser.
 */
object PlaceQuery {

    enum class Kind { DIRECTIONS, MAP }

    data class Place(val kind: Kind, val place: String)

    private val DIRECTION_PREFIXES = listOf("directions to ", "direction to ", "navigate to ", "route to ", "take me to ", "navigate ")
    private val MAP_PREFIXES = listOf("maps ", "map of ", "map ", "where is ", "where's ")
    private val NEAR_ME = Regex("""^(.+?)\s+(near me|nearby|near by|around me)$""", RegexOption.IGNORE_CASE)

    /** The place a query asks for, or null when it isn't a map search. Pure, so it is unit-tested. */
    fun parse(query: String): Place? {
        val q = query.trim().replace(Regex("""\s+"""), " ")
        if (q.length < 5) return null
        val lower = q.lowercase()
        DIRECTION_PREFIXES.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            return q.substring(prefix.length).trim().takeIf { it.length >= 2 }?.let { Place(Kind.DIRECTIONS, it) }
        }
        MAP_PREFIXES.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            return q.substring(prefix.length).trim().trimEnd('?').takeIf { it.length >= 2 }?.let { Place(Kind.MAP, it) }
        }
        NEAR_ME.matchEntire(q)?.let { m ->
            return Place(Kind.MAP, m.groupValues[1].trim())
        }
        return null
    }

    fun actions(query: String): List<SearchResult.QuickAction> {
        val place = parse(query) ?: return emptyList()
        val encoded = Uri.encode(place.place)
        val onMap = SearchResult.QuickAction(
            "Show ${place.place} on the map",
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")),
        )
        return when (place.kind) {
            Kind.DIRECTIONS -> listOf(
                SearchResult.QuickAction(
                    "Directions to ${place.place}",
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$encoded")),
                ),
                onMap,
            )
            Kind.MAP -> listOf(onMap)
        }
    }
}
