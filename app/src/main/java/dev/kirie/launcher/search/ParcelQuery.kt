package dev.kirie.launcher.search

import android.content.Intent
import android.net.Uri

/**
 * Spots a parcel's tracking number typed into search and offers to follow it on the carrier's page.
 * Only shapes that can't be mistaken for a phone number are taken on sight; any other number is
 * followed when it is asked for ("track 123456789012").
 */
object ParcelQuery {

    enum class Carrier(val label: String, private val page: String) {
        UPS("UPS", "https://www.ups.com/track?tracknum="),
        USPS("USPS", "https://tools.usps.com/go/TrackConfirmAction?tLabels="),
        ANY("17TRACK", "https://t.17track.net/en#nums="),
        ;

        fun url(number: String) = page + number
    }

    data class Parcel(val number: String, val carrier: Carrier)

    private val UPS = Regex("1Z[0-9A-Z]{16}")
    private val USPS = Regex("9[1-5][0-9]{18,20}")

    /** The international post's own shape: two letters, nine digits, the sender's country. */
    private val POST = Regex("[A-Z]{2}[0-9]{9}[A-Z]{2}")
    private val ASKED = Regex("""^(?:track|tracking|parcel)\s+(.+)$""", RegexOption.IGNORE_CASE)

    fun parse(query: String): Parcel? {
        val asked = ASKED.matchEntire(query.trim())?.groupValues?.get(1)
        val number = (asked ?: query).replace(" ", "").replace("-", "").uppercase()
        return when {
            UPS.matches(number) -> Parcel(number, Carrier.UPS)
            USPS.matches(number) -> Parcel(number, Carrier.USPS)
            POST.matches(number) -> Parcel(number, Carrier.ANY)
            asked != null && number.length in 8..34 && number.all { it in '0'..'9' || it in 'A'..'Z' } &&
                number.count { it.isDigit() } >= 6 -> Parcel(number, Carrier.ANY)
            else -> null
        }
    }

    fun actions(query: String): List<SearchResult.QuickAction> {
        val parcel = parse(query) ?: return emptyList()
        return listOf(
            SearchResult.QuickAction(
                "Track parcel on ${parcel.carrier.label}",
                Intent(Intent.ACTION_VIEW, Uri.parse(parcel.carrier.url(parcel.number))),
            ),
        )
    }
}
