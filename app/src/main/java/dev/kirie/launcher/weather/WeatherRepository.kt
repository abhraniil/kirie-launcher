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
import android.util.LruCache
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
import java.time.ZoneId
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

/** Fetches weather for visible launcher surfaces and saves the last forecast for offline use. */
object WeatherRepository {
    // The global model updates every six hours. MET asks clients to wait at least half
    // the model interval before repeating a coordinate, and at least until Expires.
    private const val MIN_REFRESH_MS = 3 * 60 * 60_000L
    private const val RETRY_MS = 5 * 60_000L
    private const val LOCATION_RECHECK_MS = 30 * 60_000L
    private const val USER_AGENT = "KirieLauncher/1.0 (https://github.com/abhraniil/kirie-launcher/issues)"

    private data class CachedForecast(val forecast: Forecast, val nextRequest: Long, val lastModified: String?)
    private data class Response(val body: String?, val expires: Long, val lastModified: String?)
    private class HttpError(val status: Int) : java.io.IOException("HTTP $status")
    private val forecasts = LruCache<String, CachedForecast>(8)
    private val cities = LruCache<String, List<WeatherPlace>>(24)
    private var lastLocationCheck = 0L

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
        val saved = WeatherCodec.decodeForecast(p.getString(K_FORECAST, null))
        val url = p.getString(K_FORECAST_URL, null)
        val place = p.getString(K_NAME, null)?.let { name ->
            val lat = p.getString(K_LAT, null)?.toDoubleOrNull()
            val lon = p.getString(K_LON, null)?.toDoubleOrNull()
            if (lat == null || lon == null) null else WeatherPlace(name, p.getString(K_DETAIL, "") ?: "", lat, lon, p.getString(K_ZONE, null) ?: saved?.offset?.id)
        }
        if (saved != null && url != null) {
            forecasts.put(url, CachedForecast(saved, p.getLong(K_NEXT_REQUEST, 0L), p.getString(K_LAST_MODIFIED, null)))
        }
        _state.value = WeatherState(
            place = place,
            useLocation = p.getBoolean(K_USE_LOCATION, false),
            fahrenheit = p.getBoolean(K_FAHRENHEIT, defaultFahrenheit()),
            forecast = saved.takeIf { url != null },
        )
        return this
    }

    fun setPlace(place: WeatherPlace) = synchronized(placeLock) {
        placeChanges++
        savePlace(place)
        prefs?.edit()?.putBoolean(K_USE_LOCATION, false)?.remove(K_FORECAST)?.remove(K_FORECAST_URL)?.apply()
        _state.update { it.copy(place = place, useLocation = false, forecast = null, error = "") }
        lastAttempt = 0L
        lastLocationCheck = 0L
    }

    fun setUseLocation(on: Boolean) = synchronized(placeLock) {
        if (_state.value.useLocation == on) return@synchronized
        placeChanges++
        prefs?.edit()?.putBoolean(K_USE_LOCATION, on)?.remove(K_FORECAST_URL)?.remove(K_FORECAST)
            ?.remove(K_NAME)?.remove(K_DETAIL)?.remove(K_LAT)?.remove(K_LON)?.remove(K_ZONE)?.apply()
        _state.update { it.copy(place = null, useLocation = on, forecast = null, error = "") }
        lastAttempt = 0L
        lastLocationCheck = 0L
    }

    fun setFahrenheit(on: Boolean) {
        prefs?.edit()?.putBoolean(K_FAHRENHEIT, on)?.apply()
        _state.update { it.copy(fahrenheit = on) }
    }

    /** Forgets the place and forecast; the widgets go back to asking for a place. */
    fun clear() = synchronized(placeLock) {
        placeChanges++
        lastAttempt = 0L
        lastLocationCheck = 0L
        prefs?.edit()?.clear()?.putBoolean(K_FAHRENHEIT, _state.value.fahrenheit)?.apply()
        _state.update { WeatherState(fahrenheit = it.fahrenheit) }
    }

    /** Fetches for a newly chosen place, without waiting for the dialog to close. */
    fun refreshSoon(context: Context) {
        val app = context.applicationContext
        scope.launch { refresh(app, force = true) }
    }

    suspend fun refresh(context: Context, force: Boolean = false) {
        init(context)
        mutex.withLock {
            val (s, asked) = synchronized(placeLock) {
                val now = System.currentTimeMillis()
                val current = _state.value
                if (!current.configured) return
                if (now - lastAttempt < RETRY_MS && (!force || current.error.isNotEmpty())) return
                if (!force && current.useLocation && now - lastLocationCheck < LOCATION_RECHECK_MS) return
                val cached = current.place?.let { forecasts.get(MetForecast.url(it)) }
                if (!current.useLocation && current.forecast != null && current.error.isEmpty() &&
                    cached != null && now < cached.nextRequest
                ) return
                if (current.useLocation) lastLocationCheck = now
                lastAttempt = now
                _state.update { it.copy(loading = true) }
                current to placeChanges
            }
            try {
                val place = if (s.useLocation) locate(context) ?: error("no location") else checkNotNull(s.place)
                val zone = place.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                    ?: s.forecast?.offset ?: ZoneId.systemDefault()
                val chosen = place.copy(zoneId = zone.id)
                val url = MetForecast.url(chosen)
                val cached = forecasts.get(url)
                val now = System.currentTimeMillis()
                val result = if (cached != null && now < cached.nextRequest) cached else {
                    val response = withContext(Dispatchers.IO) { get(url, cached?.lastModified) }
                    val finished = System.currentTimeMillis()
                    val forecast = response.body?.let { MetForecast.parse(it, finished, chosen, zone) }
                        ?: checkNotNull(cached).forecast.copy(fetchedAt = finished)
                    CachedForecast(forecast, maxOf(finished + MIN_REFRESH_MS, response.expires), response.lastModified ?: cached?.lastModified)
                        .also { forecasts.put(url, it) }
                }
                synchronized(placeLock) {
                    if (asked != placeChanges) return
                    if (chosen != s.place) savePlace(chosen)
                    prefs?.edit()?.putString(K_FORECAST, WeatherCodec.encodeForecast(result.forecast))
                        ?.putString(K_FORECAST_URL, url)?.putLong(K_NEXT_REQUEST, result.nextRequest)
                        ?.putString(K_LAST_MODIFIED, result.lastModified)?.apply()
                    _state.update { it.copy(place = chosen, forecast = result.forecast, error = "") }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                synchronized(placeLock) {
                    if (asked == placeChanges) {
                        lastAttempt = 0L
                        lastLocationCheck = 0L
                    }
                }
                throw e
            } catch (e: Exception) {
                val message = when {
                    e.message == "no location" -> "Location not available yet"
                    e is HttpError -> "Forecast service unavailable"
                    e is java.io.IOException -> "No connection"
                    else -> "Couldn't read the forecast"
                }
                synchronized(placeLock) {
                    if (asked == placeChanges) {
                        // Retry an unavailable fix sooner than the normal location recheck.
                        lastLocationCheck = 0L
                        _state.update { it.copy(error = message) }
                    }
                }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    /** Searches for a typed city name. GPS coordinates are never sent to CityAPI. */
    suspend fun search(query: String): List<WeatherPlace> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val locale = Locale.getDefault()
        val key = locale.toLanguageTag() + ":" + q.lowercase(Locale.ROOT)
        cities.get(key) ?: CitySearch.parse(checkNotNull(get(CitySearch.url(q)).body), locale)
            .also { cities.put(key, it) }
    }

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** The phone's rough location, named with the system geocoder when it has one. */
    @SuppressLint("MissingPermission")
    private suspend fun locate(context: Context): WeatherPlace? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        val stale = best == null || System.currentTimeMillis() - best.time > 3 * 60 * 60_000L
        if (stale && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            for (provider in providers) {
                if (provider == LocationManager.PASSIVE_PROVIDER || !lm.isProviderEnabled(provider)) continue
                val fresh = withTimeoutOrNull(10_000) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = android.os.CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
                        }.onFailure { cont.resume(null) }
                    }
                }
                if (fresh != null) {
                    best = fresh
                    break
                }
            }
        }
        val loc = best ?: return null
        val name = withContext(Dispatchers.IO) { placeName(context, loc) }
        return WeatherPlace(name ?: "Current location", "", loc.latitude, loc.longitude, ZoneId.systemDefault().id)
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
            ?.putString(K_ZONE, place.zoneId)
            ?.apply()
    }

    private fun get(url: String, lastModified: String? = null): Response {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
            if (lastModified != null) setRequestProperty("If-Modified-Since", lastModified)
        }
        try {
            val status = conn.responseCode
            if (status != 304 && status !in 200..299) throw HttpError(status)
            val expires = conn.getHeaderFieldDate("Expires", 0L)
            val modified = conn.getHeaderField("Last-Modified")
            val body = if (status == 304) null else conn.inputStream.use { input ->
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
            return Response(body, expires, modified)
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
    private const val K_ZONE = "place_zone"
    private const val K_FORECAST_URL = "forecast_url"
    private const val K_NEXT_REQUEST = "forecast_next_request"
    private const val K_LAST_MODIFIED = "forecast_last_modified"
}
