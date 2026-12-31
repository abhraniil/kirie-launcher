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
    NIGHT(0xFF5A6580.toInt()),
    // Those of the starter looks.
    DUSK(0xFF6C5C9E.toInt()),
    CITRUS(0xFFB08A2C.toInt(), light = true),
    SKYLAND(0xFF3F8FB8.toInt()),
    TRAIL(0xFF2F5F9E.toInt()),
    PINE(0xFF4E7258.toInt()),
    SLATE(0xFFB4536B.toInt());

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
                DUSK -> dusk()
                CITRUS -> citrus()
                SKYLAND -> skyland()
                TRAIL -> trail()
                PINE -> pine()
                SLATE -> slate()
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

    /** A violet evening: a low moon over ranges of mountains, each nearer one darker. */
    private fun Canvas.dusk() {
        drawPaint(Paint(FLAGS).apply {
            shader = LinearGradient(0f, 0f, 0f, 460f, intArrayOf(0xFF2F2C55.toInt(), 0xFF76679C.toInt(), 0xFFEBC9BC.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
        val star = fill(0x99FFFFFF)
        listOf(22f to 40f, 74f to 96f, 131f to 28f, 188f to 70f, 252f to 22f, 278f to 118f, 40f to 160f, 224f to 142f, 108f to 134f)
            .forEachIndexed { i, (x, y) -> drawCircle(x, y, if (i % 3 == 0) 1.3f else 0.8f, star) }
        glow(232f, 232f, 90f, 1f, 0f, 0x66FFE9D6)
        drawCircle(232f, 232f, 30f, fill(0xFFF8E3D2))
        drawPath(hill(370f) { lineTo(40f, 326f); lineTo(78f, 358f); lineTo(128f, 300f); lineTo(176f, 352f); lineTo(226f, 318f); lineTo(266f, 346f); lineTo(300f, 322f) }, fill(0xFFB7A0BE))
        drawPath(hill(420f) { quadTo(30f, 396f, 62f, 372f); lineTo(104f, 414f); lineTo(152f, 368f); lineTo(206f, 424f); lineTo(252f, 386f); lineTo(300f, 418f) }, fill(0xFF8B7AA8))
        drawPath(hill(474f) { lineTo(52f, 440f); lineTo(96f, 472f); lineTo(146f, 432f); lineTo(190f, 476f); lineTo(244f, 446f); lineTo(300f, 484f) }, fill(0xFF625689))
        drawPath(hill(548f) { quadTo(46f, 496f, 92f, 528f); quadTo(150f, 566f, 204f, 512f); quadTo(252f, 484f, 300f, 530f) }, fill(0xFF3D355F))
        drawPath(hill(606f) { quadTo(80f, 570f, 160f, 600f); quadTo(240f, 626f, 300f, 590f) }, fill(0xFF2A2444))
    }

    /** Soft washes of green, gold and coral that run into each other. */
    private fun Canvas.citrus() {
        drawColor(0xFFD9B455.toInt())
        glow(30f, 70f, 260f, 1f, 0f, 0xFF6FA983)
        glow(300f, 30f, 230f, 1f, 0f, 0xFFDF7650)
        glow(290f, 420f, 220f, 1.2f, 0f, 0xE6E5A45C)
        glow(120f, 560f, 240f, 0.9f, -20f, 0xFF4F9A7A)
        glow(10f, 330f, 170f, 1f, 0f, 0xB3CBCB76)
    }

    /** An island of blocks adrift in a blue sky, with a lookout hut, trees and a small fall of water. */
    private fun Canvas.skyland() {
        drawPaint(blend(0f, 0f, 0f, 640f, 0xFF4F9BD9, 0xFFCDEBF7))
        fun cloud(x: Float, y: Float, u: Float) {
            val paint = fill(0xE6FFFFFF)
            drawRect(x, y, x + 6 * u, y + 2 * u, paint)
            drawRect(x + u, y - u, x + 4 * u, y, paint)
            drawRect(x + 4 * u, y + 2 * u, x + 8 * u, y + 3 * u, fill(0xB3FFFFFF))
        }
        cloud(18f, 230f, 9f); cloud(206f, 178f, 7f); cloud(226f, 562f, 11f); cloud(-10f, 588f, 13f)

        // Blocks on a grid seen corner on: x to the lower right, y to the lower left, z up.
        fun block(x: Int, y: Int, z: Int, top: Long, side: Long, dark: Long, ox: Float = 138f, oy: Float = 402f, u: Float = 13f) {
            val cx = ox + (x - y) * u
            val cy = oy + (x + y) * u / 2 - z * u
            fun face(colour: Long, vararg p: Float) = drawPath(Path().apply {
                moveTo(p[0], p[1])
                for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
                close()
            }, fill(colour))
            face(top, cx, cy - u, cx + u, cy - u / 2, cx, cy, cx - u, cy - u / 2)
            face(side, cx - u, cy - u / 2, cx, cy, cx, cy + u, cx - u, cy + u / 2)
            face(dark, cx, cy, cx + u, cy - u / 2, cx + u, cy + u / 2, cx, cy + u)
        }
        fun grass(x: Int, y: Int, z: Int) = block(x, y, z, 0xFF7FCB5A, 0xFF9A6B43, 0xFF7C5233)
        fun earth(x: Int, y: Int, z: Int) = block(x, y, z, 0xFFA9774C, 0xFF9A6B43, 0xFF7C5233)
        fun stone(x: Int, y: Int, z: Int) = block(x, y, z, 0xFFA7AFB8, 0xFF8B939D, 0xFF6E7681)
        fun leaves(x: Int, y: Int, z: Int) = block(x, y, z, 0xFF4FA65A, 0xFF3C8A49, 0xFF2F7040)
        fun blossom(x: Int, y: Int, z: Int) = block(x, y, z, 0xFFF4B9D0, 0xFFE797B8, 0xFFCE7BA0)

        // Drawn from the bottom up and from back to front.
        for ((z, reach) in listOf(-5 to 1, -4 to 2, -3 to 3)) for (x in -reach..reach) for (y in -reach..reach) if (x * x + y * y <= reach * reach) stone(x, y, z)
        for (z in -2..-1) for (x in -4..4) for (y in -4..4) if (x * x + y * y <= (if (z == -2) 12 else 19)) earth(x, y, z)
        for (x in -5..5) for (y in -5..5) if (x * x + y * y <= 27) {
            if (x in 0..2 && y in 1..3) block(x, y, 0, 0xFF6FC3EA, 0xFF9A6B43, 0xFF7C5233) else grass(x, y, 0)
        }
        // The fall from the pond over the edge.
        for (z in -4..0) block(2, 5, z, 0xFF9BD9F4, 0xFF6FC3EA, 0xFF55AEDC)
        // A tree at the back.
        for (z in 1..2) block(-3, -2, z, 0xFF8A5A34, 0xFF7A4E2D, 0xFF603C22)
        for (z in 3..4) for (x in -4..-2) for (y in -3..-1) if (z == 3 || (x == -3 || y == -2)) leaves(x, y, z)
        // The hut, with a blue roof and a lit window.
        for (z in 1..2) for (x in -1..1) for (y in -4..-2) block(x, y, z, 0xFFE9DCC3, if (x == 0 && z == 1) 0xFFFFD36B else 0xFFD8C6A5, 0xFFBDA884)
        for (x in -2..2) for (y in -5..-1) if (kotlin.math.abs(x) + kotlin.math.abs(y + 3) <= 3) block(x, y, 3, 0xFF5C7FD1, 0xFF4866AF, 0xFF385191)
        for (x in -1..1) for (y in -4..-2) block(x, y, 4, 0xFF6B8FE0, 0xFF5474C0, 0xFF425DA0)
        // A blossom tree in front.
        block(-3, 3, 1, 0xFF8A5A34, 0xFF7A4E2D, 0xFF603C22)
        for (x in -4..-2) for (y in 2..4) blossom(x, y, 2)
        blossom(-3, 3, 3)
        block(4, -2, 1, 0xFF4FA65A, 0xFF3C8A49, 0xFF2F7040)
        // Two small islands further off.
        for ((ox, oy) in listOf(42f to 330f, 262f to 300f)) {
            block(0, 0, -1, 0xFFA7AFB8, 0xFF8B939D, 0xFF6E7681, ox, oy, 9f)
            for (x in -1..1) for (y in -1..1) block(x, y, 0, 0xFF7FCB5A, 0xFF9A6B43, 0xFF7C5233, ox, oy, 9f)
            block(0, 0, 1, 0xFF4FA65A, 0xFF3C8A49, 0xFF2F7040, ox, oy, 9f)
        }
    }

    /** Blue hour: a pink cloud bank, a moon, and a tent on a dark ridge. */
    private fun Canvas.trail() {
        drawPaint(Paint(FLAGS).apply {
            shader = LinearGradient(0f, 0f, 0f, 540f, intArrayOf(0xFF122A52.toInt(), 0xFF2F64A6.toInt(), 0xFF9DBFE6.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        drawCircle(46f, 404f, 17f, blend(30f, 388f, 62f, 420f, 0xFFF2EAF4, 0xFFAFC0E4))
        val back = fill(0xFFD990A4)
        for ((x, y, r) in listOf(Triple(128f, 488f, 40f), Triple(176f, 452f, 52f), Triple(226f, 486f, 44f), Triple(90f, 512f, 32f), Triple(272f, 510f, 36f))) drawCircle(x, y, r, back)
        val front = fill(0xFFF0A7A4)
        for ((x, y, r) in listOf(Triple(150f, 508f, 36f), Triple(196f, 494f, 40f), Triple(244f, 520f, 32f), Triple(108f, 530f, 28f), Triple(30f, 540f, 26f))) drawCircle(x, y, r, front)
        drawRect(-400f, 520f, 700f, 560f, front)
        drawPath(hill(560f) { quadTo(80f, 520f, 170f, 546f); quadTo(240f, 566f, 300f, 530f) }, fill(0xFF17284A))
        // The tent and the two pines beside it.
        drawPath(Path().apply { moveTo(196f, 552f); lineTo(218f, 524f); lineTo(240f, 553f); close() }, fill(0xFF0E1A34))
        drawPath(Path().apply { moveTo(212f, 552f); lineTo(218f, 536f); lineTo(225f, 553f); close() }, fill(0xFFF3C78E))
        fun pine(x: Float, base: Float, h: Float) = drawPath(Path().apply { moveTo(x - h / 4, base); lineTo(x, base - h); lineTo(x + h / 4, base); close() }, fill(0xFF0E1A34))
        pine(250f, 550f, 40f); pine(266f, 548f, 28f)
    }

    /** A pine wood seen from above its tops, sinking into shadow. */
    private fun Canvas.pine() {
        drawColor(0xFF16201A.toInt())
        val greens = longArrayOf(0xFF34503B, 0xFF2D4734, 0xFF27402E, 0xFF223828, 0xFF1D3023, 0xFF1A291F)
        for (row in 0..5) {
            val base = 110f + row * 62f
            val paint = fill(greens[row])
            val lit = fill(greens[(row - 1).coerceAtLeast(0)])
            var x = -20f - row * 17f % 46f
            var i = row
            while (x < 340f) {
                val h = 84f + (i * 37 % 5) * 9f
                for (tier in 0..2) {
                    val top = base - h + tier * h * 0.24f
                    val half = 11f + tier * 7f
                    drawPath(Path().apply { moveTo(x, top); lineTo(x + half, top + h * 0.42f); lineTo(x - half, top + h * 0.42f); close() }, paint)
                    drawPath(Path().apply { moveTo(x, top); lineTo(x - half, top + h * 0.42f); lineTo(x - half * 0.35f, top + h * 0.36f); close() }, lit)
                }
                x += 40f + (i * 23 % 4) * 7f
                i++
            }
        }
        drawRect(-400f, 300f, 700f, 1000f, blend(0f, 300f, 0f, 470f, 0x001B1C1E, 0xFF1C1D1F))
    }

    /** Fog over a lighthouse at night, fading into charcoal where the widgets sit. */
    private fun Canvas.slate() {
        drawPaint(blend(0f, 0f, 0f, 230f, 0xFF6F7178, 0xFF34353B))
        drawPath(Path().apply { moveTo(188f, 96f); lineTo(-40f, 40f); lineTo(-40f, 130f); close() }, fill(0x26FFF4D6))
        drawPath(hill(206f) { quadTo(90f, 190f, 160f, 182f); quadTo(230f, 176f, 300f, 214f) }, fill(0xFF222329))
        val tower = fill(0xFF17181C)
        drawPath(Path().apply { moveTo(180f, 184f); lineTo(185f, 104f); lineTo(201f, 104f); lineTo(206f, 184f); close() }, tower)
        drawRect(182f, 100f, 204f, 105f, tower)
        drawRect(186f, 90f, 200f, 101f, fill(0xFFFFE6AE))
        drawPath(Path().apply { moveTo(183f, 90f); lineTo(193f, 80f); lineTo(203f, 90f); close() }, tower)
        drawRect(-400f, 170f, 700f, 1000f, blend(0f, 170f, 0f, 300f, 0x001B1C20, 0xFF1B1C20))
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
