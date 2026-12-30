package dev.kirie.launcher.system

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.view.WindowManager
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Sets a photo as the wallpaper without Android's zoom.
 *
 * Why wallpapers look zoomed: Android always scales a wallpaper until it covers the screen, and
 * when the image is wider than the screen it keeps the extra width for parallax (scrolling
 * between pages), so the photo ends up enlarged and its sides cut off. A photo set from a gallery
 * or chat app usually goes through a fixed crop with no say in that.
 *
 * Kirie avoids all of it by doing the framing itself: it draws the photo, framed the way the user
 * chose, onto a bitmap of exactly the screen's size and hands that to Android. An image that is
 * already the screen's shape and size has nothing to crop, no extra width for parallax and no
 * reason to be scaled. On top of that, Android 11+ shows the wallpaper about 10% zoomed in on
 * the home screen (see [systemZoom]); Kirie draws the picture that much smaller so it still shows
 * exactly as previewed.
 */
object WallpaperSetter {

    /** How the photo fills the screen. */
    enum class Mode {
        /** Covers the screen; the user pinches and drags to choose the part that shows. */
        FILL,
        /** The whole photo, centred, on a soft blurred copy of itself (or black). */
        FIT,
    }

    enum class Backdrop { BLUR, BLACK }

    /**
     * The framing chosen in the editor, independent of screen size: [zoom] multiplies the
     * "just covers the screen" scale (1 = no zoom), and [panX]/[panY] move the photo's centre
     * away from the screen's centre, as a fraction of the screen's width and height.
     */
    data class Framing(
        val mode: Mode = Mode.FILL,
        val zoom: Float = 1f,
        val panX: Float = 0f,
        val panY: Float = 0f,
        val backdrop: Backdrop = Backdrop.BLUR,
    )

    /**
     * The screen's full size in pixels: the wallpaper's size. In portrait on a phone, however it is
     * held; on a large screen (tablet, unfolded foldable) the way it is held now, as Android 16+
     * lets the app turn there and the wallpaper has to match what is previewed.
     */
    fun screenSize(context: Context): Point {
        val wm = context.getSystemService(WindowManager::class.java)
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val p = Point()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealSize(p)
            p.x to p.y
        }
        val large = context.resources.configuration.smallestScreenWidthDp >= 600
        return if (large) Point(w, h) else Point(min(w, h), max(w, h))
    }

    /**
     * How much to shrink a [width]×[height] photo while decoding: by halves until its long side
     * is at most [limit] and it takes no more than [MAX_PHOTO_BYTES]. Android refuses to draw a
     * bitmap of about 100 MB or more, which a full 50 MP photo is.
     */
    internal fun sampleSize(width: Int, height: Int, limit: Int): Int {
        var sample = 1
        while (max(width, height) / sample > limit ||
            4L * (width / sample) * (height / sample) > MAX_PHOTO_BYTES
        ) sample *= 2
        return sample
    }

    private const val MAX_PHOTO_BYTES = 90L * 1024 * 1024

    /**
     * Loads [uri] upright (EXIF rotation applied) as a software bitmap, sampled down so its
     * long side is at most twice [maxSide]: plenty for zooming in, without huge memory.
     */
    fun load(context: Context, uri: Uri, maxSide: Int): Bitmap {
        val limit = maxSide * 2
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Drawn onto a software canvas later, so it must not be a hardware bitmap.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height, limit))
            }
        }
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, limit)
        val decoded = resolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Not an image")
        val orientation = runCatching {
            resolver.openInputStream(uri)!!.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        if (degrees == 0) return decoded
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
    }

    /** Where the photo lands on a [w]×[h] screen with [framing]. Shared by preview and render. */
    fun photoRect(photoW: Int, photoH: Int, w: Float, h: Float, framing: Framing): RectF {
        val cover = max(w / photoW, h / photoH)
        val scale = when (framing.mode) {
            Mode.FILL -> cover * framing.zoom
            Mode.FIT -> min(w / photoW, h / photoH)
        }
        val pw = photoW * scale
        val ph = photoH * scale
        val (dx, dy) = if (framing.mode == Mode.FILL) clampPan(framing, pw, ph, w, h) else 0f to 0f
        val left = (w - pw) / 2 + dx
        val top = (h - ph) / 2 + dy
        return RectF(left, top, left + pw, top + ph)
    }

    /** The pan in pixels, clamped so the photo always covers the screen (no empty edges). */
    private fun clampPan(framing: Framing, pw: Float, ph: Float, w: Float, h: Float): Pair<Float, Float> {
        val maxX = max(0f, (pw - w) / 2)
        val maxY = max(0f, (ph - h) / 2)
        return (framing.panX * w).coerceIn(-maxX, maxX) to (framing.panY * h).coerceIn(-maxY, maxY)
    }

    /** [framing] with its pan clamped for a [w]×[h] screen, so dragging past an edge stops there. */
    fun clamped(photoW: Int, photoH: Int, w: Float, h: Float, framing: Framing): Framing {
        val r = photoRect(photoW, photoH, w, h, framing)
        return framing.copy(panX = (r.centerX() - w / 2) / w, panY = (r.centerY() - h / 2) / h)
    }

    /** A tiny copy of [photo]; drawn stretched with filtering it reads as a soft blur. */
    fun blurSeed(photo: Bitmap): Bitmap {
        val s = 24f / max(photo.width, photo.height)
        return Bitmap.createScaledBitmap(photo, max(1, (photo.width * s).roundToInt()), max(1, (photo.height * s).roundToInt()), true)
    }

    /**
     * Draws the final wallpaper: [photo] framed by [framing] on a [w]×[h] bitmap.
     *
     * [systemZoom] undoes Android's own wallpaper zoom (see [systemZoom]): the framed picture is
     * drawn that much smaller around the centre, so once Android enlarges the wallpaper it lands
     * exactly where the preview showed it. The ring around it, only seen while Android zooms the
     * wallpaper out (pulling down the shade, opening recents), continues the photo or its blur.
     */
    fun render(photo: Bitmap, w: Int, h: Int, framing: Framing, systemZoom: Float = 1f): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.BLACK)
        if (framing.mode == Mode.FILL || framing.backdrop == Backdrop.BLUR) {
            val seed = blurSeed(photo)
            // Two passes of upscaling smooth out the blocks of the tiny seed.
            val mid = Bitmap.createScaledBitmap(seed, seed.width * 4, seed.height * 4, true)
            canvas.drawBitmap(mid, null, photoRect(mid.width, mid.height, w.toFloat(), h.toFloat(), Framing()), paint)
            canvas.drawColor(BACKDROP_DIM)
        }
        canvas.save()
        canvas.scale(1f / systemZoom, 1f / systemZoom, w / 2f, h / 2f)
        if (framing.mode == Mode.FIT && framing.backdrop == Backdrop.BLACK && systemZoom > 1f) {
            // Black backdrop: the shrunken screen area is black too, not the blur.
            canvas.drawColor(Color.BLACK)
        }
        canvas.drawBitmap(photo, null, photoRect(photo.width, photo.height, w.toFloat(), h.toFloat(), framing), paint)
        canvas.restore()
        return out
    }

    /**
     * How much Android enlarges the image wallpaper on the home screen. Since Android 11 the
     * system wallpaper sits zoomed in (by `config_wallpaperMaxScale`, 1.1 on stock Android) and
     * zooms out as the shade or recents open. A launcher can only change that through a hidden
     * API, so Kirie instead reads the phone's value and draws the wallpaper smaller to match.
     */
    fun systemZoom(): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 1f
        val res = android.content.res.Resources.getSystem()
        @SuppressLint("DiscouragedApi")
        val id = res.getIdentifier("config_wallpaperMaxScale", "dimen", "android")
        if (id == 0) return 1f
        return runCatching { res.getFloat(id) }.getOrDefault(1f).coerceIn(1f, 1.5f)
    }

    /** Sets [bitmap] (already exactly screen-sized) on the home screen, lock screen or both. */
    fun apply(context: Context, bitmap: Bitmap, home: Boolean, lock: Boolean) {
        val which = (if (home) WallpaperManager.FLAG_SYSTEM else 0) or (if (lock) WallpaperManager.FLAG_LOCK else 0)
        WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, which)
    }

    /**
     * Keeps the wallpaper centred and still behind Kirie's home screen. Kirie never scrolls the
     * wallpaper between pages (scrolling needs a wider, more zoomed image), so it tells Android so
     * explicitly instead of relying on each phone's default.
     */
    fun holdCentred(context: Context, windowToken: IBinder?) {
        if (windowToken == null) return
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            wm.setWallpaperOffsetSteps(0f, 0f)
            wm.setWallpaperOffsets(windowToken, 0.5f, 0.5f)
        }
    }

    /** Darkens the blurred backdrop a little so the photo stands out. */
    const val BACKDROP_DIM = 0x40000000
}
