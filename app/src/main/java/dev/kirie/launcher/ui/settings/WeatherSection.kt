package dev.kirie.launcher.ui.settings

import android.text.format.DateUtils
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
internal fun WeatherSection(numeral: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { WeatherRepository.init(context) }
    val state by repo.state.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }

    Section(
        numeral,
        "Weather",
        note = "Add the Weather or Forecast widget, or turn on the weather button in the home search bar. Forecasts by Open-Meteo, fetched at most twice an hour while you're on the home screen.",
        icon = GlyphWeather,
    ) {
        ActionRow(
            "Place",
            when {
                state.useLocation -> "Following your location" + (state.place?.name?.let { " · $it" } ?: "")
                state.place != null -> listOf(state.place!!.name, state.place!!.detail).filter { it.isNotBlank() }.joinToString(", ")
                else -> "Choose a town, or use your location"
            },
            onClick = { choosing = true },
            value = if (state.configured) "Change" else "Choose",
            icon = GlyphPlace,
        )
        SegmentedRow("Units", listOf(false, true), state.fahrenheit, { if (it) "°F" else "°C" }, { repo.setFahrenheit(it) })
        if (state.configured) {
            val f = state.forecast
            ActionRow(
                "Refresh now",
                when {
                    state.loading -> "Updating…"
                    state.error.isNotEmpty() -> state.error
                    f != null -> "${WeatherCodec.degrees(f.tempC, state.fahrenheit)} ${WeatherCodec.describe(f.code).lowercase()} · updated " +
                        DateUtils.getRelativeTimeSpanString(f.fetchedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString().lowercase()
                    else -> ""
                },
                onClick = { scope.launch { repo.refresh(context, force = true) } },
                danger = state.error.isNotEmpty() && !state.loading,
                icon = GlyphReset,
            )
            ActionRow("Forget place", "", onClick = { repo.clear() }, icon = GlyphHidden)
        }
    }
    if (choosing) WeatherPlaceDialog { choosing = false }
}
