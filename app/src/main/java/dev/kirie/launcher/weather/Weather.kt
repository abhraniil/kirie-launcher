package dev.kirie.launcher.weather

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/** A place to show the weather for, picked by name or from the phone's location. */
@Immutable
data class WeatherPlace(val name: String, val detail: String, val latitude: Double, val longitude: Double)

/** What the weather is like, grouped the way the icons draw it. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

@Immutable
data class DayForecast(val date: String, val code: Int, val highC: Double, val lowC: Double)

/** One hour: when it starts, the hour on the clock there, and the chance of rain or snow in percent. */
@Immutable
data class HourForecast(val at: Long, val hour: Int, val tempC: Double, val code: Int, val isDay: Boolean, val wet: Int)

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
    /** The day ahead, hour by hour. Empty in forecasts saved before Kirie kept hours. */
    val hours: List<HourForecast> = emptyList(),
) {
    /** The place's own clock, told from an hour that is saved both ways; null in forecasts without hours. */
    val offset: ZoneOffset?
        get() = hours.firstOrNull()?.let { h ->
            val utc = Instant.ofEpochMilli(h.at).atOffset(ZoneOffset.UTC)
            val ahead = h.hour * 60 - (utc.hour * 60 + utc.minute)
            ZoneOffset.ofTotalSeconds(((ahead + 720).mod(1440) - 720) * 60)
        }

    /** The hours after [now], soonest first. */
    fun hoursAfter(now: Long): List<HourForecast> = hours.filter { it.at > now }

    /** The days after today, also when the forecast is from yesterday. [today] is "2026-12-24". */
    fun daysAfter(today: String): List<DayForecast> = days.filter { it.date > today }
}

/** Turns Open-Meteo answers into Kirie's types, and WMO weather codes into words and icons. */
object WeatherCodec {
    /** Open-Meteo's forecast endpoint, free and keyless for non-commercial use. */
    fun forecastUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${"%.4f".format(java.util.Locale.US, latitude)}" +
            "&longitude=${"%.4f".format(java.util.Locale.US, longitude)}" +
            "&current=temperature_2m,weather_code,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
            "&hourly=temperature_2m,weather_code,is_day,precipitation_probability&forecast_hours=24" +
            "&timezone=auto&forecast_days=7"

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
        val offset = ZoneOffset.ofTotalSeconds(root.optInt("utc_offset_seconds", 0))
        val hourly = root.optJSONObject("hourly")
        val hourTimes = hourly?.optJSONArray("time")
        val temps = hourly?.optJSONArray("temperature_2m")
        val hours = if (hourly == null || hourTimes == null || temps == null) emptyList() else (0 until hourTimes.length()).mapNotNull { i ->
            if (temps.isNull(i)) return@mapNotNull null
            val time = LocalDateTime.parse(hourTimes.getString(i))
            HourForecast(
                at = time.toEpochSecond(offset) * 1000,
                hour = time.hour,
                tempC = temps.getDouble(i),
                code = hourly.optJSONArray("weather_code")?.optInt(i, 0) ?: 0,
                isDay = (hourly.optJSONArray("is_day")?.optInt(i, 1) ?: 1) == 1,
                wet = hourly.optJSONArray("precipitation_probability")?.optInt(i, 0) ?: 0,
            )
        }
        return Forecast(
            tempC = current.getDouble("temperature_2m"),
            code = current.optInt("weather_code", 0),
            isDay = current.optInt("is_day", 1) == 1,
            highC = days.firstOrNull()?.highC ?: current.getDouble("temperature_2m"),
            lowC = days.firstOrNull()?.lowC ?: current.getDouble("temperature_2m"),
            days = days,
            fetchedAt = now,
            hours = hours,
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
        .put("hours", JSONArray().apply {
            f.hours.forEach { put(JSONObject().put("at", it.at).put("h", it.hour).put("t", it.tempC).put("c", it.code).put("d", it.isDay).put("w", it.wet)) }
        })
        .toString()

    fun decodeForecast(raw: String?): Forecast? = if (raw.isNullOrBlank()) null else runCatching {
        val o = JSONObject(raw)
        val arr = o.optJSONArray("days") ?: JSONArray()
        val hours = o.optJSONArray("hours") ?: JSONArray()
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
            hours = (0 until hours.length()).map { i ->
                val h = hours.getJSONObject(i)
                HourForecast(h.getLong("at"), h.getInt("h"), h.getDouble("t"), h.getInt("c"), h.optBoolean("d", true), h.optInt("w", 0))
            },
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

    /** An hour on the clock: "15" or "3 pm". */
    fun hourLabel(hour: Int, is24: Boolean): String =
        if (is24) "%02d".format(hour) else "${(hour + 11) % 12 + 1} ${if (hour < 12) "am" else "pm"}"

    /**
     * "Rain at 15:00", when rain or snow is likely within twelve hours and it is dry now; else null.
     * The first thing people look at the weather for.
     */
    fun wetSoon(f: Forecast, now: Long, is24: Boolean): String? {
        if (isWet(f.code)) return null
        val next = f.hoursAfter(now).firstOrNull { it.at <= now + 12 * 3_600_000L && it.wet >= 50 && isWet(it.code) } ?: return null
        val time = if (is24) "${hourLabel(next.hour, true)}:00" else hourLabel(next.hour, false)
        return "${if (sky(next.code) == Sky.SNOW) "Snow" else "Rain"} at $time"
    }

    private fun isWet(code: Int) = sky(code).let { it == Sky.DRIZZLE || it == Sky.RAIN || it == Sky.SNOW || it == Sky.STORM }

    /** A whole-degree temperature with a degree sign, in °C or °F. */
    fun degrees(celsius: Double, fahrenheit: Boolean): String {
        val v = if (fahrenheit) celsius * 9 / 5 + 32 else celsius
        val n = v.roundToInt()
        return "${if (n == 0) 0 else n}°"
    }
}
