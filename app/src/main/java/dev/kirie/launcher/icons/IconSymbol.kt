package dev.kirie.launcher.icons

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The symbol of an app icon without its background, [size] × [size] pixels as plain ARGB.
 *
 * [ink] is white and only its opacity counts: the symbol's lighter and darker parts are kept as more
 * and less ink, so a logo of two tones stays readable in one colour. [colours] is the same symbol in
 * its own colours, or null when only the ink is known. Drawn [scale] times as large around
 * ([centreX], [centreY]), symbols of all apps look equally big.
 */
class IconSymbol(
    val size: Int,
    val ink: IntArray,
    val colours: IntArray?,
    val scale: Float = 1f,
    val centreX: Float = size / 2f,
    val centreY: Float = size / 2f,
    /** The whole picture, as there was no telling a symbol from the rest. */
    val whole: Boolean = false,
) {
    companion object {
        /** How much of the icon's width a symbol takes up. */
        private const val FILL = 0.60f

        /**
         * The symbol of a whole icon ([pixels], opaque and reaching to every edge). The background is
         * the colour of a ring near the icon's edge; what differs from it is the symbol. Where the
         * ring has many colours but is plainly the icon's own background layer ([back]), each pixel is
         * compared with that layer instead.
         *
         * Null when there is no telling the two apart: a photo, a pattern, art up to the edge.
         */
        fun of(pixels: IntArray, back: IntArray?, size: Int): IconSymbol? {
            val ring = ring(size)
            val plate = median(pixels, ring)
            val uneven = ring.count { distance(pixels[it], plate) > 0.1f } > ring.size / 4
            val onBack = uneven && back != null && ring.count { distance(pixels[it], back[it]) < 0.05f } > ring.size * 3 / 4
            fun behind(i: Int) = if (onBack) back!![i] else plate

            val far = FloatArray(pixels.size) { distance(pixels[it], behind(it)) }
            val inside = BooleanArray(pixels.size) { radius(it, size) <= 0.97f }
            val peak = percentile(far, inside, 0.98f)
            if (peak < 0.1f) return null
            // On a white or black plate a small difference already belongs to the symbol. On a coloured
            // one it is mostly the long shadow or shine behind it.
            val plain = light(plate) > 0.9f || light(plate) < 0.15f
            val from = min(if (plain) 0.12f else 0.22f, peak * 0.35f)
            val to = min(if (plain) 0.42f else 0.60f, peak * 0.8f)
            val mask = FloatArray(pixels.size) {
                smooth(from, to, far[it]) * (1 - smooth(0.93f, 0.97f, radius(it, size)))
            }
            val covered = mask.sum() / inside.count { it }
            if (covered < 0.015f || covered > 0.8f) return null
            if (ring.count { smooth(from, to, far[it]) > 0.5f } > ring.size * 0.35f) return null
            return build(pixels, mask, size, ::behind, if (light(plate) > 0.9f) null else plate)
        }

        /** The symbol of an icon that is a free shape on nothing: all of it. */
        fun ofShape(pixels: IntArray, size: Int): IconSymbol? {
            val mask = FloatArray(pixels.size) { (pixels[it] ushr 24) / 255f }
            if (mask.sum() / mask.size < 0.01f) return null
            return build(pixels, mask, size, { 0 }, null)
        }

        /** The symbol an app brings for one-colour icons: its opacity is the ink. */
        fun ofInk(pixels: IntArray, size: Int): IconSymbol? {
            val mask = FloatArray(pixels.size) { (pixels[it] ushr 24) / 255f }
            if (mask.sum() / mask.size < 0.01f) return null
            val fit = fit(mask, size) ?: return null
            return IconSymbol(size, IntArray(pixels.size) { white(mask[it]) }, null, fit[0], fit[1], fit[2])
        }

        /** The whole picture as ink, by how much lighter or darker than its edge each part is. */
        fun ofPicture(pixels: IntArray, size: Int): IconSymbol {
            val edge = light(median(pixels, ring(size)))
            val far = FloatArray(pixels.size) { abs(light(pixels[it]) - edge) }
            val most = max(percentile(far, BooleanArray(far.size) { true }, 0.98f), 0.05f)
            return IconSymbol(size, IntArray(pixels.size) { white((far[it] / most).coerceAtMost(1f)) }, null, whole = true)
        }

        private fun build(pixels: IntArray, mask: FloatArray, size: Int, behind: (Int) -> Int, plate: Int?): IconSymbol? {
            val fit = fit(mask, size) ?: return null
            val solid = BooleanArray(mask.size) { mask[it] > 0.8f }
            if (solid.none { it }) return null
            val lights = FloatArray(pixels.size) { light(pixels[it]) }
            val low = percentile(lights, solid, 0.04f)
            val high = percentile(lights, solid, 0.96f)
            val range = max(high - low, 0.001f)
            // 1 is the tone most of the symbol has, whether that is its lighter or its darker one.
            val tone = FloatArray(pixels.size) { ((lights[it] - low) / range).coerceIn(0f, 1f) }
            val flip = percentile(tone, solid, 0.5f) < 0.5f
            if (flip) for (i in tone.indices) tone[i] = 1 - tone[i]
            val depth = min(1f, range / 0.35f) * 0.62f
            val ink = IntArray(pixels.size) { white(mask[it] * (1 - depth * (1 - smooth(0.1f, 0.75f, tone[it])))) }

            // A white symbol on a coloured plate takes the plate's colour along, or nothing of the app's would be left.
            val tint = plate?.takeIf { saturation(it) > 0.1f && meanSaturation(pixels, solid) < 0.12f }?.let(::brightened)
            val colours = IntArray(pixels.size) { i ->
                val m = mask[i]
                if (m < 0.004f) return@IntArray 0
                if (tint != null) {
                    val t = 0.8f + 0.2f * smooth(0f, 0.8f, tone[i])
                    pack(m, red(tint) * t, green(tint) * t, blue(tint) * t)
                } else {
                    val b = behind(i)
                    val alone = plate == null && (b ushr 24) == 0
                    fun out(c: Float, under: Float) = if (alone) c else ((c - (1 - m) * under) / m).coerceIn(0f, 1f)
                    var r = out(red(pixels[i]), red(b))
                    var g = out(green(pixels[i]), green(b))
                    var bl = out(blue(pixels[i]), blue(b))
                    // Dark parts are lifted, since they go on black.
                    val lift = (0.38f - (0.3f * r + 0.59f * g + 0.11f * bl)).coerceAtLeast(0f)
                    r += lift; g += lift; bl += lift
                    pack(m, r, g, bl)
                }
            }
            return IconSymbol(size, ink, colours, fit[0], fit[1], fit[2])
        }

        /** Scale and centre that make the marked part as large as in every other icon. */
        private fun fit(mask: FloatArray, size: Int): FloatArray? {
            var left = size; var top = size; var right = -1; var bottom = -1
            for (y in 0 until size) for (x in 0 until size) if (mask[y * size + x] > 0.5f) {
                left = min(left, x); right = max(right, x); top = min(top, y); bottom = max(bottom, y)
            }
            if (right < 0) return null
            val w = (right - left + 1f) / size
            val h = (bottom - top + 1f) / size
            // Between the longer side and the area, so a wide symbol isn't tiny and a square one not huge.
            val scale = (FILL / (max(w, h) * 0.5f + sqrt(w * h) * 0.5f)).coerceIn(0.6f, 1.5f)
            return floatArrayOf(scale, (left + right + 1) / 2f, (top + bottom + 1) / 2f)
        }

        /** Pixels near the edge of the icon's circle, which every shape shows. */
        internal fun ring(size: Int): IntArray =
            (0 until size * size).filter { radius(it, size) in 0.88f..0.95f }.toIntArray()

        internal fun median(pixels: IntArray, at: IntArray): Int {
            fun middle(shift: Int): Int {
                val counts = IntArray(256)
                for (i in at) counts[(pixels[i] shr shift) and 0xFF]++
                var sum = 0
                for (v in 0..255) { sum += counts[v]; if (sum * 2 >= at.size) return v }
                return 255
            }
            return (0xFF shl 24) or (middle(16) shl 16) or (middle(8) shl 8) or middle(0)
        }

        private fun percentile(values: FloatArray, use: BooleanArray, part: Float): Float {
            val counts = IntArray(1001)
            var n = 0
            for (i in values.indices) if (use[i]) { counts[(values[i].coerceIn(0f, 2f) * 500).toInt()]++; n++ }
            var sum = 0
            for (v in counts.indices) { sum += counts[v]; if (sum >= n * part) return v / 500f }
            return 0f
        }

        private fun meanSaturation(pixels: IntArray, use: BooleanArray): Float {
            var sum = 0f; var n = 0
            for (i in pixels.indices) if (use[i]) { sum += saturation(pixels[i]); n++ }
            return if (n == 0) 0f else sum / n
        }

        /** [colour] bright enough to be read on black. */
        private fun brightened(colour: Int): Int {
            val top = maxOf(red(colour), green(colour), blue(colour), 0.01f)
            var r = red(colour) / top * 0.92f; var g = green(colour) / top * 0.92f; var b = blue(colour) / top * 0.92f
            while (0.3f * r + 0.59f * g + 0.11f * b < 0.5f) { r = min(1f, r + 0.03f); g = min(1f, g + 0.03f); b = min(1f, b + 0.03f) }
            return pack(1f, r, g, b)
        }

        private fun radius(i: Int, size: Int): Float = hypot(i % size + 0.5f - size / 2f, i / size + 0.5f - size / 2f) / (size / 2f)

        private fun red(c: Int) = ((c shr 16) and 0xFF) / 255f
        private fun green(c: Int) = ((c shr 8) and 0xFF) / 255f
        private fun blue(c: Int) = (c and 0xFF) / 255f
        internal fun light(c: Int) = 0.3f * red(c) + 0.59f * green(c) + 0.11f * blue(c)
        private fun saturation(c: Int) = maxOf(red(c), green(c), blue(c)) - minOf(red(c), green(c), blue(c))

        private fun distance(a: Int, b: Int): Float {
            val r = red(a) - red(b); val g = green(a) - green(b); val bl = blue(a) - blue(b)
            return sqrt(r * r + g * g + bl * bl)
        }

        private fun smooth(from: Float, to: Float, x: Float): Float {
            val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
            return t * t * (3 - 2 * t)
        }

        private fun white(alpha: Float): Int = ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or 0xFFFFFF

        private fun pack(a: Float, r: Float, g: Float, b: Float): Int {
            fun part(v: Float) = (v.coerceIn(0f, 1f) * 255).roundToInt()
            return (part(a) shl 24) or (part(r) shl 16) or (part(g) shl 8) or part(b)
        }
    }
}
