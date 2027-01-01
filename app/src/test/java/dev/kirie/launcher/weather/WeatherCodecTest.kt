package dev.kirie.launcher.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class WeatherCodecTest {
    private val kolkata = WeatherPlace("Kolkata", "India", 22.57, 88.36, "Asia/Kolkata")
    private val now = Instant.parse("2026-12-14T12:20:00Z").toEpochMilli()
    private val forecastJson = """
        {"properties":{"timeseries":[
          {"time":"2026-12-14T12:00:00Z","data":{
            "instant":{"details":{"air_temperature":10.0}},
            "next_1_hours":{"summary":{"symbol_code":"cloudy"}}}},
          {"time":"2026-12-14T13:00:00Z","data":{
            "instant":{"details":{"air_temperature":9.0}},
            "next_1_hours":{"summary":{"symbol_code":"lightrain"}}}},
          {"time":"2026-12-14T18:00:00Z","data":{
            "instant":{"details":{}}}},
          {"time":"2026-12-15T06:00:00Z","data":{
            "instant":{"details":{"air_temperature":13.0}},
            "next_6_hours":{"summary":{"symbol_code":"snow"},
              "details":{"air_temperature_min":7.0,"air_temperature_max":14.0,"probability_of_precipitation":75}}}},
          {"time":"2026-12-15T13:00:00Z","data":{
            "instant":{"details":{"air_temperature":8.0}},
            "next_6_hours":{"summary":{"symbol_code":"fog"},
              "details":{"air_temperature_min":0.0,"air_temperature_max":20.0}}}}
        ]}}
    """.trimIndent()

    private fun forecast() = MetForecast.parse(forecastJson, now, kolkata, ZoneId.of("Asia/Kolkata"))

    @Test
    fun parsesTheLatestElapsedPointAndLocalDays() {
        val f = forecast()
        assertEquals(10.0, f.tempC, 0.001)
        assertEquals(Sky.CLOUDY, WeatherCodec.sky(f.code))
        assertEquals(10.0, f.highC, 0.001)
        assertEquals(9.0, f.lowC, 0.001)
        val tomorrow = f.daysAfter("2026-12-14").single()
        assertEquals("2026-12-15", tomorrow.date)
        assertEquals(Sky.SNOW, WeatherCodec.sky(tomorrow.code))
        // The second six-hour interval crosses midnight and its extremes do not belong to this day.
        assertEquals(14.0, tomorrow.highC, 0.001)
        assertEquals(7.0, tomorrow.lowC, 0.001)
    }

    @Test
    fun keepsHalfHourTimeZonesAndUsesTheWeatherSymbolWhenProbabilityIsAbsent() {
        val f = forecast()
        assertEquals(listOf(17, 18, 11), f.hours.map { it.hour })
        assertNull(f.hours[1].wet)
        assertEquals(75, f.hours[2].wet)
        assertEquals("Rain at 18:30", WeatherCodec.wetSoon(f, now, is24 = true))
        assertEquals("Rain at 6:30 pm", WeatherCodec.wetSoon(f, now, is24 = false))
    }

    @Test
    fun savedForecastRoundTrips() {
        val f = forecast()
        assertEquals(f, WeatherCodec.decodeForecast(WeatherCodec.encodeForecast(f)))
        assertNull(WeatherCodec.decodeForecast("not json"))
        assertNull(WeatherCodec.decodeForecast(null))
    }

    @Test
    fun saysWhenItWillRain() {
        fun forecast(code: Int, next: Int, wet: Int, inHours: Int = 2) = forecast().copy(code = code, zoneId = null, hours = listOf(HourForecast(inHours * 3_600_000L, 15, 3.0, next, true, wet)))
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
        val json = """{"data":[
            {"name":"Kolkata","latitude":22.57,"longitude":88.36,"country_code":"IN","timezone_id":"Asia/Kolkata"},
            {"name":"Berlin","latitude":52.52,"longitude":13.41,"country_code":"DE","timezone":"Europe/Berlin"},
            {"name":"Invalid","latitude":500,"longitude":0}]}"""
        val places = CitySearch.parse(json, Locale.ENGLISH)
        assertEquals(listOf(kolkata, WeatherPlace("Berlin", "Germany", 52.52, 13.41, "Europe/Berlin")), places)
        assertTrue(CitySearch.parse("""{"data":[]}""", Locale.ENGLISH).isEmpty())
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
        assertTrue(CitySearch.url("São Paulo").contains("search=S%C3%A3o+Paulo"))
        assertTrue(MetForecast.url(WeatherPlace("Sample", "", -22.9, 43.2)).endsWith("lat=-22.90&lon=43.20"))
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
