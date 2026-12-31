package dev.kirie.launcher.ui.home

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ReadyApp
import dev.kirie.launcher.data.StarterLook
import dev.kirie.launcher.icons.IconDress
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.common.LocalAppsByKey
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.useFont
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sheet of starter looks, and a picture of each look (in build/pictures). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi", application = Application::class)
class StarterLooksSheetTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun start() = useFont(AppFont.FIGTREE)

    /** Made-up apps: a letter on a colour, which the icon styles can take apart like a real icon. */
    private val names = listOf(
        "Phone", "Chat", "Web", "Camera", "Mail", "Maps", "Video", "Calendar", "Photos", "Music", "Social", "News",
        "Files", "Clock", "Notes", "Store", "Bank", "Games", "Books", "Ride", "Shop", "Food", "Fit", "Pay",
    )
    private val colours = intArrayOf(0xFF2E7D32.toInt(), 0xFF00897B.toInt(), 0xFFF9A825.toInt(), 0xFF1565C0.toInt(), 0xFFC62828.toInt(), 0xFF6A1B9A.toInt())

    private fun drawable(index: Int): AdaptiveIconDrawable {
        val mark = Bitmap.createBitmap(216, 216, Bitmap.Config.ARGB_8888)
        Canvas(mark).drawText(names[index].take(1), 108f, 134f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 76f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
        })
        return AdaptiveIconDrawable(ColorDrawable(colours[index % colours.size]), BitmapDrawable(rule.activity.resources, mark))
    }

    private fun icon(index: Int, look: StarterLook): ImageBitmap {
        val s = look.apply(LauncherSettings())
        val dress = IconDress.of(s.iconLook, look.wallpaper.accent, dark = false, lightWallpaper = look.wallpaper.light)
        return IconRenderer.render(drawable(index), 144, s.iconShape, dress, onWallpaper = true).asImageBitmap()
    }

    private val apps = names.mapIndexed { i, name ->
        val pkg = "test." + name.lowercase()
        AppInfo(
            key = "$pkg/$pkg.Main#0", label = name, component = ComponentName(pkg, "$pkg.Main"), user = Process.myUserHandle(),
            icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).asImageBitmap(), isSystemApp = false, installedAt = 0,
        )
    }
    private val byKey = apps.associateBy { it.key }
    private val dock = apps.take(4)

    private fun picture(look: StarterLook) = LookPicture(
        look,
        look.build(apps.mapIndexed { i, app -> ReadyApp(app.key, app.packageName, uses = 100 - i) }, dock.mapTo(HashSet()) { it.key }, 4, 5),
        dock,
    )

    @Test
    fun aPictureOfEveryLook() {
        var shown = StarterLook.DUSK
        val state = androidx.compose.runtime.mutableStateOf(shown)
        rule.setContent {
            val look = state.value
            val icons = apps.mapIndexed { i, app -> app.key to icon(i, look) }.toMap()
            KirieTheme {
                CompositionLocalProvider(LocalAppsByKey provides byKey) {
                    LookPreview(picture(look), look.apply(LauncherSettings()), look.wallpaper.draw(720, 1560).asImageBitmap(), icons, Modifier.fillMaxWidth())
                }
            }
        }
        StarterLook.entries.forEachIndexed { i, look ->
            shown = look
            state.value = look
            rule.waitForIdle()
            rule.onRoot().captureRoboImage("build/pictures/starter-looks/${i + 1}-${look.name.lowercase()}.png")
        }
    }

    @Test
    fun choosingAndUsingALook() {
        val used = mutableListOf<Pair<StarterLook, Boolean>>()
        val state = androidx.compose.runtime.mutableStateOf(StarterLook.DUSK)
        rule.setContent {
            KirieTheme {
                StarterLooksSheet(
                    settings = LauncherSettings(),
                    pictures = StarterLook.entries.map(::picture),
                    appsByKey = byKey,
                    applied = null,
                    selected = state.value,
                    onSelect = { state.value = it },
                    onUse = { look, wallpaper -> used += look to wallpaper },
                    onRemove = {},
                    onClose = {},
                )
            }
        }
        rule.onNodeWithContentDescription("${StarterLook.PINE.title}: ${StarterLook.PINE.about}").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/pictures/starter-looks/7-sheet.png")
        rule.onNodeWithText("Use Pine").performClick()
        assertEquals(listOf(StarterLook.PINE to true), used)
    }
}
