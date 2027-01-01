package dev.kirie.launcher.ui.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import dev.kirie.launcher.weather.Forecast
import dev.kirie.launcher.weather.MetForecast
import dev.kirie.launcher.weather.Sky
import dev.kirie.launcher.weather.WeatherCodec
import dev.kirie.launcher.weather.WeatherPlace
import dev.kirie.launcher.weather.WeatherState
import java.time.Instant
import java.time.ZoneId
import java.util.zip.GZIPInputStream
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The temperature is whole at every small size a weather card can be. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h843dp-xhdpi", application = Application::class)
class WeatherSizesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    private var width by mutableStateOf(110)
    private var height by mutableStateOf(110)
    private var degrees by mutableStateOf(21.0)
    private var recordedWeather by mutableStateOf<WeatherState?>(null)

    private fun weather() = WeatherState(
        place = WeatherPlace("Lisbon", "", 0.0, 0.0),
        forecast = Forecast(tempC = degrees, code = 0, isDay = true, highC = 24.0, lowC = 15.0, days = emptyList(), fetchedAt = 0L, hours = emptyList()),
    )

    private fun show() = rule.setContent {
        KirieTheme(LauncherSettings().accent) {
            Box(Modifier.size(width.dp, height.dp)) {
                val state = recordedWeather ?: weather()
                val forecast = checkNotNull(state.forecast)
                Glass(look = skyLook(WeatherCodec.sky(forecast.code), forecast.isDay)) {
                    WeatherFace(state, forecast.fetchedAt)
                }
            }
        }
    }

    @Test fun temperatureIsNeverCutOff() {
        show()
        for (t in listOf(2.0, 21.0, -12.0)) for (w in listOf(80, 100, 111, 124, 135, 150, 170, 200, 239)) for (h in listOf(70, 100, 111, 124, 129, 140)) {
            rule.runOnIdle { degrees = t; width = w; height = h }
            rule.waitForIdle()
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText("${t.toInt()}°", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            // Not hasVisualOverflow: in a result asked for this way it compares the card's width with the text's.
            val text = layouts.single()
            val wanted = text.multiParagraph.intrinsics.maxIntrinsicWidth
            assertTrue("${t.toInt()}° is cut off at $w × $h: $wanted px in ${text.size.width}", wanted <= text.size.width + 1f && !text.didOverflowHeight)
        }
    }

    @Test fun liveForecastSnapshotsRenderForThe200LargestCitiesInTheGeoNamesRanking() {
        val stream = checkNotNull(javaClass.getResourceAsStream("/weather/met-norway-top-200.json.gz"))
        val cities = GZIPInputStream(stream).bufferedReader(Charsets.UTF_8).use { JSONArray(it.readText()) }
        assertEquals(200, cities.length())
        val places = mutableSetOf<Pair<Double, Double>>()
        show()
        for (index in 0 until cities.length()) {
            val city = cities.getJSONObject(index)
            val name = city.getString("city")
            val country = city.getString("country")
            val zone = ZoneId.of(city.getString("zone"))
            val place = WeatherPlace(name, country, city.getDouble("latitude"), city.getDouble("longitude"), zone.id)
            val checkedAt = Instant.parse(city.getString("checked_utc")).toEpochMilli()
            assertEquals(index + 1, city.getInt("rank"))
            assertTrue("Duplicate coordinates: $name, $country", places.add(place.latitude to place.longitude))

            val forecast = MetForecast.parse(city.getJSONObject("response").toString(), checkedAt, place, zone)
            assertEquals("$name, $country", city.getDouble("temp_c"), forecast.tempC, 0.001)
            assertEquals("$name, $country", 7, forecast.days.size)
            assertTrue("$name, $country has an inconsistent daily range", forecast.tempC in forecast.lowC..forecast.highC)
            assertTrue("$name, $country has no hourly outlook", forecast.hoursAfter(checkedAt).size >= 12)
            assertTrue("$name, $country has no weather condition", WeatherCodec.describe(forecast.code) != "—")

            rule.runOnIdle { recordedWeather = WeatherState(place = place, forecast = forecast) }
            rule.onNodeWithText(WeatherCodec.degrees(forecast.tempC, fahrenheit = false), useUnmergedTree = true)
                .assertIsDisplayed()
        }
    }
}
