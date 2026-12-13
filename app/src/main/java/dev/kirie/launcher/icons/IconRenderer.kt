package dev.kirie.launcher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.IconShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Colours of themed (monochrome) icons: a paper plate with ink on it. */
data class ThemedPalette(val plate: Int, val ink: Int) {
    companion object {
        val Light = ThemedPalette(plate = 0xFFF1EADD.toInt(), ink = 0xFF2F3D43.toInt())
        val Dark = ThemedPalette(plate = 0xFF2B2622.toInt(), ink = 0xFFE9DFCF.toInt())
    }
}

/**
 * Turns an app's icon drawable into the bitmap Kirie draws, applying the chosen icon shape
 * and themed (monochrome) style.
 *
 * - Adaptive icons (Android 8+) are re-cut to the shape; [IconShape.SYSTEM] keeps the phone's own.
 * - Themed icons use the app's monochrome layer (Android 13+) in ink on a paper plate. Apps
 *   without one keep their colour icon, as on Pixel phones.
 * - Old square or odd-shaped icons are set on a white plate of the chosen shape, when
 *   [wrapLegacy] is true (not for icon-pack icons, which have their own look).
 */
object IconRenderer {

    fun render(
        drawable: Drawable,
        sizePx: Int,
        shape: IconShape,
        themed: ThemedPalette?,
        wrapLegacy: Boolean,
    ): Bitmap {
        val adaptive = drawable as? AdaptiveIconDrawable
        if (themed != null && adaptive != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            adaptive.monochrome?.let { mono -> return renderThemed(adaptive, mono, sizePx, shape, themed) }
        }
        if (adaptive != null) {
            if (shape == IconShape.SYSTEM) return drawable.toBitmap(sizePx, sizePx)
            return renderAdaptive(adaptive, sizePx, shape)
        }
        if (wrapLegacy && shape != IconShape.SYSTEM) return wrap(drawable, sizePx, shape)
        return drawable.toBitmap(sizePx, sizePx)
    }

    private fun renderAdaptive(icon: AdaptiveIconDrawable, size: Int, shape: IconShape): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.clipPath(path(shape, size.toFloat()))
        drawLayer(canvas, icon.background, size)
        drawLayer(canvas, icon.foreground, size)
        return out
    }

    private fun renderThemed(icon: AdaptiveIconDrawable, mono: Drawable, size: Int, shape: IconShape, palette: ThemedPalette): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val clip = if (shape == IconShape.SYSTEM) systemPath(icon, size) else path(shape, size.toFloat())
        canvas.clipPath(clip)
        canvas.drawColor(palette.plate)
        val tinted = mono.mutate()
        tinted.colorFilter = PorterDuffColorFilter(palette.ink, PorterDuff.Mode.SRC_IN)
        drawLayer(canvas, tinted, size)
        return out
    }

    /** Adaptive layers are 108 dp with the middle 72 dp visible: draw them a quarter larger on each side. */
    private fun drawLayer(canvas: Canvas, layer: Drawable?, size: Int) {
        layer ?: return
        val pad = size / 4
        layer.setBounds(-pad, -pad, size + pad, size + pad)
        layer.draw(canvas)
    }

    private fun wrap(drawable: Drawable, size: Int, shape: IconShape): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.clipPath(path(shape, size.toFloat()))
        canvas.drawColor(Color.WHITE)
        val inner = (size * 0.7f).toInt()
        val offset = (size - inner) / 2f
        canvas.drawBitmap(drawable.toBitmap(inner, inner), offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun systemPath(icon: AdaptiveIconDrawable, size: Int): Path {
        val mask = Path(icon.iconMask)
        // iconMask is in a 100 × 100 box.
        val m = Matrix().apply { setScale(size / 100f, size / 100f) }
        mask.transform(m)
        return mask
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
        }
    }
}
