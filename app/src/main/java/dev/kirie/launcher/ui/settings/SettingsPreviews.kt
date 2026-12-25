package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerIconSize
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.NotificationDot
import dev.kirie.launcher.ui.home.FolderPreview
import dev.kirie.launcher.ui.home.HomeSearchBar
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.accentColor
import kotlin.math.roundToInt

/*
 * Live previews: the person's own apps and settings on a backdrop in their wallpaper's colour
 * (Android doesn't let an app read the wallpaper picture itself). They stay in place above a page's
 * settings, and TalkBack skips them. Each has the same height whatever is chosen, so a change never
 * moves the settings under the finger, and is drawn in the home screen's own theme, not the
 * settings'.
 */

/** How tall every preview is. */
private val PREVIEW_HEIGHT = 196.dp

/** How big things are in a preview, against real life. */
private const val PREVIEW_SCALE = 0.74f

/**
 * Lays the content out at its real size on a wider space, then draws it smaller. Content taller
 * than the preview is drawn smaller still, so all of it shows; with [fill] it gets exactly the
 * preview's space instead.
 */
private fun Modifier.shrunk(fill: Boolean): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val inner = (width / PREVIEW_SCALE).roundToInt()
    val placeable = measurable.measure(
        if (fill) Constraints.fixed(inner, (height / PREVIEW_SCALE).roundToInt()) else Constraints(minWidth = inner, maxWidth = inner),
    )
    val scale = if (fill) PREVIEW_SCALE else minOf(PREVIEW_SCALE, height / placeable.height.coerceAtLeast(1).toFloat())
    layout(width, height) {
        val x = ((width - placeable.width * scale) / 2).roundToInt()
        val y = ((height - placeable.height * scale) / 2).roundToInt()
        placeable.placeWithLayer(x, y) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/** Everyday apps to show first in previews, by a part of their package name. */
private val FAMILIAR = listOf("dialer", "messag", "chrome", "camera", "photos", "gallery", "maps", "calendar", "youtube", "clock", "music", "whatsapp")

/** Apps for a preview: the everyday ones first, then the rest, without hidden apps. */
private fun previewApps(apps: List<AppInfo>, hidden: Set<String>): List<AppInfo> {
    val shown = apps.filter { it.key !in hidden }
    val familiar = FAMILIAR.mapNotNull { part -> shown.firstOrNull { part in it.packageName } }
    return (familiar + shown).distinctBy { it.key }.take(20)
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

/** The rounded piece of screen every preview sits on. [over] is drawn on the wallpaper, under the content. */
@Composable
private fun Stage(accent: Accent, modifier: Modifier = Modifier, over: Modifier = Modifier, fill: Boolean = false, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .height(PREVIEW_HEIGHT)
            .clip(KirieShapes.Card)
            .wallpaper(wallpaperTones())
            .then(over)
            .clearAndSetSemantics { },
    ) {
        KirieTheme(accent) { Box(Modifier.fillMaxSize().shrunk(fill)) { content() } }
    }
}

/** The Home tab: the whole page as a little phone, and beside it the bottom of the screen up close. */
@Composable
internal fun HomeTabPreview(s: LauncherSettings, apps: List<AppInfo>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GridPreview(s, Modifier.height(PREVIEW_HEIGHT))
        HomePreview(s, apps, Modifier.weight(1f))
    }
}

/** The Home tab's little phone: the grid, the dock and the search bar where they really are. */
@Composable
private fun GridPreview(s: LauncherSettings, modifier: Modifier = Modifier) {
    val tones = wallpaperTones()
    val onWallpaper = if (LocalIconStyle.current.darkLabels) Color.Black else Color.White
    Canvas(
        modifier
            .aspectRatio(0.5f, matchHeightConstraintsFirst = true)
            .clip(KirieShapes.Card)
            .wallpaper(tones)
            .clearAndSetSemantics { },
    ) {
        val side = 6.dp.toPx() + s.edgePadding.dp * 0.25f * density
        val w = size.width - side * 2
        val gap = 5.dp.toPx()
        var top = 14.dp.toPx()
        var bottom = size.height - 9.dp.toPx()
        val barHeight = 10.dp.toPx()
        fun bar(y: Float) = drawRoundRect(onWallpaper.copy(alpha = 0.5f), Offset(side, y), Size(w, barHeight), CornerRadius(barHeight / 2))
        if (s.homeSearchBar && s.homeBarPosition == HomeBarPosition.TOP) {
            bar(top)
            top += barHeight + gap
        }
        if (s.homeSearchBar && s.homeBarPosition == HomeBarPosition.BELOW_DOCK) {
            bottom -= barHeight
            bar(bottom)
            bottom -= gap
        }
        if (s.dockSlots > 0) {
            val dock = 20.dp.toPx()
            bottom -= dock
            if (s.dockBackground != DockBackground.NONE) drawRoundRect(onWallpaper.copy(alpha = 0.22f), Offset(side, bottom), Size(w, dock), CornerRadius(8.dp.toPx()))
            val cell = w / s.dockSlots
            val icon = minOf(cell * 0.7f, 12.dp.toPx())
            repeat(s.dockSlots) { i ->
                drawRoundRect(onWallpaper.copy(alpha = 0.95f), Offset(side + cell * i + (cell - icon) / 2, bottom + (dock - icon) / 2), Size(icon, icon), CornerRadius(icon * 0.32f))
            }
            bottom -= gap
        }
        if (s.homeSearchBar && s.homeBarPosition == HomeBarPosition.ABOVE_DOCK) {
            bottom -= barHeight
            bar(bottom)
            bottom -= gap
        }
        val cellW = w / s.gridColumns
        val cellH = (bottom - top) / s.gridRows
        val icon = minOf(cellW, cellH) * 0.62f
        for (row in 0 until s.gridRows) for (column in 0 until s.gridColumns) {
            drawRoundRect(
                onWallpaper.copy(alpha = 0.72f),
                Offset(side + cellW * column + (cellW - icon) / 2, top + cellH * row + (cellH - icon) / 2),
                Size(icon, icon),
                CornerRadius(icon * 0.32f),
            )
        }
    }
}

/**
 * The bottom of the home screen: a row of apps (and a folder), page dots, the dock and the search
 * bar, in their real order.
 */
@Composable
internal fun HomePreview(s: LauncherSettings, apps: List<AppInfo>, modifier: Modifier = Modifier) {
    val shown = remember(apps, s.hiddenApps) { previewApps(apps, s.hiddenApps) }
    Stage(s.accent, modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp + s.edgePadding.dp.dp, vertical = 10.dp),
        ) {
            val bar: @Composable (HomeBarPosition) -> Unit = { at ->
                if (s.homeSearchBar && s.homeBarPosition == at) {
                    HomeSearchBar(s, onSearch = {}, onExtra = {}, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp))
                }
            }
            bar(HomeBarPosition.TOP)
            IconRow(s, shown, names = s.showHomeLabels, modifier = Modifier.padding(vertical = 8.dp))
            if (s.showPageIndicator) PageDots()
            bar(HomeBarPosition.ABOVE_DOCK)
            DockPreview(s, shown)
            bar(HomeBarPosition.BELOW_DOCK)
        }
    }
}

/** A row of apps ending in a folder, for the icon and label pages. */
@Composable
internal fun IconsPreview(s: LauncherSettings, apps: List<AppInfo>, names: Boolean, badges: DotStyle = DotStyle.OFF) {
    val shown = remember(apps, s.hiddenApps) { previewApps(apps, s.hiddenApps) }
    Stage(s.accent) {
        IconRow(s, shown, names, Modifier.padding(horizontal = 8.dp, vertical = 16.dp), badges = badges)
    }
}

@Composable
private fun IconRow(s: LauncherSettings, apps: List<AppInfo>, names: Boolean, modifier: Modifier = Modifier, badges: DotStyle = DotStyle.OFF) {
    // As many as fit at the real icon size.
    val columns = s.gridColumns.coerceIn(3, if (s.iconSizeDp > 56) 4 else 5)
    val iconSize = s.iconSizeDp.dp
    Row(modifier.fillMaxWidth()) {
        apps.take(columns - 1).forEachIndexed { i, app ->
            Labelled(s, app.label, names, Modifier.weight(1f)) {
                Box {
                    Image(app.icon, contentDescription = null, modifier = Modifier.size(iconSize))
                    if (badges != DotStyle.OFF && i % 2 == 0) NotificationDot(3 - i, badges, iconSize, Modifier.align(Alignment.TopEnd))
                }
            }
        }
        val inFolder = apps.drop(columns - 1).take(4)
        if (inFolder.isNotEmpty()) {
            Labelled(s, "Folder", names, Modifier.weight(1f)) { FolderPreview(inFolder, iconSize, onWallpaper = true) }
        }
    }
}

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
    val color = LocalIconStyle.current.labelColor
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i ->
            Box(Modifier.size(width = if (i == 0) 16.dp else 6.dp, height = 6.dp).background(color.copy(alpha = if (i == 0) 1f else 0.5f), CircleShape))
        }
    }
}

@Composable
private fun DockPreview(s: LauncherSettings, apps: List<AppInfo>) {
    if (s.dockSlots == 0) return
    if (s.dockDivider) {
        Box(Modifier.padding(horizontal = 24.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(LocalIconStyle.current.labelColor.copy(alpha = 0.4f)))
    }
    val colors = KirieTheme.colors
    // The same tones as the dock itself (HomeScreen.kt).
    val frost = lerp(Color.White, colors.accent, 0.12f)
    val night = if (colors.dark) colors.ground else colors.ink
    val fill = when (s.dockBackground) {
        DockBackground.NONE -> SolidColor(Color.Transparent)
        DockBackground.PAPER -> SolidColor(colors.sheet.copy(alpha = 0.95f))
        DockBackground.TRANSLUCENT -> SolidColor(frost.copy(alpha = 0.22f))
        DockBackground.GLASS -> Brush.verticalGradient(listOf(frost.copy(alpha = 0.40f), frost.copy(alpha = 0.22f)))
        DockBackground.INK -> SolidColor(night.copy(alpha = 0.62f))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .background(fill, KirieShapes.Card)
            .padding(horizontal = 6.dp, vertical = 10.dp),
    ) {
        // The dock shows other apps than the row above it, once there are enough.
        val docked = if (apps.size >= 16) apps.drop(8) else apps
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
                        Labelled(s, app.label, s.showDockLabels, Modifier) { Image(app.icon, contentDescription = null, modifier = icon) }
                    }
                }
            }
        }
    }
}

/** The top of the open drawer: its card, search field and first apps, a little smaller than life. */
@Composable
internal fun DrawerPreview(s: LauncherSettings, apps: List<AppInfo>, showTabs: Boolean = false) {
    val shown = remember(apps, s.hiddenApps) { previewApps(apps, s.hiddenApps) }
    val onDark = s.drawerBackground == DrawerBackground.INK || s.drawerBackground == DrawerBackground.CLEAR
    Stage(s.accent, fill = true) {
        // Dark and Clear are dark whatever the phone's mode, as in the drawer itself.
        KirieTheme(s.accent, forceDark = onDark) {
            val colors = KirieTheme.colors
            val strength = s.drawerOpacity / 100f
            val corner = s.drawerCorners.dp.dp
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
                    .then(if (clear) Modifier else Modifier.padding(start = 14.dp, end = 14.dp, top = 18.dp).clip(shape))
                    .fillMaxSize()
                    .background(card)
                    .background(tint)
                    .padding(16.dp),
            ) {
                if (s.searchBarPosition == SearchBarPosition.TOP) DrawerFieldPreview(Modifier.padding(bottom = 14.dp))
                if (showTabs) DrawerTabsPreview(s)
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.TopCenter) {
                    if (s.drawerStyle == DrawerStyle.LIST) DrawerListPreview(shown) else DrawerGridPreview(s, shown)
                }
                if (s.searchBarPosition == SearchBarPosition.BOTTOM) DrawerFieldPreview(Modifier.padding(top = 14.dp))
            }
        }
    }
}

/** The drawer's tabs as they are set; nothing when there are none. */
@Composable
private fun DrawerTabsPreview(s: LauncherSettings) {
    val names = buildList {
        addAll(s.drawerTabs.map { it.name.ifBlank { "Tab" } })
        if (s.drawerCategories) addAll(listOf("Social", "Games", "Work"))
        if (s.privateTab) add("Private")
    }
    if (names.isEmpty()) return
    val colors = KirieTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().clipToBounds().horizontalScroll(rememberScrollState(), enabled = false).padding(bottom = 12.dp),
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
        modifier = modifier.fillMaxWidth().height(40.dp).background(colors.well, KirieShapes.Pill).padding(horizontal = 14.dp),
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
        Text("Search", style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted), modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun DrawerGridPreview(s: LauncherSettings, apps: List<AppInfo>) {
    val size: Dp = (if (s.drawerIconSize == DrawerIconSize.SAME) s.iconSizeDp else s.drawerIconSize.dp).dp * 0.8f
    Column(verticalArrangement = Arrangement.spacedBy(s.drawerSpacing.dp.dp + 8.dp)) {
        apps.take(s.drawerColumns * 3).chunked(s.drawerColumns).forEach { row ->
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        apps.take(5).forEach { app ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                DrawerName(app.label, Modifier.padding(start = 14.dp))
            }
        }
    }
}

@Composable
private fun DrawerName(name: String, modifier: Modifier) {
    Text(
        name,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFamily = LocalIconStyle.current.labelFont, fontSize = 11.sp, color = KirieTheme.colors.ink),
        modifier = modifier,
    )
}

@Composable
private fun PreviewPill(text: String, fill: Color, content: Color) {
    Box(Modifier.background(fill, KirieShapes.Pill).padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(text, maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = content))
    }
}

/** The home screen's top with the wallpaper dim and the top shade as they are set. */
@Composable
internal fun WallpaperPreview(s: LauncherSettings, apps: List<AppInfo>) {
    val shown = remember(apps, s.hiddenApps) { previewApps(apps, s.hiddenApps) }
    val color = LocalIconStyle.current.labelColor
    val shade = if (s.topShade) Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.35f to Color.Transparent) else null
    Stage(
        s.accent,
        over = Modifier
            .background(Color.Black.copy(alpha = s.wallpaperDim / 100f))
            .then(if (shade != null) Modifier.background(shade) else Modifier),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp).padding(top = 14.dp, bottom = 20.dp)) {
            Text("12:30", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = color), modifier = Modifier.align(Alignment.Start).padding(start = 12.dp))
            Text("12:30", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 56.sp, letterSpacing = (-1.5).sp, color = color), modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
            IconRow(s, shown, names = s.showHomeLabels)
        }
    }
}
