package dev.kirie.launcher.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** An installed icon pack, as listed in settings. */
data class IconPackInfo(val packageName: String, val label: String)

/**
 * An ADW / Nova style icon pack: an app whose appfilter.xml maps app components to drawables,
 * optionally with a back plate, mask, overlay and scale for apps the pack doesn't cover.
 * Nearly every icon pack on the Play Store and F-Droid uses this format.
 */
class IconPack private constructor(
    val packageName: String,
    private val res: Resources,
    /** "pkg/cls" → drawable name. */
    private val mapping: Map<String, String>,
    private val backs: List<String>,
    private val mask: String?,
    private val upon: String?,
    private val scale: Float,
) {
    /** Every drawable the pack maps, for the per-app icon picker (no duplicates, in pack order). */
    val drawableNames: List<String> = mapping.values.distinct()

    fun hasIconFor(component: ComponentName): Boolean = mappedName(component) != null

    /** The pack's own icon for [component], or null if the pack doesn't cover the app. */
    fun iconFor(component: ComponentName, density: Int): Drawable? =
        mappedName(component)?.let { drawable(it, density) }

    /** The name of the pack's drawable for [component], if it covers the app. */
    fun matchFor(component: ComponentName): String? = mappedName(component)

    private fun mappedName(component: ComponentName): String? =
        mapping[component.packageName + "/" + component.className]
            // Some packs only list the package.
            ?: mapping.entries.firstOrNull { it.key.startsWith(component.packageName + "/") }?.value

    @SuppressLint("DiscouragedApi")
    fun drawable(name: String, density: Int): Drawable? {
        val id = res.getIdentifier(name, "drawable", packageName).takeIf { it != 0 }
            ?: res.getIdentifier(name, "mipmap", packageName).takeIf { it != 0 }
            ?: return null
        return try {
            res.getDrawableForDensity(id, density, null)
        } catch (e: Exception) {
            null
        }
    }

    /** True when the pack restyles apps it doesn't cover (back plate, mask or overlay). */
    val themesOthers: Boolean get() = backs.isNotEmpty() || mask != null || upon != null

    /**
     * Restyles an app the pack doesn't cover: the original icon shrunk by the pack's scale,
     * on its back plate, cut by its mask and topped with its overlay.
     */
    fun restyle(original: Drawable, sizePx: Int, density: Int, seed: Int): Drawable {
        if (!themesOthers) return original
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val back = backs.takeIf { it.isNotEmpty() }?.let { drawable(it[Math.floorMod(seed, it.size)], density) }
        back?.let { canvas.drawBitmap(it.toBitmap(sizePx, sizePx), 0f, 0f, null) }

        val inner = (sizePx * scale).toInt().coerceAtLeast(1)
        val offset = (sizePx - inner) / 2f
        val layer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layer)
        layerCanvas.drawBitmap(original.toBitmap(inner, inner), offset, offset, null)
        mask?.let { drawable(it, density) }?.let {
            val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            layerCanvas.drawBitmap(it.toBitmap(sizePx, sizePx), 0f, 0f, paint)
        }
        canvas.drawBitmap(layer, 0f, 0f, null)
        upon?.let { drawable(it, density) }?.let { canvas.drawBitmap(it.toBitmap(sizePx, sizePx), 0f, 0f, null) }
        return BitmapDrawable(res, out)
    }

    companion object {
        private const val TAG = "KirieIconPack"

        /** Intents icon packs declare so launchers can find them. */
        val DISCOVERY_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
        )

        fun installed(context: Context): List<IconPackInfo> {
            val pm = context.packageManager
            return DISCOVERY_ACTIONS.flatMap { action ->
                try {
                    pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
                } catch (e: Exception) {
                    emptyList()
                }
            }
                .map { it.activityInfo.packageName }
                .distinct()
                .map { pkg ->
                    val label = try {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    } catch (e: Exception) {
                        pkg
                    }
                    IconPackInfo(pkg, label)
                }
                .sortedBy { it.label.lowercase() }
        }

        /** Reads a pack's appfilter. Slow (parses XML): call off the main thread. */
        @SuppressLint("DiscouragedApi")
        fun load(context: Context, packageName: String): IconPack? {
            val res = try {
                context.packageManager.getResourcesForApplication(packageName)
            } catch (e: PackageManager.NameNotFoundException) {
                return null
            }
            val parser: XmlPullParser = res.getIdentifier("appfilter", "xml", packageName).takeIf { it != 0 }
                ?.let { res.getXml(it) }
                ?: try {
                    XmlPullParserFactory.newInstance().newPullParser().apply {
                        setInput(res.assets.open("appfilter.xml"), "UTF-8")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "$packageName has no appfilter", e)
                    return null
                }

            val mapping = LinkedHashMap<String, String>()
            val backs = mutableListOf<String>()
            var mask: String? = null
            var upon: String? = null
            var scale = 1f
            try {
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "item" -> {
                                val component = parser.getAttributeValue(null, "component")
                                val drawable = parser.getAttributeValue(null, "drawable")
                                if (component != null && drawable != null) {
                                    parseComponent(component)?.let { mapping.putIfAbsent(it, drawable) }
                                }
                            }
                            "iconback" -> for (i in 0 until parser.attributeCount) {
                                if (parser.getAttributeName(i).startsWith("img")) backs += parser.getAttributeValue(i)
                            }
                            "iconmask" -> mask = parser.getAttributeValue(null, "img1")
                            "iconupon" -> upon = parser.getAttributeValue(null, "img1")
                            "scale" -> scale = parser.getAttributeValue(null, "factor")?.toFloatOrNull()?.coerceIn(0.3f, 1.2f) ?: 1f
                        }
                    }
                    event = parser.next()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Bad appfilter in $packageName", e)
            }
            return IconPack(packageName, res, mapping, backs, mask, upon, scale)
        }

        /** "ComponentInfo{pkg/cls}" → "pkg/cls" with the class written out in full. */
        internal fun parseComponent(raw: String): String? {
            val inner = raw.substringAfter("ComponentInfo{", "").substringBefore("}", "")
            val pkg = inner.substringBefore("/", "")
            var cls = inner.substringAfter("/", "")
            if (pkg.isBlank() || cls.isBlank()) return null
            if (cls.startsWith(".")) cls = pkg + cls
            return "$pkg/$cls"
        }
    }
}
