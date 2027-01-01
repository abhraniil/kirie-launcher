package dev.kirie.launcher.weather

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/** A place to show the weather for, picked by name or from the phone's location. */
@Immutable
data class WeatherPlace(
    val name: String,
    val detail: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String? = null,
)

/** What the weather is like, grouped the way the icons draw it. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

@Immutable
data class DayForecast(val date: String, val code: Int, val highC: Double, val lowC: Double)

/** One hour: when it starts, the hour on the clock there, and the chance of rain or snow in percent. */
@Immutable
data class HourForecast(val at: Long, val hour: Int, val tempC: Double, val code: Int, val isDay: Boolean, val wet: Int?)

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
    val zoneId: String? = null,
) {
    val zone: ZoneId?
        get() = zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }

    /** Older forecasts only saved local clock hours; keep their time offsets readable. */
    val offset: ZoneOffset?
        get() = (zone?.rules?.getOffset(Instant.ofEpochMilli(fetchedAt))) ?: hours.firstOrNull()?.let { h ->
            val utc = Instant.ofEpochMilli(h.at).atOffset(ZoneOffset.UTC)
            val ahead = h.hour * 60 - (utc.hour * 60 + utc.minute)
            ZoneOffset.ofTotalSeconds(((ahead + 720).mod(1440) - 720) * 60)
        }

    /** The hours after [now], soonest first. */
    fun hoursAfter(now: Long): List<HourForecast> = hours.filter { it.at > now }

    /** The days after today, also when the forecast is from yesterday. [today] is "2026-12-24". */
    fun daysAfter(today: String): List<DayForecast> = days.filter { it.date > today }
}

/** Kirie's saved forecast format and presentation helpers. */
object WeatherCodec {
    fun encodeForecast(f: Forecast): String = JSONObject()
        .put("t", f.tempC).put("c", f.code).put("d", f.isDay).put("hi", f.highC).put("lo", f.lowC).put("at", f.fetchedAt)
        .put("days", JSONArray().apply { f.days.forEach { put(JSONObject().put("date", it.date).put("c", it.code).put("hi", it.highC).put("lo", it.lowC)) } })
        .put("zone", f.zoneId)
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
            zoneId = o.optString("zone").ifBlank { null },
            hours = (0 until hours.length()).map { i ->
                val h = hours.getJSONObject(i)
                HourForecast(h.getLong("at"), h.getInt("h"), h.getDouble("t"), h.getInt("c"), h.optBoolean("d", true), h.optInt("w", -1).takeIf { it in 0..100 })
            },
        )
    }.getOrNull()

    /** Condition codes used by the weather widgets and persisted forecasts. */
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.CLEAR
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        51, 53, 55, 56, 57 -> Sky.DRIZZLE
        61, 63, 65, 66, 67, 68, 80, 81, 82 -> Sky.RAIN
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
        68 -> "Sleet"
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
        val next = f.hoursAfter(now).firstOrNull { it.at <= now + 12 * 3_600_000L && (it.wet == null || it.wet >= 50) && isWet(it.code) } ?: return null
        val minute = f.zone?.let { Instant.ofEpochMilli(next.at).atZone(it).minute } ?: 0
        val time = when {
            is24 -> "%02d:%02d".format(next.hour, minute)
            minute == 0 -> hourLabel(next.hour, false)
            else -> hourLabel(next.hour, false).replace(" ", ":%02d ".format(minute))
        }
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
