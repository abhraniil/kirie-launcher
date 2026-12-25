package dev.kirie.launcher.ui.settings

import android.text.format.DateUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.ui.home.WeatherPlaceDialog
import dev.kirie.launcher.weather.WeatherCodec
import dev.kirie.launcher.weather.WeatherRepository
import kotlinx.coroutines.launch

/**
 * Where the weather widgets and the search bar's weather button get their forecast: a place
 * (or the phone's location), the units, and a refresh. Forecasts come from Open-Meteo.
 */
@Composable
internal fun WeatherTopic() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { WeatherRepository.init(context) }
    val state by repo.state.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }

    Section("Weather", note = "For the weather widgets and the search bar's weather button. Forecasts by Open-Meteo.", keywords = "forecast temperature") {
        val place = state.place
        ActionRow(
            "Place",
            "",
            onClick = { choosing = true },
            value = when {
                state.useLocation -> "Your location" + (place?.name?.let { " · $it" } ?: "")
                place != null -> listOf(place.name, place.detail).filter { it.isNotBlank() }.joinToString(", ")
                else -> "Choose a town or use your location"
            },
            icon = Icons.Rounded.Place,
        )
        SegmentedRow("Units", listOf(false, true), state.fahrenheit, { if (it) "°F" else "°C" }, { repo.setFahrenheit(it) })
        if (state.configured) {
            val f = state.forecast
            ActionRow(
                "Refresh now",
                when {
                    state.loading -> "Updating…"
                    state.error.isNotEmpty() -> state.error
                    f != null -> "${WeatherCodec.degrees(f.tempC, state.fahrenheit)} ${WeatherCodec.describe(f.code).lowercase()} · " +
                        DateUtils.getRelativeTimeSpanString(f.fetchedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString().lowercase()
                    else -> ""
                },
                onClick = { scope.launch { repo.refresh(context, force = true) } },
                danger = state.error.isNotEmpty() && !state.loading,
                icon = Icons.Rounded.Refresh,
            )
            ActionRow("Forget this place", "", onClick = { repo.clear() }, icon = Icons.Rounded.Close)
        }
    }
    if (choosing) WeatherPlaceDialog { choosing = false }
}
