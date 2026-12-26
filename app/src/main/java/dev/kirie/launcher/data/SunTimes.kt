package dev.kirie.launcher.data

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** When the sun rises and sets, in milliseconds since 1970. Both are null on days it doesn't. */
data class SunDay(val rise: Long?, val set: Long?, /** Up (or down) all day, when there is no rise or set. */ val alwaysUp: Boolean = false) {
    /** How far the sun is along its way: 0 at sunrise, 1 at sunset; null while it is down. */
    fun progress(now: Long): Float? = when {
        rise == null || set == null -> if (alwaysUp) 0.5f else null
        now in rise..set -> (now - rise).toFloat() / (set - rise)
        else -> null
    }
}

/** The sunrise equation, good to a minute or two away from the poles. Works offline. */
object SunTimes {
    private const val J2000 = 2451545.0
    private const val UNIX_EPOCH = 2440587.5
    private const val DAY_MS = 86_400_000.0
    private fun rad(deg: Double) = Math.toRadians(deg)

    /** The sun on [date] at a place; [longitude] is positive to the east. */
    fun on(date: LocalDate, latitude: Double, longitude: Double): SunDay {
        val noonUtc = date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli() / DAY_MS + UNIX_EPOCH
        val n = floor(noonUtc - J2000 + 0.5)
        // Mean solar noon there, then the sun's place on its orbit at that moment.
        val mean = n - longitude / 360.0
        val anomaly = (357.5291 + 0.98560028 * mean).mod(360.0)
        val m = rad(anomaly)
        val centre = 1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m)
        val ecliptic = rad((anomaly + centre + 180 + 102.9372).mod(360.0))
        val noon = J2000 + mean + 0.0053 * sin(m) - 0.0069 * sin(2 * ecliptic)
        val declination = asin(sin(ecliptic) * sin(rad(23.4397)))
        // −0.833°: the sun's upper edge, with the bend of light near the horizon.
        val hour = (sin(rad(-0.833)) - sin(rad(latitude)) * sin(declination)) / (cos(rad(latitude)) * cos(declination))
        if (hour <= -1) return SunDay(null, null, alwaysUp = true)
        if (hour >= 1) return SunDay(null, null)
        val half = Math.toDegrees(acos(hour)) / 360.0
        fun millis(julian: Double) = ((julian - UNIX_EPOCH) * DAY_MS).toLong()
        return SunDay(millis(noon - half), millis(noon + half))
    }
}
