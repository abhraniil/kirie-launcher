package dev.kirie.launcher.search

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Apps that can carry on with a search, offered as chips under the drawer's results. */
enum class SearchElsewhere(val label: String) {
    STORE("App store"),
    MAPS("Maps"),
    YOUTUBE("YouTube");

    /** Hands [query] to the app, or to its website when the app isn't installed. */
    fun intent(context: Context, query: String): Intent = when (this) {
        STORE -> AppStore.find(context, query).intent
        MAPS -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query)))
        YOUTUBE -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
    }

    companion object {
        /**
         * The places worth offering for [query]: not the store when it already has a row of its
         * own ([storeRow]), nor Maps when [PlaceQuery] already offers the place.
         */
        fun offers(query: String, storeRow: Boolean): List<SearchElsewhere> {
            if (query.trim().length < 2) return emptyList()
            return entries.filterNot { (it == STORE && storeRow) || (it == MAPS && PlaceQuery.parse(query) != null) }
        }
    }
}
