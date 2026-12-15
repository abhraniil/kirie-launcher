package dev.kirie.launcher.weather

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** A place to show the weather for, picked by name or from the phone's location. */
@Immutable
data class WeatherPlace(val name: String, val detail: String, val latitude: Double, val longitude: Double)

/** What the weather is like, grouped the way the icons draw it. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

@Immutable
data class DayForecast(val date: String, val code: Int, val highC: Double, val lowC: Double)

/** The latest forecast. Temperatures are kept in °C and converted when shown. */
@Immutable
data class Forecast(
    val tempC: Double,
    val code: Int,
    val isDay: Boolean,
    val highC: Double,
    val lowC: Double,
    val days: List<DayForecast>,
    val fetchedAt: Long,
)

/** Turns Open-Meteo answers into Kirie's types, and WMO weather codes into words and icons. */
object WeatherCodec {
    /** Open-Meteo's forecast endpoint, free and keyless for non-commercial use. */
    fun forecastUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${"%.4f".format(java.util.Locale.US, latitude)}" +
            "&longitude=${"%.4f".format(java.util.Locale.US, longitude)}" +
            "&current=temperature_2m,weather_code,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=5"

    fun searchUrl(query: String, language: String): String =
        "https://geocoding-api.open-meteo.com/v1/search?count=8&format=json" +
            "&language=" + java.net.URLEncoder.encode(language, "UTF-8") +
            "&name=" + java.net.URLEncoder.encode(query.trim(), "UTF-8")

    fun parseForecast(json: String, now: Long): Forecast {
        val root = JSONObject(json)
        val current = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val codes = daily.getJSONArray("weather_code")
        val highs = daily.getJSONArray("temperature_2m_max")
        val lows = daily.getJSONArray("temperature_2m_min")
        val days = (0 until times.length()).mapNotNull { i ->
            if (highs.isNull(i) || lows.isNull(i)) null
            else DayForecast(times.getString(i), codes.optInt(i, 0), highs.getDouble(i), lows.getDouble(i))
        }
        return Forecast(
            tempC = current.getDouble("temperature_2m"),
            code = current.optInt("weather_code", 0),
            isDay = current.optInt("is_day", 1) == 1,
            highC = days.firstOrNull()?.highC ?: current.getDouble("temperature_2m"),
            lowC = days.firstOrNull()?.lowC ?: current.getDouble("temperature_2m"),
            days = days,
            fetchedAt = now,
        )
    }

    fun parsePlaces(json: String): List<WeatherPlace> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { i ->
            val o = results.getJSONObject(i)
            val detail = listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", ")
            WeatherPlace(o.getString("name"), detail, o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }

    fun encodeForecast(f: Forecast): String = JSONObject()
        .put("t", f.tempC).put("c", f.code).put("d", f.isDay).put("hi", f.highC).put("lo", f.lowC).put("at", f.fetchedAt)
        .put("days", JSONArray().apply { f.days.forEach { put(JSONObject().put("date", it.date).put("c", it.code).put("hi", it.highC).put("lo", it.lowC)) } })
        .toString()

    fun decodeForecast(raw: String?): Forecast? = if (raw.isNullOrBlank()) null else runCatching {
        val o = JSONObject(raw)
        val arr = o.optJSONArray("days") ?: JSONArray()
        Forecast(
            tempC = o.getDouble("t"),
            code = o.getInt("c"),
            isDay = o.optBoolean("d", true),
            highC = o.getDouble("hi"),
            lowC = o.getDouble("lo"),
            days = (0 until arr.length()).map { i ->
                val d = arr.getJSONObject(i)
                DayForecast(d.getString("date"), d.getInt("c"), d.getDouble("hi"), d.getDouble("lo"))
            },
            fetchedAt = o.getLong("at"),
        )
    }.getOrNull()

    /** WMO weather interpretation codes, as Open-Meteo documents them. */
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.CLEAR
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        51, 53, 55, 56, 57 -> Sky.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> Sky.RAIN
        71, 73, 75, 77, 85, 86 -> Sky.SNOW
        95, 96, 99, 97 -> Sky.STORM
        else -> Sky.CLOUDY
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71 -> "Light snow"
        73 -> "Snow"
        75 -> "Heavy snow"
        77 -> "Snow grains"
        80, 81 -> "Showers"
        82 -> "Heavy showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 97, 99 -> "Storm & hail"
        else -> "—"
    }

    /** A whole-degree temperature with a degree sign, in °C or °F. */
    fun degrees(celsius: Double, fahrenheit: Boolean): String {
        val v = if (fahrenheit) celsius * 9 / 5 + 32 else celsius
        val n = v.roundToInt()
        return "${if (n == 0) 0 else n}°"
    }
}
