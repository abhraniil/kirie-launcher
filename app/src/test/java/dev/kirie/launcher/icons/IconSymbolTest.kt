package dev.kirie.launcher.icons

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.wallpaper.ThemeWallpaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Icons of the usual kinds in every style: no app may stay behind in its own colours or end up blank. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class IconSymbolTest {
    private val resources = RuntimeEnvironment.getApplication().resources

    private fun picture(draw: Canvas.() -> Unit): Drawable {
        val bitmap = Bitmap.createBitmap(216, 216, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).draw()
        return BitmapDrawable(resources, bitmap)
    }

    private fun ink(colour: Long) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour.toInt() }

    private val play = Path().apply { moveTo(85f, 70f); lineTo(150f, 108f); lineTo(85f, 146f); close() }

    private val icons: Map<String, Drawable> = mapOf(
        "coloured symbol on white" to AdaptiveIconDrawable(ColorDrawable(Color.WHITE), picture {
            drawArc(68f, 68f, 148f, 148f, 0f, 120f, true, ink(0xFFEA4335))
            drawArc(68f, 68f, 148f, 148f, 120f, 120f, true, ink(0xFF34A853))
            drawArc(68f, 68f, 148f, 148f, 240f, 120f, true, ink(0xFF4285F4))
        }),
        "white symbol on red" to AdaptiveIconDrawable(ColorDrawable(0xFFE53935.toInt()), picture { drawPath(play, ink(0xFFFFFFFF)) }),
        "dark symbol on black" to AdaptiveIconDrawable(ColorDrawable(Color.BLACK), picture { drawCircle(108f, 108f, 38f, ink(0xFF333333)) }),
        "all in the front layer" to AdaptiveIconDrawable(ColorDrawable(Color.TRANSPARENT), picture {
            drawColor(0xFF1E88E5.toInt())
            drawRect(75f, 85f, 141f, 131f, ink(0xFFFFFFFF))
        }),
        "old icon, round" to picture { drawCircle(108f, 108f, 100f, ink(0xFF6A1B9A)); drawPath(play, ink(0xFFFFFFFF)) },
        "old icon, free shape" to picture { drawPath(Path().apply { moveTo(108f, 10f); lineTo(206f, 200f); lineTo(10f, 200f); close() }, ink(0xFFF29900)) },
        "one flat colour" to AdaptiveIconDrawable(ColorDrawable(0xFF00897B.toInt()), ColorDrawable(Color.TRANSPARENT)),
        "photo" to AdaptiveIconDrawable(ColorDrawable(Color.WHITE), picture {
            for (i in 0 until 12) for (j in 0 until 12) drawRect(i * 18f, j * 18f, i * 18f + 18, j * 18f + 18, ink(Color.HSVToColor(floatArrayOf((i * 37 + j * 71) % 360f, 0.7f, 0.4f + (i + j) % 7 / 12f)).toLong()))
        }),
    )

    private fun render(icon: Drawable, look: IconLook, onWallpaper: Boolean = true) =
        IconRenderer.render(icon, SIZE, IconShape.SQUIRCLE, IconDress.of(look, ThemeWallpaper.SEA.accent, dark = false), onWallpaper = onWallpaper)

    @Test fun `one-colour styles leave no app in its own colours`() {
        icons.forEach { (name, icon) ->
            listOf(IconLook.MONO, IconLook.WHITE, IconLook.BLACK).forEach { look ->
                val most = pixels(render(icon, look)).filter { Color.alpha(it) > 200 }.maxOf { chroma(it) }
                assertTrue("$name in $look has colour $most", most < 24)
            }
        }
    }

    @Test fun `every icon keeps a symbol that can be seen`() {
        (icons - "one flat colour").forEach { (name, icon) ->
            listOf(IconLook.MONO, IconLook.BLACK, IconLook.WALLPAPER, IconLook.CUT, IconLook.GLASS, IconLook.PLAIN, IconLook.LINES).forEach { look ->
                val middle = pixels(render(icon, look, onWallpaper = false)).filterIndexed { i, _ -> i % SIZE in 30..130 && i / SIZE in 30..130 }
                val light = middle.map { luma(it) }
                assertTrue("$name in $look is blank", light.max() - light.min() > 60)
            }
        }
    }

    @Test fun `glass is see-through on the wallpaper only`() {
        val icon = icons.getValue("white symbol on red")
        val corner = SIZE / 2 + SIZE / 8 * SIZE
        assertTrue(Color.alpha(pixels(render(icon, IconLook.GLASS))[corner]) < 200)
        assertEquals(255, Color.alpha(pixels(render(icon, IconLook.GLASS, onWallpaper = false))[corner]))
    }

    @Test fun `plain and lines have no plate on the wallpaper`() {
        val icon = icons.getValue("white symbol on red")
        listOf(IconLook.PLAIN, IconLook.LINES).forEach { look ->
            assertEquals(0, Color.alpha(pixels(render(icon, look))[SIZE / 2 + 4 * SIZE]))
            assertEquals(255, Color.alpha(pixels(render(icon, look, onWallpaper = false))[SIZE / 2 + 4 * SIZE]))
        }
        // The middle of the triangle is empty when only its outline is drawn.
        val middle = SIZE / 2 + SIZE / 2 * SIZE
        assertTrue(Color.alpha(pixels(render(icon, IconLook.PLAIN))[middle]) > 240)
        assertTrue(Color.alpha(pixels(render(icon, IconLook.LINES))[middle]) < 60)
    }

    @Test fun `an outline has the same width all round`() {
        val n = 60
        val square = FloatArray(n * n) { if (it % n in 10..49 && it / n in 10..49) 1f else 0f }
        val line = IconOutline.of(square, n, width = 4f, soft = 0.5f)
        fun at(x: Int, y: Int) = line[y * n + x]
        for (i in 10..13) listOf(at(i, 30), at(59 - i, 30), at(30, i), at(30, 59 - i)).forEach { assertEquals(1f, it, 0.01f) }
        listOf(at(9, 30), at(15, 30), at(30, 30), at(30, 44), at(30, 50)).forEach { assertEquals(0f, it, 0.01f) }
    }

    @Test fun `a plain picture cannot be separated`() {
        val flat = IntArray(100 * 100) { 0xFF336699.toInt() }
        assertEquals(null, IconSymbol.of(flat, flat, 100))
        val dot = IntArray(100 * 100) { i -> if (i % 100 in 35..65 && i / 100 in 35..65) Color.WHITE else 0xFF336699.toInt() }
        assertNotNull(IconSymbol.of(dot, dot, 100))
    }

    @Test fun `pictures of all of them`() {
        val folder = File("build/pictures/icon-styles").apply { mkdirs() }
        IconLook.entries.forEachIndexed { n, look ->
            val sheet = ThemeWallpaper.SEA.draw(180 * icons.size, 200)
            icons.values.forEachIndexed { i, icon -> Canvas(sheet).drawBitmap(render(icon, look), 180f * i + 10, 20f, null) }
            save(sheet, File(folder, "$n-$look.png"))
        }
        val walls = File("build/pictures/theme-wallpapers").apply { mkdirs() }
        ThemeWallpaper.entries.forEach { save(it.draw(540, 1200), File(walls, "${it.name}.png")) }
        // Wider than high, as on a tablet: covered to the edges too.
        ThemeWallpaper.entries.forEach { wall ->
            val wide = wall.draw(1200, 800)
            assertEquals(wall.name, 255, Color.alpha(wide.getPixel(0, 799)))
            assertEquals(wall.name, 255, Color.alpha(wide.getPixel(1199, 799)))
        }
    }

    private fun save(bitmap: Bitmap, file: File) = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }.toList()

    private fun chroma(c: Int) = maxOf(Color.red(c), Color.green(c), Color.blue(c)) - minOf(Color.red(c), Color.green(c), Color.blue(c))

    private fun luma(c: Int) = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000

    private companion object { const val SIZE = 160 }
}
