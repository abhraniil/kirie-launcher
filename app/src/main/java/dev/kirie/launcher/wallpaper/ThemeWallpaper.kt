package dev.kirie.launcher.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.max

/**
 * The wallpapers of the themes. Kirie draws them itself, sharp at any screen size, so nothing is
 * downloaded or shipped as a picture. All are drawn in a box of 300 × 640 that covers the screen.
 *
 * [accent] stands for the colour Android will take from it, for pictures of a theme before its
 * wallpaper is set; [light] is true where names and symbols on it have to be dark.
 */
enum class ThemeWallpaper(val accent: Int, val light: Boolean = false) {
    PAPER(0xFF6D6A66.toInt()),
    WHITE(0xFF5F6368.toInt(), light = true),
    BLACK(0xFF8D9196.toInt()),
    SEA(0xFF2F7F98.toInt()),
    SAND(0xFFA9764F.toInt(), light = true),
    NIGHT(0xFF5A6580.toInt());

    fun draw(width: Int, height: Int): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = max(width / BOX_WIDTH, height / BOX_HEIGHT)
        canvas.translate((width - BOX_WIDTH * scale) / 2, (height - BOX_HEIGHT * scale) / 2)
        canvas.scale(scale, scale)
        with(canvas) {
            when (this@ThemeWallpaper) {
                PAPER -> paper(scale)
                WHITE -> white()
                BLACK -> black()
                SEA -> sea()
                SAND -> sand()
                NIGHT -> night()
            }
        }
        return out
    }

    /** Sheets of grey paper on each other, each with its shadow on the one behind, and one red sun. */
    private fun Canvas.paper(scale: Float) {
        drawColor(0xFF96938F.toInt())
        // Shadows are not scaled with the canvas.
        fun sheet(colour: Long) = fill(colour).apply { setShadowLayer(7f * scale, 0f, -2.5f * scale, 0x4D000000) }
        drawCircle(246f, 112f, 34f, sheet(0xFFD2583F))
        drawPath(hill(250f) { quadTo(70f, 200f, 140f, 240f); quadTo(210f, 280f, 300f, 210f) }, sheet(0xFF827F7C))
        drawPath(hill(330f) { quadTo(90f, 360f, 170f, 310f); quadTo(250f, 260f, 300f, 330f) }, sheet(0xFF6A6867))
        drawPath(hill(440f) { quadTo(60f, 390f, 150f, 430f); quadTo(240f, 470f, 300f, 410f) }, sheet(0xFF545456))
        drawPath(hill(540f) { quadTo(110f, 566f, 190f, 524f); quadTo(270f, 482f, 300f, 534f) }, sheet(0xFF303135))
    }

    private fun Canvas.white() {
        drawPaint(blend(0f, 0f, 150f, 640f, 0xFFFBFBFC, 0xFFDFE0E3))
        drawCircle(250f, 560f, 250f, blend(0f, 310f, 0f, 810f, 0xFFD3D5D9, 0xFFF1F2F4))
        drawCircle(285f, 640f, 190f, fill(0xBFFAFAFB))
    }

    private fun Canvas.black() {
        drawColor(0xFF0E0F11.toInt())
        drawCircle(40f, 600f, 330f, blend(370f, 270f, 73f, 567f, 0xFF25272A, 0xFF121315))
        drawCircle(10f, 660f, 300f, fill(0xFF121316))
    }

    /** Soft lights in deep water. */
    private fun Canvas.sea() {
        drawPaint(Paint(FLAGS).apply {
            shader = LinearGradient(0f, 0f, 210f, 640f, intArrayOf(0xFF0F3A55.toInt(), 0xFF2F7F98.toInt(), 0xFF0C2C44.toInt()), null, Shader.TileMode.CLAMP)
        })
        glow(250f, 130f, 190f, 0.55f, -24f, 0x80D8B08C)
        glow(70f, 400f, 210f, 0.75f, -28f, 0xBF8FD0CF)
        glow(270f, 330f, 170f, 0.6f, -20f, 0x808FD0CF)
        glow(50f, 600f, 170f, 1f, 0f, 0xB31B5F86)
    }

    private fun Canvas.sand() {
        drawPaint(blend(0f, 0f, 0f, 640f, 0xFFEAD9C8, 0xFFD9B896))
        drawPath(hill(330f) { cubicTo(90f, 250f, 150f, 300f, 190f, 260f); cubicTo(230f, 220f, 270f, 200f, 300f, 210f) }, fill(0xFFD3AA84))
        drawPath(Path().apply {
            moveTo(190f, 260f); cubicTo(160f, 340f, 230f, 420f, 120f, 640f)
            // Past the box, for screens that are longer or wider than it.
            lineTo(120f, 1000f); lineTo(700f, 1000f); lineTo(700f, 210f); lineTo(300f, 210f)
            cubicTo(270f, 200f, 230f, 220f, 190f, 260f); close()
        }, blend(120f, 210f, 300f, 640f, 0xFFC99B72, 0xFFA9764F))
        drawPath(hill(520f) { cubicTo(100f, 450f, 180f, 520f, 300f, 440f) }, fill(0xFF8D5F41))
    }

    private fun Canvas.night() {
        drawPaint(blend(0f, 0f, 0f, 640f, 0xFF15171D, 0xFF3A4050))
        drawPath(hill(460f) { cubicTo(60f, 380f, 80f, 440f, 120f, 420f); cubicTo(165f, 398f, 200f, 300f, 300f, 450f) }, fill(0xFF262A35))
        drawPath(hill(545f) { cubicTo(80f, 440f, 130f, 530f, 175f, 505f); cubicTo(225f, 478f, 250f, 450f, 300f, 510f) }, fill(0xFF191B22))
    }

    /** Everything under a line that starts at the left edge at [start]. */
    private fun hill(start: Float, line: Path.() -> Unit) = Path().apply {
        moveTo(-400f, start)
        lineTo(0f, start)
        line()
        // On to the right on the same level, for screens wider than the box.
        rLineTo(400f, 0f)
        lineTo(700f, 1000f)
        lineTo(-400f, 1000f)
        close()
    }

    private fun Canvas.glow(x: Float, y: Float, radius: Float, flat: Float, turn: Float, colour: Long) {
        save()
        translate(x, y)
        rotate(turn)
        scale(1f, flat)
        val c = colour.toInt()
        // Three steps, so the light fades out without a visible edge.
        val shades = intArrayOf(c, (((c ushr 24) * 45 / 100) shl 24) or (c and 0xFFFFFF), c and 0xFFFFFF)
        drawCircle(0f, 0f, radius, Paint(FLAGS).apply { shader = RadialGradient(0f, 0f, radius, shades, floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP) })
        restore()
    }

    private fun fill(colour: Long) = Paint(FLAGS).apply { color = colour.toInt() }

    private fun blend(x0: Float, y0: Float, x1: Float, y1: Float, from: Long, to: Long) =
        Paint(FLAGS).apply { shader = LinearGradient(x0, y0, x1, y1, from.toInt(), to.toInt(), Shader.TileMode.CLAMP) }

    private companion object {
        const val BOX_WIDTH = 300f
        const val BOX_HEIGHT = 640f
        const val FLAGS = Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG
    }
}
