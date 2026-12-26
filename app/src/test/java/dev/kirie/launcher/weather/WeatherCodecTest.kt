package dev.kirie.launcher.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherCodecTest {
    private val forecastJson = """
        {"latitude":52.52,"longitude":13.42,"timezone":"Europe/Berlin",
         "current":{"time":"2026-12-14T23:30","interval":900,"temperature_2m":-1.6,"weather_code":71,"is_day":0},
         "daily":{"time":["2026-12-14","2026-12-15","2026-12-16"],
                  "weather_code":[71,3,61],
                  "temperature_2m_max":[2.1,3.4,null],
                  "temperature_2m_min":[-3.0,-1.2,null]}}
    """.trimIndent()

    @Test
    fun parsesCurrentAndDaily() {
        val f = WeatherCodec.parseForecast(forecastJson, now = 1000L)
        assertEquals(-1.6, f.tempC, 0.001)
        assertEquals(71, f.code)
        assertEquals(false, f.isDay)
        assertEquals(2.1, f.highC, 0.001)
        assertEquals(-3.0, f.lowC, 0.001)
        // A day with missing temperatures is skipped.
        assertEquals(listOf("2026-12-14", "2026-12-15"), f.days.map { it.date })
        assertEquals(Sky.SNOW, WeatherCodec.sky(f.code))
    }

    @Test
    fun savedForecastRoundTrips() {
        val f = WeatherCodec.parseForecast(forecastJson, now = 1234L)
        assertEquals(f, WeatherCodec.decodeForecast(WeatherCodec.encodeForecast(f)))
        assertNull(WeatherCodec.decodeForecast("not json"))
        assertNull(WeatherCodec.decodeForecast(null))
    }

    private val hourlyJson = """
        {"utc_offset_seconds":3600,
         "current":{"temperature_2m":4.0,"weather_code":3,"is_day":1},
         "hourly":{"time":["2026-12-14T13:00","2026-12-14T14:00","2026-12-14T15:00"],
                   "temperature_2m":[4.0,null,3.0],"weather_code":[3,3,61],"is_day":[1,1,0],
                   "precipitation_probability":[10,20,null]},
         "daily":{"time":["2026-12-14","2026-12-15"],"weather_code":[3,61],
                  "temperature_2m_max":[5.0,6.0],"temperature_2m_min":[1.0,2.0]}}
    """.trimIndent()

    @Test
    fun parsesHoursInThePlacesOwnTime() {
        val f = WeatherCodec.parseForecast(hourlyJson, now = 0L)
        assertEquals(listOf(13, 15), f.hours.map { it.hour })
        // 13:00 at UTC+1.
        assertEquals(java.time.Instant.parse("2026-12-14T12:00:00Z").toEpochMilli(), f.hours[0].at)
        assertEquals(0, f.hours[1].wet)
        assertEquals(1, f.hoursAfter(f.hours[0].at).size)
        assertEquals(f, WeatherCodec.decodeForecast(WeatherCodec.encodeForecast(f)))
        assertEquals(listOf("2026-12-15"), f.daysAfter("2026-12-14").map { it.date })
    }

    @Test
    fun saysWhenItWillRain() {
        fun forecast(code: Int, next: Int, wet: Int, inHours: Int = 2) = WeatherCodec.parseForecast(hourlyJson, 0L)
            .copy(code = code, hours = listOf(HourForecast(inHours * 3_600_000L, 15, 3.0, next, true, wet)))
        assertEquals("Rain at 15:00", WeatherCodec.wetSoon(forecast(3, 61, 60), 0L, is24 = true))
        assertEquals("Snow at 3 pm", WeatherCodec.wetSoon(forecast(3, 73, 60), 0L, is24 = false))
        assertNull(WeatherCodec.wetSoon(forecast(61, 61, 60), 0L, is24 = true))
        assertNull(WeatherCodec.wetSoon(forecast(3, 61, 30), 0L, is24 = true))
        assertNull(WeatherCodec.wetSoon(forecast(3, 61, 60, inHours = 13), 0L, is24 = true))
        assertEquals("12 am", WeatherCodec.hourLabel(0, is24 = false))
        assertEquals("12 pm", WeatherCodec.hourLabel(12, is24 = false))
    }

    @Test
    fun parsesPlaces() {
        val json = """{"results":[{"name":"Kolkata","latitude":22.57,"longitude":88.36,"country":"India","admin1":"West Bengal"},
            {"name":"Monaco","latitude":43.73,"longitude":7.42,"country":"Monaco","admin1":"Monaco"}]}"""
        val places = WeatherCodec.parsePlaces(json)
        assertEquals("West Bengal, India", places[0].detail)
        assertEquals("Monaco", places[1].detail)
        assertTrue(WeatherCodec.parsePlaces("""{"generationtime_ms":0.5}""").isEmpty())
    }

    @Test
    fun degreesRoundAndConvert() {
        assertEquals("0°", WeatherCodec.degrees(-0.3, fahrenheit = false))
        assertEquals("21°", WeatherCodec.degrees(20.6, fahrenheit = false))
        assertEquals("32°", WeatherCodec.degrees(0.0, fahrenheit = true))
        assertEquals("-4°", WeatherCodec.degrees(-20.0, fahrenheit = true))
    }

    @Test
    fun everyDocumentedCodeHasASkyAndWords() {
        val codes = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 97, 99)
        codes.forEach { assertTrue("code $it", WeatherCodec.describe(it) != "—") }
        assertEquals(Sky.STORM, WeatherCodec.sky(97))
        assertEquals(Sky.RAIN, WeatherCodec.sky(81))
    }

    @Test
    fun urlsEncodeQueryAndUseDotDecimals() {
        assertTrue(WeatherCodec.searchUrl("São Paulo", "pt").contains("name=S%C3%A3o+Paulo"))
        assertTrue(WeatherCodec.forecastUrl(-22.9, 43.2).contains("latitude=-22.9000&longitude=43.2000"))
    }

    @Test
    fun `the place's clock is told from its hours`() {
        fun offsetWith(at: String, hour: Int) =
            Forecast(1.0, 0, true, 2.0, 0.0, emptyList(), 0, listOf(HourForecast(java.time.Instant.parse(at).toEpochMilli(), hour, 3.0, 0, true, 0))).offset
        assertEquals(java.time.ZoneOffset.ofHours(1), offsetWith("2026-12-26T11:00:00Z", 12))
        // Half an hour off, and across midnight both ways.
        assertEquals(java.time.ZoneOffset.ofHoursMinutes(5, 30), offsetWith("2026-12-26T19:30:00Z", 1))
        assertEquals(java.time.ZoneOffset.ofHours(-8), offsetWith("2026-12-26T03:00:00Z", 19))
    }
}
