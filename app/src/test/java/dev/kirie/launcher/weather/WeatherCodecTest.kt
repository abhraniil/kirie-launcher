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
}
