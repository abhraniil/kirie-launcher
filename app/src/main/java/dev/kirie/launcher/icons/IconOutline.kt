package dev.kirie.launcher.icons

import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Turns a filled symbol into a drawing of its outlines: a line of even width along the inside of every edge. */
internal object IconOutline {
    /** From here on a part counts as filled, so the pale parts of a symbol belong to it too. */
    private const val FILLED = 0.3f

    /**
     * [alpha] is the opacity of a [size] × [size] picture; the result is that of its outline, [width]
     * pixels wide. [soft] is how far edges are smoothed first, against steps and specks in the picture.
     */
    fun of(alpha: FloatArray, size: Int, width: Float, soft: Float): FloatArray {
        val smooth = blurred(alpha, size, soft)
        val far = distanceInside(BooleanArray(alpha.size) { smooth[it] > FILLED }, size)
        return FloatArray(alpha.size) { if (far[it] == 0f) 0f else (width + 0.5f - far[it]).coerceIn(0f, 1f) }
    }

    private fun blurred(from: FloatArray, size: Int, sigma: Float): FloatArray {
        val reach = (sigma * 2.5f).roundToInt().coerceAtLeast(1)
        val weights = FloatArray(reach * 2 + 1) { val d = it - reach; exp(-d * d / (2 * sigma * sigma)) }
        val sum = weights.sum()
        fun pass(input: FloatArray, step: Int, other: Int) = FloatArray(input.size).also { out ->
            for (line in 0 until size) for (i in 0 until size) {
                var v = 0f
                for (k in -reach..reach) if (i + k in 0 until size) v += input[line * other + (i + k) * step] * weights[k + reach]
                out[line * other + i * step] = v / sum
            }
        }
        return pass(pass(from, 1, size), size, 1)
    }

    /** How far each filled pixel is from the nearest empty one; past the picture's edge all is empty. */
    private fun distanceInside(filled: BooleanArray, size: Int): FloatArray {
        // Squared distances, first along columns, then along rows (Felzenszwalb and Huttenlocher).
        val n = size + 2
        val grid = FloatArray(n * n)
        for (y in 0 until size) for (x in 0 until size) if (filled[y * size + x]) grid[(y + 1) * n + x + 1] = FAR
        val line = FloatArray(n)
        val out = FloatArray(n)
        val at = IntArray(n)
        val from = FloatArray(n + 1)
        fun pass() {
            var k = 0
            at[0] = 0
            from[0] = -FAR
            from[1] = FAR
            for (q in 1 until n) {
                var s: Float
                while (true) {
                    val p = at[k]
                    s = ((line[q] + q * q) - (line[p] + p * p)) / (2f * (q - p))
                    if (s <= from[k] && k > 0) k-- else break
                }
                k++
                at[k] = q
                from[k] = s
                from[k + 1] = FAR
            }
            k = 0
            for (q in 0 until n) {
                while (from[k + 1] < q) k++
                val d = q - at[k]
                out[q] = d * d + line[at[k]]
            }
        }
        for (x in 0 until n) {
            for (y in 0 until n) line[y] = grid[y * n + x]
            pass()
            for (y in 0 until n) grid[y * n + x] = out[y]
        }
        for (y in 0 until n) {
            for (x in 0 until n) line[x] = grid[y * n + x]
            pass()
            for (x in 0 until n) grid[y * n + x] = out[x]
        }
        return FloatArray(size * size) { sqrt(grid[(it / size + 1) * n + it % size + 1]) }
    }

    private const val FAR = 1e7f
}
