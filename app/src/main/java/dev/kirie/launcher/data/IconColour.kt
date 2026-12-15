package dev.kirie.launcher.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where an icon sits on the colour wheel, for the drawer's "Colour" order: a rainbow of icons,
 * red through violet, then the grey, black and white ones from dark to light.
 */
object IconColour {
    /** Keys of grey icons start here, past every hue (0–360). */
    const val GREY_START = 400f

    /**
     * The sort key of an icon from its pixels (ARGB ints, any size; a small thumbnail is plenty).
     * Colourful pixels vote for their hue, weighted by how saturated they are; the hue is their
     * circular mean, so reds at 355° and 5° average to red, not cyan. An icon with too little
     * colour is grey and sorts by lightness after all the hues.
     */
    fun keyOf(pixels: IntArray): Float {
        var x = 0.0
        var y = 0.0
        var weight = 0.0
        var lightSum = 0.0
        var opaque = 0
        for (p in pixels) {
            val a = (p ushr 24) and 0xFF
            if (a < 128) continue
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            val hi = max(r, max(g, b))
            val lo = min(r, min(g, b))
            val chroma = hi - lo
            opaque++
            lightSum += (hi + lo) / 2
            if (chroma < 0.12f) continue
            val hue = when (hi) {
                r -> 60f * (((g - b) / chroma).mod(6f))
                g -> 60f * ((b - r) / chroma + 2f)
                else -> 60f * ((r - g) / chroma + 4f)
            }
            val rad = Math.toRadians(hue.toDouble())
            x += cos(rad) * chroma
            y += sin(rad) * chroma
            weight += chroma
        }
        if (opaque == 0) return GREY_START
        // Mostly grey: little colour overall, or the colours cancel out.
        val strength = sqrt(x * x + y * y)
        if (weight / opaque < 0.08 || strength / weight < 0.3) return GREY_START + (lightSum / opaque).toFloat() * 100f
        val hue = Math.toDegrees(atan2(y, x)).let { if (it < 0) it + 360 else it }
        return hue.toFloat()
    }
}
