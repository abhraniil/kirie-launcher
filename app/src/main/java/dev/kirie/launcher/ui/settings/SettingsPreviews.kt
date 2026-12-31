package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.SuggestedApps
import dev.kirie.launcher.data.orderForDrawer
import dev.kirie.launcher.ui.drawer.drawerIconDp
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.NotificationDot
import dev.kirie.launcher.ui.drawer.iconColourKeys
import dev.kirie.launcher.ui.home.FolderPreview
import dev.kirie.launcher.ui.home.HomeSearchBar
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.accentColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The phone over the settings pages: the person's own apps and settings on a backdrop in their
 * wallpaper's colour (Android doesn't let an app read the wallpaper picture itself). It is laid out
 * at a real phone's size and drawn smaller, in the home screen's own theme and not the settings'.
 * TalkBack skips it.
 */

/** Width over height of the phone, a little shorter than a real one. */
internal const val PHONE_ASPECT = 0.55f

/** How much of the phone's height is in view, from its top or its end; read while drawing. */
internal val LocalPhonePart = staticCompositionLocalOf { { 1f } }

/** How much taller a real screen of [SCREEN_WIDTH] is, so icons are as large as they would be there. */
private val MISSING_HEIGHT = 150.dp

/** The width the pictures are laid out at, in dp: an everyday phone's. */
private const val SCREEN_WIDTH = 393f

/** Lays the content out on a screen [SCREEN_WIDTH] wide, then draws it at the size there is. */
private fun Modifier.wholeScreen(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val scale = (width / SCREEN_WIDTH.dp.toPx()).coerceAtLeast(0.05f)
    val placeable = measurable.measure(Constraints.fixed((width / scale).roundToInt(), (height / scale).roundToInt()))
    layout(width, height) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/** Marks the part of the picture that a topic is about, just outside its edges. */
private fun Modifier.ring(color: Color, on: Boolean, corner: Dp = 24.dp): Modifier = if (!on) this else drawWithContent {
    drawContent()
    val gap = 5.dp.toPx()
    // With a white line under it, the mark stands out from any wallpaper.
    listOf(Color.White to 8.dp, color to 4.5.dp).forEach { (tone, width) ->
        drawRoundRect(
            tone, Offset(-gap, -gap), Size(size.width + gap * 2, size.height + gap * 2), CornerRadius(corner.toPx()),
            style = Stroke(width.toPx()),
        )
    }
}

/** Everyday apps to show first in previews, by a part of their package name. */
internal val FAMILIAR = listOf("dialer", "messag", "chrome", "camera", "photos", "gallery", "maps", "calendar", "youtube", "clock", "music", "whatsapp")

/** Apps for a preview: the everyday ones first, then the rest, without hidden apps. */
internal fun previewApps(apps: List<AppInfo>, hidden: Set<String>): List<AppInfo> {
    val shown = apps.filter { it.key !in hidden }
    val familiar = FAMILIAR.mapNotNull { part -> shown.firstOrNull { part in it.packageName } }
    return (familiar + shown).distinctBy { it.key }.take(56)
}

/** Three tones of the wallpaper's colour, from the top of the backdrop to the bottom. */
@Composable
private fun wallpaperTones(): List<Color> {
    val base = accentColor(LocalContext.current, Accent.WALLPAPER, isSystemInDarkTheme())
    // Dark labels mean a light wallpaper, so the backdrop is light too.
    val light = LocalIconStyle.current.darkLabels
    return remember(base, light) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(base.toArgb(), hsl)
        // A grey wallpaper keeps a grey backdrop.
        val strength = (hsl[1] / 0.45f).coerceIn(0f, 1f)
        fun tone(turn: Float, sat: Float, l: Float) =
            Color(ColorUtils.HSLToColor(floatArrayOf((hsl[0] + turn + 360f) % 360f, sat * strength, l)))
        if (light) listOf(tone(-18f, 0.50f, 0.84f), tone(0f, 0.45f, 0.78f), tone(32f, 0.55f, 0.88f))
        else listOf(tone(-18f, 0.46f, 0.26f), tone(0f, 0.40f, 0.42f), tone(32f, 0.46f, 0.58f))
    }
}

/** The backdrop: a slow gradient with two soft lights, like an abstract wallpaper. */
private fun Modifier.wallpaper(tones: List<Color>): Modifier = drawWithCache {
    val (top, middle, low) = tones
    val base = Brush.linearGradient(listOf(top, middle, low), Offset.Zero, Offset(size.width * 0.6f, size.height))
    val sun = Offset(size.width * 0.86f, size.height * 0.12f)
    val glow = Brush.radialGradient(listOf(low.copy(alpha = 0.85f), low.copy(alpha = 0f)), sun, size.maxDimension * 0.55f)
    val shade = Offset(size.width * 0.05f, size.height)
    val hill = Brush.radialGradient(listOf(top.copy(alpha = 0.8f), top.copy(alpha = 0f)), shade, size.maxDimension * 0.6f)
    onDrawBehind {
        drawRect(base)
        drawRect(glow)
        drawRect(hill)
    }
}

/** The phone itself: its frame, the wallpaper as it is dimmed, and [content] on it. */
@Composable
internal fun PhoneFrame(s: LauncherSettings, content: @Composable () -> Unit) {
    val frame = if (KirieTheme.colors.dark) Color(0xFF3A3C40) else Color(0xFF111214)
    Box(
        Modifier
            .fillMaxSize()
            .background(frame, RoundedCornerShape(46.dp))
            .padding(7.dp)
            .clip(RoundedCornerShape(39.dp))
            .wallpaper(wallpaperTones())
            .background(Color.Black.copy(alpha = s.wallpaperDim / 100f))
            .clearAndSetSemantics { },
    ) {
        KirieTheme(s.accent) { Box(Modifier.fillMaxSize().wholeScreen()) { content() } }
    }
}

/**
 * The home screen as it is set: a clock, the grid, page dots, the dock and the search bar, in their
 * real order. [ring] is the id of the topic whose part is marked. A tap on a part calls [onPart]
 * with the id of its topic.
 */
@Composable
internal fun HomePreview(s: LauncherSettings, apps: List<AppInfo>, ring: String?, onPart: (String) -> Unit) {
    val mark = KirieTheme.colors.accent
    PhoneFrame(s) { HomePicture(s, apps, ring, mark, clock = ring != "grid", onPart) }
}

@Composable
private fun HomePicture(s: LauncherSettings, apps: List<AppInfo>, ring: String?, mark: Color, clock: Boolean, onPart: (String) -> Unit) {
    val shown = remember(apps, s.hiddenApps) { previewApps(apps, s.hiddenApps) }
    val bar: @Composable (HomeBarPosition) -> Unit = { at ->
        if (s.homeSearchBar && s.homeBarPosition == at) {
            HomeSearchBar(
                s, onSearch = { onPart("bar") }, onExtra = { onPart("bar") },
                // Beside the dock it is as wide as the dock's tray, with a gap between them.
                modifier = when (at) {
                    HomeBarPosition.TOP -> Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    HomeBarPosition.ABOVE_DOCK -> Modifier.padding(start = 14.dp, end = 14.dp, top = 5.dp, bottom = 5.dp)
                    HomeBarPosition.BELOW_DOCK -> Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp)
                }.ring(mark, ring == "bar", corner = 32.dp),
            )
        }
    }
    Column(Modifier.fillMaxSize().padding(top = 28.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        bar(HomeBarPosition.TOP)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp + s.edgePadding.dp.dp)) {
            GridPicture(s, shown, clock, wholePage = ring == "grid", Modifier.part { onPart(if (ring == "names" || ring == "grid" || ring == "folders") ring else "names") }.ring(mark, ring == "grid"), folders = ring == "folders")
        }
        if (s.showPageIndicator) PageDots() else Spacer(Modifier.height(10.dp))
        bar(HomeBarPosition.ABOVE_DOCK)
        // The tray holds the dock's icons alone, as on the home screen itself.
        Column(
            Modifier
                .part { onPart("dock") }
                .padding(start = 14.dp, end = 14.dp, top = 5.dp)
                .ring(mark, ring == "dock", corner = 32.dp)
                .then(if (s.dockSlots > 0) Modifier.background(dockFill(s.dockBackground), RoundedCornerShape(28.dp)) else Modifier),
        ) {
            if (s.dockSlots > 0) DockPreview(s, shown)
        }
        bar(HomeBarPosition.BELOW_DOCK)
    }
}

/**
 * The page's grid at its real cell size. With [wholePage] every cell is filled, so a change of rows
 * or columns shows at once; otherwise the last rows are, under the clock. One place has a folder:
 * the end of the first row, or with [folders] the start of the last, where a close-up shows it.
 */
@Composable
private fun GridPicture(s: LauncherSettings, apps: List<AppInfo>, clock: Boolean, wholePage: Boolean, marked: Modifier, folders: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val nameHeight = if (s.showHomeLabels) (s.labelSize.sp * 1.5f).dp * LocalDensity.current.fontScale + 6.dp else 0.dp
        val icon = minOf(s.iconSizeDp.dp, maxWidth / s.gridColumns * 0.92f, (maxHeight + if (wholePage) 0.dp else MISSING_HEIGHT) / s.gridRows - nameHeight - 4.dp).coerceAtLeast(16.dp)
        val cellHeight = maxOf(maxHeight / s.gridRows, icon + nameHeight + 4.dp)
        val rows = if (wholePage) s.gridRows else minOf(3, s.gridRows - if (s.gridRows > 3) 2 else 1)
        if (clock) ClockPicture(Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().then(marked)) {
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth().height(cellHeight), verticalAlignment = Alignment.CenterVertically) {
                    repeat(s.gridColumns) { column ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { GridCell(s, apps, row, column, icon, if (folders) (rows - 1) * s.gridColumns else s.gridColumns - 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCell(s: LauncherSettings, apps: List<AppInfo>, row: Int, column: Int, icon: Dp, folderAt: Int) {
    val index = row * s.gridColumns + column
    val inFolder = if (index == folderAt) apps.takeLast(4) else emptyList()
    val app = apps.getOrNull(if (index > folderAt) index - 1 else index)
    when {
        inFolder.size == 4 -> Labelled(s, "Folder", s.showHomeLabels, Modifier) { FolderPreview(inFolder, icon, onWallpaper = true) }
        app != null -> Labelled(s, app.label, s.showHomeLabels, Modifier) {
            Box {
                Image(app.homeIcon, contentDescription = null, modifier = Modifier.size(icon))
                if (s.notificationDots != DotStyle.OFF && index in 0..2 && index != 1) NotificationDot(3 - index, s.notificationDots, icon, Modifier.align(Alignment.TopEnd))
            }
        }
        // More places than apps: an empty one still shows where it is.
        else -> Box(Modifier.size(icon).background(LocalIconStyle.current.labelColor.copy(alpha = 0.18f), RoundedCornerShape(percent = 32)))
    }
}

@Composable
private fun ClockPicture(modifier: Modifier) {
    val color = LocalIconStyle.current.labelColor
    val date = remember { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date()) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("12:30", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 72.sp, lineHeight = 78.sp, letterSpacing = (-2.5).sp, color = color))
        Text(date, maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 18.sp, color = color))
    }
}

/**
 * Gestures: the home screen with the movement of the topic with the id [ring] drawn on it.
 */
@Composable
internal fun GesturePreview(s: LauncherSettings, apps: List<AppInfo>, ring: String?) {
    // Soft black with a white edge, or the other way round, so it stands out from any wallpaper.
    val onBlack = KirieTheme.colors.dark
    val ink = if (onBlack) Color(0xFFE2E4E8) else Color(0xFF34373C)
    val edge = if (onBlack) Color(0xFF17181B) else Color.White
    val part = LocalPhonePart.current
    PhoneFrame(s) {
        // Without the clock, so there is a calm place for the drawing.
        HomePicture(s, apps, ring = null, ink, clock = false) {}
        val notch = ring?.startsWith("notch-") == true
        if (notch && !s.hideStatusBar) StatusBarPicture()
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width / 2
            // The drawing keeps to the part of the phone that is in view, before that fades out.
            val view = size.height * part() * 0.86f
            val top = 34.dp.toPx()
            val spare = if (ring == "home-button") 52.dp.toPx() else top + 18.dp.toPx()
            val reach = ((view - spare) / 2).coerceIn(24.dp.toPx(), 74.dp.toPx())
            val y = (top + (view - 18.dp.toPx() - top) / 2).coerceIn(top + reach, 168.dp.toPx())
            val small = (reach / 74.dp.toPx()).coerceAtLeast(0.7f)
            val apart = 34.dp.toPx()
            // First every edge and then what is in them, so crossing lines don't cut each other.
            for ((color, extra) in listOf(edge to 3.dp.toPx(), ink to 0f)) {
                fun up(at: Float, middle: Float = y) = finger(color, extra, small, Offset(at, middle + reach), Offset(at, middle - reach))
                fun down(at: Float) = finger(color, extra, small, Offset(at, y - reach), Offset(at, y + reach))
                when (ring) {
                    null, "swipe-up" -> up(x)
                    "swipe-down" -> down(x)
                    "two-fingers-up" -> listOf(x - apart, x + apart).forEach { up(it) }
                    "two-fingers-down" -> listOf(x - apart, x + apart).forEach { down(it) }
                    "double-tap" -> {
                        touch(color, extra, small, Offset(x, y))
                        drawCircle(color, 38.dp.toPx() * small, Offset(x, y), alpha = 0.7f, style = Stroke(4.dp.toPx() + extra * 2))
                        drawCircle(color, 58.dp.toPx() * small, Offset(x, y), alpha = 0.35f, style = Stroke(4.dp.toPx() + extra * 2))
                    }
                    "pinch-in", "pinch-out" -> {
                        val near = 20.dp.toPx()
                        listOf(1f, -1f).forEach { side ->
                            val far = Offset(x + side * reach, y - side * reach)
                            val close = Offset(x + side * near, y - side * near)
                            if (ring == "pinch-out") finger(color, extra, small, close, far) else finger(color, extra, small, far, close)
                        }
                    }
                    "home-button" -> {
                        // The line at the end of the screen that is swiped up to go home.
                        val end = size.height - 9.dp.toPx()
                        drawLine(color, Offset(x - 70.dp.toPx(), end), Offset(x + 70.dp.toPx(), end), 6.dp.toPx() + extra * 2, StrokeCap.Round)
                        up(x, end - reach - 28.dp.toPx())
                    }
                    "notch-1", "notch-2", "notch-3" -> {
                        val camera = Offset(x, 26.dp.toPx())
                        drawCircle(Color(0xFF111214), 10.dp.toPx(), camera)
                        drawCircle(color, 20.dp.toPx(), camera, style = Stroke(3.5.dp.toPx() + extra * 2))
                    }
                }
            }
        }
    }
}

/** The time and the phone's own signs at the top of the screen, roughly. */
@Composable
private fun StatusBarPicture() {
    val color = LocalIconStyle.current.labelColor
    Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("12:30", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = color), modifier = Modifier.weight(1f))
        listOf(Icons.Rounded.SignalCellularAlt, Icons.Rounded.Wifi, Icons.Rounded.BatteryFull).forEach { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(18.dp)) }
    }
}

/** A finger at [from], and an arrow to where it goes; every line is [extra] wider on both sides, and its ends are [small] times their size. */
private fun DrawScope.finger(color: Color, extra: Float, small: Float, from: Offset, to: Offset) {
    val stroke = 6.dp.toPx() + extra * 2
    drawLine(color, from, to, stroke, StrokeCap.Round)
    touch(color, extra, small, from)
    val back = from - to
    val along = back / back.getDistance() * 15.dp.toPx() * small
    val across = Offset(-along.y, along.x)
    drawLine(color, to, to + along + across, stroke, StrokeCap.Round)
    drawLine(color, to, to + along - across, stroke, StrokeCap.Round)
}

/** Where a finger touches. */
private fun DrawScope.touch(color: Color, extra: Float, small: Float, at: Offset) = drawCircle(color, 15.dp.toPx() * small + extra, at)

/** A part of a preview that leads to its settings. No ripple: it is a picture, not a button. */
private fun Modifier.part(onTap: () -> Unit): Modifier = clickable(interactionSource = null, indication = null, onClick = onTap)

/** An icon with its name in the chosen label look. */
@Composable
private fun Labelled(s: LauncherSettings, name: String, showName: Boolean, modifier: Modifier, icon: @Composable () -> Unit) {
    val look = LocalIconStyle.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        icon()
        if (showName) {
            Text(
                name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                color = look.labelColor,
                style = TextStyle(
                    fontSize = s.labelSize.sp.sp,
                    fontFamily = look.labelFont,
                    shadow = if (look.labelShadow) Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 4f) else null,
                ),
                modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp),
            )
        }
    }
}

@Composable
private fun PageDots() {
    // White or dark for the wallpaper, whatever colour the names have.
    val color = if (LocalIconStyle.current.darkLabels) Color(LabelColor.INK.argb) else Color.White
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i ->
            Box(Modifier.size(width = if (i == 0) 16.dp else 6.dp, height = 6.dp).background(color.copy(alpha = if (i == 0) 1f else 0.5f), CircleShape))
        }
    }
}

/** The same tones as the dock itself (HomeScreen.kt). */
@Composable
private fun dockFill(look: DockBackground): Brush {
    val colors = KirieTheme.colors
    val frost = lerp(Color.White, colors.accent, 0.12f)
    val night = if (colors.dark) colors.ground else colors.ink
    return when (look) {
        DockBackground.NONE -> SolidColor(Color.Transparent)
        DockBackground.PAPER -> SolidColor(colors.sheet.copy(alpha = 0.95f))
        DockBackground.TRANSLUCENT -> SolidColor(frost.copy(alpha = 0.22f))
        DockBackground.GLASS -> Brush.verticalGradient(listOf(frost.copy(alpha = 0.40f), frost.copy(alpha = 0.22f)))
        DockBackground.INK -> SolidColor(night.copy(alpha = 0.62f))
    }
}

@Composable
private fun DockPreview(s: LauncherSettings, apps: List<AppInfo>) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 10.dp),
    ) {
        // The first apps are the everyday ones (phone, messages, camera), as on most docks.
        val docked = apps
        repeat(s.dockSlots) { i ->
            val app = docked.getOrNull(i)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (app != null) {
                    val icon = Modifier.size(minOf(s.iconSizeDp, 260 / s.dockSlots).dp)
                    if (s.dockBackground == DockBackground.PAPER && s.showDockLabels) {
                        // On the solid dock names take the surface's own text colour.
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(app.icon, contentDescription = null, modifier = icon)
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.ink, style = TextStyle(fontSize = s.labelSize.sp.sp, fontFamily = LocalIconStyle.current.labelFont), modifier = Modifier.padding(top = 6.dp))
                        }
                    } else {
                        Labelled(s, app.label, s.showDockLabels, Modifier) { Image(app.homeIcon, contentDescription = null, modifier = icon) }
                    }
                }
            }
        }
    }
}

/** The open drawer: its card, search field, tabs and first apps. [ring] marks one topic's part. */
@Composable
internal fun DrawerPreview(s: LauncherSettings, apps: List<AppInfo>, usage: AppUsage, ring: String?) {
    val mark = KirieTheme.colors.accent
    val visible = remember(apps, s.hiddenApps) { apps.filter { it.key !in s.hiddenApps } }
    // Worked out off the main thread, only for the order by colour, as in the drawer itself.
    val colours by produceState(emptyMap<String, Float>(), visible, s.drawerSort) {
        if (s.drawerSort == DrawerSort.COLOUR) value = withContext(Dispatchers.Default) { iconColourKeys(visible) }
    }
    val shown = remember(visible, s.drawerSort, usage, colours) {
        orderForDrawer(visible, s.drawerSort, { it.key }, { it.installedAt }, usage.launchCounts, usage.lastUsed, colours).take(56)
    }
    val onDark = s.drawerBackground == DrawerBackground.INK || s.drawerBackground == DrawerBackground.CLEAR
    PhoneFrame(s) {
        // Dark and Clear are dark whatever the phone's mode, as in the drawer itself.
        KirieTheme(s.accent, forceDark = onDark) {
            val colors = KirieTheme.colors
            val strength = s.drawerOpacity / 100f
            val corner = 28.dp
            val shape = RoundedCornerShape(topStart = corner, topEnd = corner)
            val clear = s.drawerBackground == DrawerBackground.CLEAR
            val card = when (s.drawerBackground) {
                DrawerBackground.PAPER -> colors.sheet
                DrawerBackground.TRANSLUCENT, DrawerBackground.INK -> colors.sheet.copy(alpha = strength)
                DrawerBackground.CLEAR -> Color.Black.copy(alpha = 0.15f + 0.6f * strength)
            }
            val tint = when (s.drawerTint) {
                DrawerTint.NONE -> Color.Transparent
                DrawerTint.ACCENT -> colors.accent.copy(alpha = if (clear) 0.28f else 0.16f)
                else -> Color(s.drawerTint.color).copy(alpha = if (clear) 0.28f else 0.16f)
            }
            Column(
                Modifier
                    .then(if (clear) Modifier else Modifier.padding(top = 48.dp).clip(shape))
                    .fillMaxSize()
                    .background(card)
                    .background(tint)
                    .padding(horizontal = 20.dp)
                    .padding(top = if (clear) 60.dp else 22.dp, bottom = 22.dp),
            ) {
                val field = Modifier.ring(mark, ring == "drawer-search", corner = 32.dp)
                if (s.searchBarPosition == SearchBarPosition.TOP) DrawerFieldPreview(Modifier.padding(bottom = 18.dp).then(field))
                DrawerTabsPreview(s, Modifier.padding(bottom = 18.dp).ring(mark, ring == "drawer-tabs", corner = 28.dp))
                if (s.drawerSuggested != SuggestedApps.OFF) {
                    // Other apps than the list starts with.
                    val row = shown.drop(s.drawerColumns).take(s.drawerColumns)
                    Box(Modifier.padding(bottom = 18.dp).background(colors.well, KirieShapes.Card).padding(vertical = 10.dp).ring(mark, ring == "drawer-suggested")) { DrawerGridPreview(s, row) }
                }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
                    if (s.drawerStyle == DrawerStyle.LIST) DrawerListPreview(shown) else DrawerGridPreview(s, shown)
                }
                if (s.searchBarPosition == SearchBarPosition.BOTTOM) DrawerFieldPreview(Modifier.padding(top = 14.dp).then(field))
            }
        }
    }
}

/** The drawer's tabs as they are set; nothing when there are none. */
@Composable
private fun DrawerTabsPreview(s: LauncherSettings, modifier: Modifier) {
    val names = buildList {
        addAll(s.drawerTabs.map { it.name.ifBlank { "Tab" } })
        if (s.drawerCategories) addAll(listOf("Social", "Games", "Work"))
        if (s.privateTab) add("Private")
    }
    if (names.isEmpty()) return
    val colors = KirieTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().clipToBounds().horizontalScroll(rememberScrollState(), enabled = false),
    ) {
        PreviewPill("All", colors.accentSoft, colors.onAccentSoft)
        names.forEach { PreviewPill(it, colors.well, colors.muted) }
    }
}

@Composable
private fun DrawerFieldPreview(modifier: Modifier) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().height(50.dp).background(colors.well, KirieShapes.Pill).padding(horizontal = 16.dp),
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(22.dp))
        Text("Search", style = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = colors.muted), modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun DrawerGridPreview(s: LauncherSettings, apps: List<AppInfo>) {
    val size = minOf(drawerIconDp(s), (300 / s.drawerColumns).dp)
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) {
        apps.take(s.drawerColumns * 7).chunked(s.drawerColumns).forEach { row ->
            Row {
                row.forEach { app ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(app.icon, contentDescription = null, modifier = Modifier.size(size))
                        if (s.drawerLabels) DrawerName(app.label, Modifier.padding(top = 4.dp))
                    }
                }
                repeat(s.drawerColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DrawerListPreview(apps: List<AppInfo>) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) {
        apps.take(12).forEach { app ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size(44.dp))
                DrawerName(app.label, Modifier.padding(start = 18.dp), 16.sp)
            }
        }
    }
}

@Composable
private fun DrawerName(name: String, modifier: Modifier, size: TextUnit = 12.sp) {
    Text(
        name,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFamily = LocalIconStyle.current.labelFont, fontSize = size, color = KirieTheme.colors.ink),
        modifier = modifier,
    )
}

@Composable
private fun PreviewPill(text: String, fill: Color, content: Color) {
    Box(Modifier.background(fill, KirieShapes.Pill).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(text, maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = content))
    }
}
