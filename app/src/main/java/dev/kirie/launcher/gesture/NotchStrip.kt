package dev.kirie.launcher.gesture

import kotlin.math.max
import kotlin.math.roundToInt

/** Where the invisible touch strip sits, in screen pixels. */
data class StripBounds(val left: Int, val top: Int, val width: Int, val height: Int)

/** A cutout's rectangle in screen pixels (kept free of android.graphics so it can be unit tested). */
data class CutoutRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Works out the touch strip for the notch gesture.
 *
 * - Portrait with a notch at the top: the notch itself, widened a little so it is easy to hit,
 *   and as tall as the status bar (or the notch, if that is taller).
 * - Portrait with no notch: a short strip in the top centre of the status bar, where phones
 *   without a cutout usually have no icons.
 * - Landscape, or a cutout that isn't on the top edge: no strip, so full-screen videos and
 *   games are never covered.
 */
object NotchStrip {
    /** Extra width on each side of the notch, in dp. */
    const val NOTCH_PADDING_DP = 12f
    /** Narrowest strip, in dp, so a tiny punch-hole is still easy to double-tap. */
    const val MIN_WIDTH_DP = 72f
    /** Width of the strip on phones without a notch, in dp. */
    const val FALLBACK_WIDTH_DP = 120f

    fun compute(
        screenWidth: Int,
        screenHeight: Int,
        statusBarHeight: Int,
        density: Float,
        hasCutout: Boolean,
        topCutout: CutoutRect?,
    ): StripBounds? {
        if (screenWidth <= 0 || screenHeight <= 0 || screenWidth > screenHeight) return null
        val height = max(statusBarHeight, topCutout?.bottom ?: 0)
        if (height <= 0) return null

        if (topCutout == null || topCutout.right <= topCutout.left) {
            // A cutout exists but not at the top (rare): leave the screen alone.
            if (hasCutout) return null
            val width = (FALLBACK_WIDTH_DP * density).roundToInt().coerceAtMost(screenWidth)
            return StripBounds((screenWidth - width) / 2, 0, width, height)
        }

        val pad = (NOTCH_PADDING_DP * density).roundToInt()
        val minWidth = (MIN_WIDTH_DP * density).roundToInt()
        val centre = (topCutout.left + topCutout.right) / 2
        val width = max(topCutout.right - topCutout.left + 2 * pad, minWidth).coerceAtMost(screenWidth)
        val left = (centre - width / 2).coerceIn(0, screenWidth - width)
        return StripBounds(left, 0, width, height)
    }
}
