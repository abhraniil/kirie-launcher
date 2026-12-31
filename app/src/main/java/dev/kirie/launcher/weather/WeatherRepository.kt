package dev.kirie.launcher.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

@Immutable
data class WeatherState(
    val place: WeatherPlace? = null,
    /** Follow the phone's location instead of a fixed place (needs the location permission). */
    val useLocation: Boolean = false,
    val fahrenheit: Boolean = false,
    val forecast: Forecast? = null,
    val error: String = "",
    val loading: Boolean = false,
) {
    val configured: Boolean get() = place != null || useLocation
}

/**
 * The weather shown by the weather widgets and the search bar's weather button. Forecasts come
 * from Open-Meteo (no account or key) and are kept for [FRESH_MS], so the home screen asks at most
 * twice an hour, and only while it is being looked at: nothing runs in the background.
 * Settings and the last forecast live in their own SharedPreferences file, "weather".
 */
object WeatherRepository {
    private const val FRESH_MS = 30 * 60_000L
    private const val RETRY_MS = 5 * 60_000L
    private const val USER_AGENT = "KirieLauncher/1.0 (Android home screen weather)"

    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()
    private val mutex = Mutex()
    private var prefs: SharedPreferences? = null
    private var lastAttempt = 0L
    /** Counts changes of place, so that a fetch for the old one can't bring it back. Guarded by [placeLock]. */
    private var placeChanges = 0
    private val placeLock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Loads the saved place and forecast. Cheap after the first call. */
    fun init(context: Context): WeatherRepository {
        if (prefs != null) return this
        val p = context.applicationContext.getSharedPreferences("weather", Context.MODE_PRIVATE)
        prefs = p
        val place = p.getString(K_NAME, null)?.let { name ->
            val lat = p.getString(K_LAT, null)?.toDoubleOrNull()
            val lon = p.getString(K_LON, null)?.toDoubleOrNull()
            if (lat == null || lon == null) null else WeatherPlace(name, p.getString(K_DETAIL, "") ?: "", lat, lon)
        }
        _state.value = WeatherState(
            place = place,
            useLocation = p.getBoolean(K_USE_LOCATION, false),
            fahrenheit = p.getBoolean(K_FAHRENHEIT, defaultFahrenheit()),
            forecast = WeatherCodec.decodeForecast(p.getString(K_FORECAST, null)),
        )
        return this
    }

    fun setPlace(place: WeatherPlace) = synchronized(placeLock) {
        placeChanges++
        savePlace(place)
        prefs?.edit()?.putBoolean(K_USE_LOCATION, false)?.remove(K_FORECAST)?.apply()
        _state.update { it.copy(place = place, useLocation = false, forecast = null, error = "") }
        lastAttempt = 0L
    }

    fun setUseLocation(on: Boolean) = synchronized(placeLock) {
        placeChanges++
        prefs?.edit()?.putBoolean(K_USE_LOCATION, on)?.apply()
        _state.update { it.copy(useLocation = on, error = "") }
        lastAttempt = 0L
    }

    fun setFahrenheit(on: Boolean) {
        prefs?.edit()?.putBoolean(K_FAHRENHEIT, on)?.apply()
        _state.update { it.copy(fahrenheit = on) }
    }

    /** Forgets the place and forecast; the widgets go back to asking for a place. */
    fun clear() = synchronized(placeLock) {
        placeChanges++
        lastAttempt = 0L
        prefs?.edit()?.clear()?.putBoolean(K_FAHRENHEIT, _state.value.fahrenheit)?.apply()
        _state.update { WeatherState(fahrenheit = it.fahrenheit) }
    }

    /**
     * Fetches a new forecast if the saved one is older than half an hour (or always, when [force]).
     * Failures are kept in [WeatherState.error] and retried after a few minutes, not on every frame.
     */
    /** Fetches for a newly chosen place, without waiting for it: the dialog that asked is closing. */
    fun refreshSoon(context: Context) {
        val app = context.applicationContext
        scope.launch { refresh(app, force = true) }
    }

    suspend fun refresh(context: Context, force: Boolean = false) {
        init(context)
        mutex.withLock {
            val (s, asked) = synchronized(placeLock) { _state.value to placeChanges }
            if (!s.configured) return
            val now = System.currentTimeMillis()
            if (!force) {
                val age = now - (s.forecast?.fetchedAt ?: 0L)
                // One saved by an older Kirie has no hours yet: fetch those now.
                if (age in 0 until FRESH_MS && s.forecast?.hours?.isNotEmpty() == true) return
                if (now - lastAttempt < RETRY_MS) return
            }
            lastAttempt = now
            _state.update { it.copy(loading = true) }
            val result = runCatching {
                val place = if (s.useLocation) locate(context) ?: s.place ?: error("no location") else s.place!!
                val json = withContext(Dispatchers.IO) { get(WeatherCodec.forecastUrl(place.latitude, place.longitude)) }
                place to WeatherCodec.parseForecast(json, System.currentTimeMillis())
            }
            result.onSuccess { (place, forecast) ->
                synchronized(placeLock) {
                    // The place was changed or forgotten while this was on its way: drop it.
                    if (asked != placeChanges) {
                        _state.update { it.copy(loading = false) }
                        return
                    }
                    if (place != s.place) savePlace(place)
                    prefs?.edit()?.putString(K_FORECAST, WeatherCodec.encodeForecast(forecast))?.apply()
                    _state.update { it.copy(place = place, forecast = forecast, error = "", loading = false) }
                }
            }.onFailure { e ->
                // Leaving the home screen mid-fetch isn't an error: try again next time.
                if (e is kotlinx.coroutines.CancellationException) {
                    lastAttempt = 0L
                    _state.update { it.copy(loading = false) }
                    throw e
                }
                val message = when {
                    e.message == "no location" -> "Location not available yet"
                    e is java.net.UnknownHostException || e is java.net.SocketTimeoutException || e is java.io.IOException -> "No connection"
                    else -> "Couldn't read the forecast"
                }
                synchronized(placeLock) {
                    _state.update { it.copy(error = if (asked == placeChanges) message else it.error, loading = false) }
                }
            }
        }
    }

    /** Looks places up by name, in the phone's language. */
    suspend fun search(query: String): List<WeatherPlace> = withContext(Dispatchers.IO) {
        if (query.isBlank()) emptyList()
        else WeatherCodec.parsePlaces(get(WeatherCodec.searchUrl(query, Locale.getDefault().language.ifBlank { "en" })))
    }

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The phone's rough location, named with the system geocoder when it has one. */
    @SuppressLint("MissingPermission")
    private suspend fun locate(context: Context): WeatherPlace? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
        var best: Location? = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        val stale = best == null || System.currentTimeMillis() - best.time > 3 * 60 * 60_000L
        if (stale && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = providers.firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) && it != LocationManager.PASSIVE_PROVIDER }
            if (provider != null) {
                val fresh = withTimeoutOrNull(10_000) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = android.os.CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
                        }.onFailure { cont.resume(null) }
                    }
                }
                if (fresh != null) best = fresh
            }
        }
        val loc = best ?: return null
        val name = withContext(Dispatchers.IO) { placeName(context, loc) }
        return WeatherPlace(name ?: "Current location", "", loc.latitude, loc.longitude)
    }

    @Suppress("DEPRECATION")
    private fun placeName(context: Context, loc: Location): String? = runCatching {
        if (!Geocoder.isPresent()) return null
        val a = Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull() ?: return null
        a.locality ?: a.subAdminArea ?: a.adminArea
    }.getOrNull()

    private fun savePlace(place: WeatherPlace) {
        prefs?.edit()
            ?.putString(K_NAME, place.name)
            ?.putString(K_DETAIL, place.detail)
            ?.putString(K_LAT, place.latitude.toString())
            ?.putString(K_LON, place.longitude.toString())
            ?.apply()
    }

    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            return conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (out.size() + count > 512 * 1024) throw java.io.IOException("Response is too large")
                    out.write(buffer, 0, count)
                }
                out.toString("UTF-8")
            }
        } finally {
            conn.disconnect()
        }
    }

    /** °F where people use it (US and a few others), °C elsewhere. */
    private fun defaultFahrenheit(): Boolean = Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")

    private const val K_NAME = "place_name"
    private const val K_DETAIL = "place_detail"
    private const val K_LAT = "place_lat"
    private const val K_LON = "place_lon"
    private const val K_USE_LOCATION = "use_location"
    private const val K_FAHRENHEIT = "fahrenheit"
    private const val K_FORECAST = "forecast"
}
