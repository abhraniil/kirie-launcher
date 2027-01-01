package dev.kirie.launcher.weather

import dev.kirie.launcher.data.SunTimes
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs
import org.json.JSONObject

internal object CitySearch {
    fun url(query: String): String =
        "https://api.cityapi.org/v1/cities?limit=8&search=" + URLEncoder.encode(query.trim(), "UTF-8")

    /** GeoNames coordinates and time zones, served by CityAPI under CC BY 4.0. */
    fun parse(json: String, locale: Locale): List<WeatherPlace> {
        val data = JSONObject(json).getJSONArray("data")
        return (0 until data.length()).mapNotNull { index ->
            val city = data.getJSONObject(index)
            val name = city.optString("name")
            val lat = city.optDouble("latitude")
            val lon = city.optDouble("longitude")
            if (name.isBlank() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
            val country = city.optString("country_code")
            val detail = if (country.length == 2 && country.all { it in 'A'..'Z' }) {
                Locale.Builder().setRegion(country).build().getDisplayCountry(locale)
            } else ""
            val zone = city.optString("timezone_id").ifBlank { city.optString("timezone") }
            val zoneId = runCatching { ZoneId.of(zone).id }.getOrNull()
            WeatherPlace(name, detail, lat, lon, zoneId)
        }
    }
}

internal object MetForecast {
    /** Round to about 1 km for privacy and to reuse requests for nearby GPS fixes. */
    fun url(place: WeatherPlace): String = String.format(
        Locale.ROOT,
        "https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=%.2f&lon=%.2f",
        place.latitude,
        place.longitude,
    )

    private data class Point(
        val time: ZonedDateTime,
        val temp: Double,
        val symbol: String,
        val wet: Int?,
        val high: Double,
        val low: Double,
    ) {
        val date get() = time.toLocalDate()
        val at get() = time.toInstant().toEpochMilli()
    }

    fun parse(json: String, now: Long, place: WeatherPlace, zone: ZoneId): Forecast {
        val rows = JSONObject(json).getJSONObject("properties").getJSONArray("timeseries")
        val points = (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            val time = Instant.parse(row.getString("time")).atZone(zone)
            val data = row.getJSONObject("data")
            val temp = data.getJSONObject("instant").getJSONObject("details").optDouble("air_temperature")
            if (!temp.isFinite()) return@mapNotNull null
            val sixHours = data.optJSONObject("next_6_hours")
            val period = data.optJSONObject("next_1_hours") ?: sixHours ?: data.optJSONObject("next_12_hours")
            val details = period?.optJSONObject("details")
            val extrema = sixHours?.optJSONObject("details")
                ?.takeIf { time.plusHours(6).minusNanos(1).toLocalDate() == time.toLocalDate() }
            Point(
                time = time,
                temp = temp,
                symbol = period?.optJSONObject("summary")?.optString("symbol_code").orEmpty(),
                wet = details?.optInt("probability_of_precipitation", -1)?.takeIf { it in 0..100 },
                high = maxOf(temp, extrema?.optDouble("air_temperature_max", temp) ?: temp),
                low = minOf(temp, extrema?.optDouble("air_temperature_min", temp) ?: temp),
            )
        }
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val current = points.lastOrNull { it.at <= now } ?: points.first()
        val days = points.filter { it.date >= today }.groupBy { it.date }.entries.take(7).map { (date, hours) ->
            val midday = hours.minBy { abs(it.time.hour - 12) }
            DayForecast(date.toString(), code(midday.symbol), hours.maxOf { it.high }, hours.minOf { it.low })
        }
        val sun = SunTimes.on(today, place.latitude, place.longitude)
        val hours = points.filter { it.at in current.at..(now + 24 * 3_600_000L) }.map { point ->
            val light = if (point.date == today) sun else SunTimes.on(point.date, place.latitude, place.longitude)
            HourForecast(point.at, point.time.hour, point.temp, code(point.symbol), light.progress(point.at) != null, point.wet)
        }
        return Forecast(
            current.temp, code(current.symbol), sun.progress(now) != null,
            maxOf(current.temp, days.firstOrNull()?.highC ?: current.temp),
            minOf(current.temp, days.firstOrNull()?.lowC ?: current.temp),
            days, now, hours, zone.id,
        )
    }

    /** Keep the same condition values used by Kirie's widgets and saved forecasts. */
    private fun code(symbol: String): Int = when {
        "thunder" in symbol -> 95
        "sleet" in symbol -> 68
        "heavysnow" in symbol -> 75
        "lightsnow" in symbol -> 71
        "snowshowers" in symbol -> 85
        "snow" in symbol -> 73
        "heavyrainshowers" in symbol -> 82
        "rainshowers" in symbol -> 80
        "heavyrain" in symbol -> 65
        "lightrain" in symbol -> 61
        "rain" in symbol -> 63
        symbol.startsWith("clearsky") -> 0
        symbol.startsWith("fair") -> 1
        symbol.startsWith("partlycloudy") -> 2
        symbol == "cloudy" -> 3
        symbol == "fog" -> 45
        else -> -1
    }
}
