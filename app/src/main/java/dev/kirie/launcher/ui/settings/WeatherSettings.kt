package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.system.SystemActions
import android.net.Uri
import android.content.Intent
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.home.WeatherIcon
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.weather.WeatherCodec
import dev.kirie.launcher.weather.WeatherPlace
import dev.kirie.launcher.weather.WeatherRepository
import dev.kirie.launcher.weather.WeatherState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Where the weather widgets and the search bar's weather button get their forecast: the weather
 * there now, the units, and a field to find a place, with what it finds under it. Forecasts come
 * from MET Norway.
 */
@Composable
internal fun WeatherTopic(open: (String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { WeatherRepository.init(context) }
    val state by repo.state.collectAsStateWithLifecycle()
    Section("Weather", note = "For the weather widgets and the search bar's weather button.", keywords = "forecast temperature") {
        if (inSearch()) {
            ActionRow("Place", onClick = { open("weather") }, value = if (state.useLocation) "Your location" else state.place?.name ?: "Not set")
        } else if (state.configured) {
            WeatherNow(state, onRefresh = { repo.refreshSoon(context) })
        }
        SegmentedRow("Units", listOf(false, true), state.fahrenheit, { if (it) "°F" else "°C" }, { repo.setFahrenheit(it) }, labelled = false)
        if (!inSearch()) PlaceSearch(repo, state)
        WeatherDataCredits()
    }
}

/** Attribution for the weather and city data. */
@Composable
internal fun WeatherDataCredits() {
    val context = LocalContext.current
    LinkRow("Weather data by MET Norway", "Adapted for Kirie · CC BY 4.0") {
        SystemActions.startIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://api.met.no/doc/License")), "No browser found")
    }
    LinkRow("City data by GeoNames via CityAPI", "Licensed CC BY 4.0") {
        SystemActions.startIntent(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://cityapi.org/about")), "No browser found")
    }
}

@Composable
private fun WeatherNow(state: WeatherState, onRefresh: () -> Unit) {
    val colors = KirieTheme.colors
    val f = state.forecast
    Row(Modifier.padding(start = 4.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (f != null) {
            WeatherIcon(WeatherCodec.sky(f.code), f.isDay, Modifier.size(56.dp), onLight = !colors.dark)
            Text(
                WeatherCodec.degrees(f.tempC, state.fahrenheit),
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, color = colors.ink),
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(state.place?.name ?: "Your location", maxLines = 1, overflow = TextOverflow.Ellipsis, style = titleStyle())
            Text(
                when {
                    state.loading -> "Updating…"
                    state.error.isNotEmpty() -> state.error
                    f != null -> WeatherCodec.describe(f.code)
                    else -> ""
                },
                style = supportingStyle().copy(color = if (state.error.isNotEmpty() && !state.loading) colors.danger else colors.muted),
            )
        }
        IconButton(onRefresh) { Icon(Icons.Outlined.Refresh, contentDescription = "Refresh now", tint = colors.ink, modifier = Modifier.size(24.dp)) }
    }
}

/** A field for a town, the towns it finds, and the phone's own (rough) location. */
@Composable
internal fun PlaceSearch(repo: WeatherRepository, state: WeatherState, onChosen: () -> Unit = {}) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<WeatherPlace>()) }
    var message by remember { mutableStateOf("") }

    fun useLocation() {
        repo.setUseLocation(true)
        repo.refreshSoon(context)
        onChosen()
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) useLocation() else message = "Android didn't allow the location. Search for your town instead."
    }
    // Says where the location goes before Android asks for it.
    var explainLocation by remember { mutableStateOf(false) }
    if (explainLocation) {
        FormDialog(
            title = "Use your location",
            onDismiss = { explainLocation = false },
            done = "Continue",
            onDone = {
                explainLocation = false
                askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            side = { TextAction("Not now") { explainLocation = false } },
        ) {
            Text(
                "To get your forecast, Kirie sends your rough location (to about 1 km) to MET Norway, the " +
                    "Norwegian weather service, and again for a new forecast while your home screen is open. " +
                    "Android's place-name service may also get it, to name the place. The last forecast stays on your phone.",
                style = TextStyle(fontFamily = Brand, fontSize = 15.sp, lineHeight = 21.sp, color = KirieTheme.colors.ink),
            )
        }
    }
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(500)
        val found = runCatching { repo.search(q) }
        // A newer word replaced this one, and will report for itself.
        (found.exceptionOrNull() as? CancellationException)?.let { throw it }
        results = found.getOrDefault(emptyList())
        message = if (found.isFailure) "Can't search right now. Check your connection." else if (results.isEmpty()) "No place called “$q”" else ""
    }

    Column(Modifier.padding(top = 10.dp)) {
        SearchField(query, "Town or city", { query = it; message = "" }, Modifier.padding(horizontal = 4.dp))
        // What was typed for comes first, over the keyboard.
        if (results.isEmpty()) PlaceRow("Your location", "Follows your phone, roughly", state.useLocation) {
            if (WeatherRepository.hasLocationPermission(context)) useLocation() else explainLocation = true
        }
        val place = state.place
        if (results.isEmpty() && place != null && !state.useLocation) PlaceRow(place.name, place.detail, true) { }
        results.take(6).forEach { found ->
            PlaceRow(found.name, found.detail, !state.useLocation && found == place) {
                repo.setPlace(found)
                repo.refreshSoon(context)
                query = ""
                focus.clearFocus()
                onChosen()
            }
        }
        if (message.isNotEmpty()) NoteText(message)
        if (state.configured && query.isEmpty()) ActionRow("Forget this place", onClick = { repo.clear() })
    }
}

@Composable
private fun PlaceRow(title: String, detail: String, chosen: Boolean, onTap: () -> Unit) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(KirieShapes.Inner)
            .selectable(chosen, role = Role.RadioButton, onClick = onTap)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = if (chosen) colors.accent else colors.muted, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = titleStyle().copy(fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium))
            if (detail.isNotEmpty()) Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = supportingStyle())
        }
        if (chosen) Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.ink, modifier = Modifier.size(24.dp))
    }
}
