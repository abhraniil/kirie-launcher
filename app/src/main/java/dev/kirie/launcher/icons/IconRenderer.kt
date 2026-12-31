package dev.kirie.launcher.icons

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Turns an app's icon drawable into the bitmap Kirie draws, in the chosen icon shape and style
 * (see [IconDress]).
 *
 * - Adaptive icons (Android 8+) are cut to the shape; [IconShape.SYSTEM] keeps the phone's own.
 * - Old icons that fill their picture are cut the same way, and odd shapes are set on a white plate,
 *   when [wrapLegacy][render] is true (not for icon-pack icons, which have their own look).
 * - Every style but the app's own colours takes the symbol out of the icon ([IconSymbol]) and draws
 *   it anew, so it works for all apps and on every Android version. If there is no telling the symbol
 *   from its background, the app's own one-colour symbol is used (Android 13+), and without one the
 *   whole picture in the style's colours.
 */
object IconRenderer {

    /** [onWallpaper] draws see-through styles see-through; elsewhere they get a solid plate. */
    fun render(
        drawable: Drawable,
        sizePx: Int,
        shape: IconShape,
        dress: IconDress = IconDress(),
        wrapLegacy: Boolean = true,
        onWallpaper: Boolean = false,
    ): Bitmap {
        val adaptive = drawable as? AdaptiveIconDrawable
        if (adaptive == null && !wrapLegacy) return drawable.toBitmap(sizePx, sizePx)
        val clip = if (shape == IconShape.SYSTEM) systemPath(adaptive, sizePx) else path(shape, sizePx.toFloat())
        val whole = if (adaptive != null) flatten(adaptive, sizePx) else fullPicture(drawable, sizePx)

        if (dress.look == IconLook.COLOUR) {
            return if (whole != null) cut(whole, clip) else cut(onWhite(drawable, sizePx), clip)
        }
        val symbol = if (whole != null) {
            val pixels = pixelsOf(whole)
            val back = adaptive?.background?.let { pixelsOf(layerBitmap(sizePx, Color.WHITE) { c -> drawLayer(c, it, sizePx) }) }
            IconSymbol.of(pixels, back, sizePx)
                // On black a picture simply stays as it is.
                ?: if (dress.look == IconLook.DARK) return cut(whole, clip)
                else ownSymbol(adaptive, sizePx) ?: IconSymbol.ofPicture(pixels, sizePx)
        } else {
            IconSymbol.ofShape(pixelsOf(drawable.toBitmap(sizePx, sizePx)), sizePx)
                ?: return cut(onWhite(drawable, sizePx), clip)
        }
        return dressed(symbol, dress, sizePx, clip, onWallpaper)
    }

    private fun dressed(symbol: IconSymbol, dress: IconDress, size: Int, clip: Path, onWallpaper: Boolean): Bitmap {
        val s = size.toFloat()
        return when (dress.look) {
            IconLook.CUT -> cutOut(symbol, size, clip)
            IconLook.DARK -> cut(
                layerBitmap(size) { c ->
                    c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, s, 0xFF2A2C30.toInt(), 0xFF1B1C1F.toInt(), Shader.TileMode.CLAMP) })
                    drawSymbol(c, symbol, symbol.colours ?: symbol.ink)
                },
                clip,
            )
            IconLook.GLASS, IconLook.PLAIN, IconLook.LINES -> when {
                !onWallpaper -> plain(symbol, dress, size, clip)
                // A picture without a symbol of its own needs the plate, or it would be a loose square.
                dress.look == IconLook.GLASS || symbol.whole -> glass(symbol, dress.glassInk, size, clip)
                else -> layerBitmap(size) { inShadow(it, inkOf(symbol, dress, size, BARE), dress.glassInk) }
            }
            else -> plain(symbol, dress, size, clip)
        }
    }

    private fun plain(symbol: IconSymbol, dress: IconDress, size: Int, clip: Path): Bitmap =
        cut(layerBitmap(size, dress.plate) { it.drawBitmap(inkOf(symbol, dress, size), 0f, 0f, tinted(dress.ink)) }, clip)

    /** The symbol of [dress]'s style, white: filled, or only its outlines; [scale] times its usual size. */
    private fun inkOf(symbol: IconSymbol, dress: IconDress, size: Int, scale: Float = 1f): Bitmap {
        if (dress.look != IconLook.LINES || symbol.whole) return layerBitmap(size) { drawSymbol(it, symbol, symbol.ink, scale = scale) }
        // Drawn at twice the size, for smooth lines.
        val big = size * 2
        val filled = layerBitmap(big) { c ->
            c.scale(2f, 2f)
            drawSymbol(c, symbol, symbol.ink, scale = scale)
        }
        val alpha = pixelsOf(filled).let { p -> FloatArray(p.size) { (p[it] ushr 24) / 255f } }
        val line = IconOutline.of(alpha, big, width = big * LINE, soft = big * 0.006f)
        val drawn = Bitmap.createBitmap(IntArray(line.size) { ((line[it] * 255).toInt() shl 24) or 0xFFFFFF }, big, big, Bitmap.Config.ARGB_8888)
        return layerBitmap(size) { it.drawBitmap(drawn, null, Rect(0, 0, size, size), Paint(Paint.FILTER_BITMAP_FLAG)) }
    }

    /** Draws [ink] over a soft shadow (a soft light under dark ink), so it can be read on a busy wallpaper. */
    private fun inShadow(canvas: Canvas, ink: Bitmap, colour: Int) {
        val s = ink.width.toFloat()
        val dark = IconSymbol.light(colour) < 0.5f
        val at = IntArray(2)
        val shadow = ink.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(s * 0.03f, BlurMaskFilter.Blur.NORMAL) }, at)
        canvas.drawBitmap(shadow, at[0].toFloat(), at[1] + if (dark) 0f else s * 0.018f, Paint().apply { color = if (dark) white(0.35f) else 0x4D101020 })
        canvas.drawBitmap(ink, 0f, 0f, tinted(colour))
    }

    /** A see-through plate, lighter at the top left, with a fine edge that catches the light at two corners. */
    private fun glass(symbol: IconSymbol, ink: Int, size: Int, clip: Path): Bitmap {
        val s = size.toFloat()
        val dark = IconSymbol.light(ink) < 0.5f
        val (high, low) = if (dark) 0.66f to 0.44f else 0.36f to 0.15f
        val out = cut(
            layerBitmap(size) { c ->
                c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, s * 0.4f, s, white(high), white(low), Shader.TileMode.CLAMP) })
                // In the plate's own outline, as a picture without a symbol goes up to the edge.
                val mark = layerBitmap(size) { drawSymbol(it, symbol, symbol.ink) }
                if (symbol.whole) c.drawBitmap(mark, 0f, 0f, tinted(ink)) else inShadow(c, mark, ink)
            },
            clip,
        )
        val line = s * 0.013f
        val inner = Path(clip).apply { transform(Matrix().apply { setScale(1 - line / s, 1 - line / s, s / 2, s / 2) }) }
        Canvas(out).drawPath(inner, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = line
            shader = LinearGradient(0f, 0f, s, s, intArrayOf(white(0.75f), white(0.12f), white(0.12f), white(0.5f)), floatArrayOf(0f, 0.4f, 0.65f, 1f), Shader.TileMode.CLAMP)
        })
        return out
    }

    /**
     * Paper with the symbol cut out of it. The hole is shaded, so it can be read over any wallpaper,
     * and darker under its upper edge, where the paper's own shadow falls.
     */
    private fun cutOut(symbol: IconSymbol, size: Int, clip: Path): Bitmap {
        val s = size.toFloat()
        val paper = cut(
            layerBitmap(size, PAPER) { drawSymbol(it, symbol, symbol.ink, Color.BLACK, PorterDuff.Mode.DST_OUT) },
            clip,
        )
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // A little smaller than the paper, so none of it shows round the outside.
        val inside = Path(clip).apply { transform(Matrix().apply { setScale(0.97f, 0.97f, s / 2, s / 2) }) }
        canvas.drawPath(inside, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = HOLE })
        canvas.save()
        canvas.clipPath(inside)
        canvas.drawBitmap(paper, 0f, s * 0.018f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = PorterDuffColorFilter(HOLE_SHADOW, PorterDuff.Mode.SRC_IN) })
        canvas.restore()
        canvas.drawBitmap(paper, 0f, 0f, null)
        return out
    }

    /** Draws [pixels] of [symbol] in the middle, as large as every other app's; in [tint] unless that is null. */
    private fun drawSymbol(canvas: Canvas, symbol: IconSymbol, pixels: IntArray, tint: Int? = null, mode: PorterDuff.Mode? = null, scale: Float = 1f) {
        val size = symbol.size
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val place = Matrix().apply {
            setTranslate(-symbol.centreX, -symbol.centreY)
            postScale(symbol.scale * scale, symbol.scale * scale)
            postTranslate(size / 2f, size / 2f)
        }
        canvas.drawBitmap(bitmap, place, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            if (tint != null) colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
            if (mode != null) xfermode = PorterDuffXfermode(mode)
        })
    }

    /** The one-colour symbol the app brings itself, if it does. */
    private fun ownSymbol(icon: AdaptiveIconDrawable?, size: Int): IconSymbol? {
        if (icon == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val mono = icon.monochrome ?: return null
        return IconSymbol.ofInk(pixelsOf(layerBitmap(size) { drawLayer(it, mono, size) }), size)
    }

    private fun flatten(icon: AdaptiveIconDrawable, size: Int): Bitmap = layerBitmap(size, Color.WHITE) {
        drawLayer(it, icon.background, size)
        drawLayer(it, icon.foreground, size)
    }

    /**
     * An old icon that is a plate of its own (its ring is filled), enlarged to its edges, with the
     * plate's colour in the corners it leaves empty. Null for odd shapes.
     */
    private fun fullPicture(drawable: Drawable, size: Int): Bitmap? {
        val bitmap = drawable.toBitmap(size, size)
        val pixels = pixelsOf(bitmap)
        var left = size; var top = size; var right = -1; var bottom = -1
        for (y in 0 until size) for (x in 0 until size) if ((pixels[y * size + x] ushr 24) > 200) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        val w = right - left + 1
        val h = bottom - top + 1
        if (w < size / 3 || h < size / 3 || abs(w - h) > size * 0.12f) return null
        // Past the soft edge, which would show as a pale line.
        val trim = (minOf(w, h) * 0.02f).toInt()
        val from = Rect(left + trim, top + trim, right + 1 - trim, bottom + 1 - trim)
        val filled = layerBitmap(size) { it.drawBitmap(bitmap, from, Rect(0, 0, size, size), Paint(Paint.FILTER_BITMAP_FLAG)) }
        val whole = pixelsOf(filled)
        val ring = IconSymbol.ring(size)
        if (ring.count { (whole[it] ushr 24) > 230 } < ring.size * 0.94f) return null
        val plate = IconSymbol.median(whole, ring)
        return layerBitmap(size, plate) { it.drawBitmap(filled, 0f, 0f, null) }
    }

    /** Adaptive layers are 108 dp with the middle 72 dp visible: draw them a quarter larger on each side. */
    private fun drawLayer(canvas: Canvas, layer: Drawable?, size: Int) {
        layer ?: return
        val pad = size / 4
        layer.setBounds(-pad, -pad, size + pad, size + pad)
        layer.draw(canvas)
    }

    private fun onWhite(drawable: Drawable, size: Int): Bitmap = layerBitmap(size, Color.WHITE) {
        val inner = (size * 0.7f).toInt()
        val offset = (size - inner) / 2f
        it.drawBitmap(drawable.toBitmap(inner, inner), offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private inline fun layerBitmap(size: Int, fill: Int = Color.TRANSPARENT, draw: (Canvas) -> Unit): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (fill != Color.TRANSPARENT) out.eraseColor(fill)
        draw(Canvas(out))
        return out
    }

    private fun pixelsOf(bitmap: Bitmap): IntArray {
        val soft = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
        return IntArray(soft.width * soft.height).also { soft.getPixels(it, 0, soft.width, 0, 0, soft.width, soft.height) }
    }

    /** [picture] in the outline [clip], with a smooth edge (a clipped canvas has a jagged one). */
    private fun cut(picture: Bitmap, clip: Path): Bitmap = layerBitmap(picture.width) {
        it.drawPath(clip, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        })
    }

    private fun tinted(colour: Int) = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN) }

    private fun white(alpha: Float) = Color.argb((alpha * 255).toInt(), 255, 255, 255)

    /** How much larger a symbol without a plate is, and how wide a line is, as a part of the icon. */
    private const val BARE = 1.3f
    private const val LINE = 0.024f

    private const val PAPER = 0xFFFBFAF8.toInt()
    private const val HOLE = 0x9416141E.toInt()
    private const val HOLE_SHADOW = 0x66000000

    /** The phone's own outline. Old icons have none of their own to ask, so it is taken from an empty one. */
    private fun systemPath(icon: AdaptiveIconDrawable?, size: Int): Path {
        val mask = Path((icon ?: AdaptiveIconDrawable(null, null)).iconMask)
        // iconMask is in a 100 × 100 box.
        val m = Matrix().apply { setScale(size / 100f, size / 100f) }
        mask.transform(m)
        return mask
    }

    /** A polygon with [corners] given as parts of [size], each rounded off by [round] of its sides. */
    private fun Path.softPolygon(corners: List<Pair<Float, Float>>, size: Float, round: Float) {
        fun between(a: Pair<Float, Float>, b: Pair<Float, Float>, t: Float) =
            (a.first + (b.first - a.first) * t) * size to (a.second + (b.second - a.second) * t) * size
        corners.forEachIndexed { i, corner ->
            val before = corners[(i + corners.size - 1) % corners.size]
            val after = corners[(i + 1) % corners.size]
            val start = between(corner, before, round)
            val end = between(corner, after, round)
            if (i == 0) moveTo(start.first, start.second) else lineTo(start.first, start.second)
            quadTo(corner.first * size, corner.second * size, end.first, end.second)
        }
        close()
    }

    /** The outline of [shape] in a [size] × [size] box. */
    fun path(shape: IconShape, size: Float): Path = Path().apply {
        val r = RectF(0f, 0f, size, size)
        when (shape) {
            IconShape.SYSTEM, IconShape.CIRCLE -> addOval(r, Path.Direction.CW)
            IconShape.SQUIRCLE -> {
                val half = size / 2
                val steps = 96
                for (i in 0..steps) {
                    val t = 2 * Math.PI * i / steps
                    val c = cos(t)
                    val s = sin(t)
                    // Superellipse |x|^4 + |y|^4 = 1.
                    val x = half + half * sign(c) * abs(c).pow(0.5)
                    val y = half + half * sign(s) * abs(s).pow(0.5)
                    if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
                }
                close()
            }
            IconShape.ROUNDED -> addRoundRect(r, size * 0.24f, size * 0.24f, Path.Direction.CW)
            IconShape.SQUARE -> addRoundRect(r, size * 0.06f, size * 0.06f, Path.Direction.CW)
            IconShape.TEARDROP -> {
                val big = size / 2
                val small = size * 0.12f
                addRoundRect(r, floatArrayOf(big, big, big, big, small, small, big, big), Path.Direction.CW)
            }
            IconShape.HEXAGON -> softPolygon(
                listOf(0.5f to 0f, 0.95f to 0.25f, 0.95f to 0.75f, 0.5f to 1f, 0.05f to 0.75f, 0.05f to 0.25f), size, 0.16f,
            )
            IconShape.DIAMOND -> softPolygon(listOf(0.5f to 0f, 1f to 0.5f, 0.5f to 1f, 0f to 0.5f), size, 0.28f)
            IconShape.PEBBLE -> {
                moveTo(size * 0.52f, 0f)
                cubicTo(size * 0.86f, 0f, size, size * 0.2f, size, size * 0.5f)
                cubicTo(size, size * 0.86f, size * 0.76f, size, size * 0.46f, size)
                cubicTo(size * 0.14f, size, 0f, size * 0.82f, 0f, size * 0.54f)
                cubicTo(0f, size * 0.18f, size * 0.2f, 0f, size * 0.52f, 0f)
                close()
            }
            IconShape.FLOWER -> {
                val half = size / 2
                val steps = 144
                for (i in 0..steps) {
                    val t = 2 * Math.PI * i / steps
                    // Eight shallow petals.
                    val radius = half * (0.93 + 0.07 * cos(8 * t))
                    val x = (half + radius * cos(t)).toFloat()
                    val y = (half + radius * sin(t)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
    }
}
