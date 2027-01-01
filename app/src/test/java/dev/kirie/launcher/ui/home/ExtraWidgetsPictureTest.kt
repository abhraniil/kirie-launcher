package dev.kirie.launcher.ui.home

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.icons.IconDress
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import dev.kirie.launcher.wallpaper.ThemeWallpaper
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A picture (in build/pictures) of the newer widgets and the Pixel and Pastel icon styles. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w720dp-h1100dp-xhdpi", application = Application::class)
class ExtraWidgetsPictureTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    /** A made-up app: a letter on a colour. */
    private fun icon(letter: String, colour: Long, look: IconLook): Bitmap {
        val mark = Bitmap.createBitmap(216, 216, Bitmap.Config.ARGB_8888)
        Canvas(mark).drawText(letter, 108f, 134f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 76f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
        })
        val drawable = AdaptiveIconDrawable(ColorDrawable(colour.toInt()), BitmapDrawable(rule.activity.resources, mark))
        val dress = IconDress.of(look, ThemeWallpaper.SEA.accent, dark = false)
        return IconRenderer.render(drawable, 144, IconShape.ROUNDED, dress, onWallpaper = true)
    }

    @Test
    fun aPictureOfTheNewWidgetsAndIconStyles() {
        val kinds = listOf(
            KirieWidget.CARD_CLOCK, KirieWidget.TILE_CLOCK, KirieWidget.PIXEL_CLOCK, KirieWidget.DATE_LINE, KirieWidget.MONTH_WORD,
            KirieWidget.WEEK, KirieWidget.AGE, KirieWidget.BATTERY_BAR, KirieWidget.TILES, KirieWidget.PHONE_STATUS,
        )
        val apps = listOf("P" to 0xFF2E7D32, "C" to 0xFF00897B, "W" to 0xFFF9A825, "M" to 0xFFC62828)
        val wallpaper = ThemeWallpaper.SEA.draw(720, 1100).asImageBitmap()
        rule.setContent {
            KirieTheme {
                Box(Modifier.fillMaxSize()) {
                    Image(wallpaper, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Row(Modifier.fillMaxSize()) {
                        kinds.chunked(5).forEachIndexed { column, some ->
                            Column(
                                Modifier.width(360.dp).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                some.forEach { WidgetPreview(it, 1f) }
                                val look = if (column == 0) IconLook.PIXEL else IconLook.PASTEL
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    apps.forEach { (letter, colour) ->
                                        Image(icon(letter, colour, look).asImageBitmap(), contentDescription = null, modifier = Modifier.size(56.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/pictures/new-widgets/1-widgets-and-icons.png")
    }
}
