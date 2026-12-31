package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppPanel
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.LookPage
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.StarterLook
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.LocalAppsByKey as LocalLookApps
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.LocalLookTools
import dev.kirie.launcher.ui.settings.PillButton
import dev.kirie.launcher.ui.settings.SwitchRow
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.wallpaper.ThemeWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A starter look as it would be on this phone: its page, and the apps of the dock. */
@Immutable
class LookPicture(val look: StarterLook, val page: LookPage, val dock: List<AppInfo>)

/** The starter looks, each drawn with the person's own apps. Nothing changes before the button is tapped. */
@Composable
fun StarterLooksSheet(
    settings: LauncherSettings,
    pictures: List<LookPicture>,
    appsByKey: Map<String, AppInfo>,
    /** The look in use, which can be taken off again. */
    applied: StarterLook?,
    selected: StarterLook,
    onSelect: (StarterLook) -> Unit,
    onUse: (StarterLook, wallpaper: Boolean) -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) = KirieSettingsTheme {
    val colors = KirieTheme.colors
    var wallpaper by rememberSaveable { mutableStateOf(true) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val across = if (maxWidth >= 600.dp) pictures.size.coerceAtLeast(1) else 3
        val most = maxHeight * 0.9f
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close", onClick = onClose))
        KirieSheet(
            // Keeps a tap on the sheet from closing it.
            Modifier.widthIn(max = 720.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
            RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        ) {
            Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp)) {
                Text(
                    "Starter looks",
                    maxLines = 1,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = colors.ink),
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "${selected.about}. Added as a new first page.",
                    maxLines = 2,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pictures.chunked(across).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { picture ->
                                LookCard(picture, settings, appsByKey, picture.look == selected, Modifier.weight(1f)) { onSelect(picture.look) }
                            }
                            repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    SwitchRow("Use its wallpaper", "Android can't bring your old one back", wallpaper) { wallpaper = it }
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (applied != null) PillButton("Undo ${applied.title}", onRemove, Modifier.weight(1f), primary = false)
                    PillButton("Use ${selected.title}", { onUse(selected, wallpaper) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** A small picture of the look with its name. The chosen one has a ring. */
@Composable
private fun LookCard(
    picture: LookPicture,
    settings: LauncherSettings,
    appsByKey: Map<String, AppInfo>,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = KirieTheme.colors
    val tools = LocalLookTools.current
    val look = picture.look
    val styled = remember(settings, look) { look.apply(settings) }
    // The apps on the page and dock, in the icon style of the look.
    val apps = remember(picture, appsByKey) {
        val onPage = picture.page.items.flatMap { item ->
            when (item) {
                is HomeItem.App -> listOf(item.appKey)
                is HomeItem.Builtin -> AppPanel.decode(picture.page.contents[item.id]).apps
                else -> emptyList()
            }
        }
        (onPage.mapNotNull { appsByKey[it] } + picture.dock).distinctBy { it.key }
    }
    val icons by produceState(emptyMap<String, ImageBitmap>(), apps, styled, tools) {
        value = apps.map { it.key }.zip(tools?.icons(apps, styled, look.wallpaper, ICON_PX) ?: apps.map { it.icon }).toMap()
    }
    val wallpaper by produceState<ImageBitmap?>(null, look) {
        value = withContext(Dispatchers.Default) { look.wallpaper.draw(THUMB_WIDTH, THUMB_HEIGHT).asImageBitmap() }
    }
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${look.title}: ${look.about}" }
            .padding(bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .widthIn(max = 104.dp)
                .border(2.5.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(20.dp))
                .padding(5.dp),
        ) {
            CompositionLocalProvider(LocalLookApps provides appsByKey) {
                LookPreview(picture, styled, wallpaper, icons, Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)))
            }
        }
        Text(
            look.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, color = colors.ink),
            modifier = Modifier.padding(vertical = 2.dp).clearAndSetSemantics { },
        )
    }
}

/**
 * A whole phone screen of the look, drawn at its real size and shrunk as one to the width it gets.
 * [icons] are by app key, already in the look's style.
 */
@Composable
internal fun LookPreview(picture: LookPicture, settings: LauncherSettings, wallpaper: ImageBitmap?, icons: Map<String, ImageBitmap>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(PHONE_WIDTH / PHONE_HEIGHT).clearAndSetSemantics { }) {
        val scale = maxWidth.value / PHONE_WIDTH
        val density = LocalDensity.current.density * scale
        CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
            Box(Modifier.requiredSize(PHONE_WIDTH.dp, PHONE_HEIGHT.dp)) {
                if (wallpaper != null) Image(wallpaper, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Box(Modifier.fillMaxSize().background(Color(picture.look.wallpaper.accent)))
                PhoneFace(picture, settings, icons)
            }
        }
    }
}

@Composable
private fun PhoneFace(picture: LookPicture, settings: LauncherSettings, icons: Map<String, ImageBitmap>) {
    val wall: ThemeWallpaper = picture.look.wallpaper
    val style = IconStyle(darkLabels = wall.light, lightWallpaper = wall.light)
    Column(Modifier.fillMaxSize().padding(top = 34.dp, bottom = 18.dp, start = 8.dp, end = 8.dp)) {
        if (settings.homeSearchBar && settings.homeBarPosition == HomeBarPosition.TOP) SearchPill()
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val cellW = maxWidth / settings.gridColumns
            val cellH = maxHeight / settings.gridRows
            picture.page.items.forEach { item ->
                val slot = item.slot as? Slot.Home ?: return@forEach
                val cells = DpSize(cellW * item.spanX, cellH * item.spanY)
                Box(Modifier.offset(cellW * slot.x, cellH * slot.y).size(cells.width, cells.height), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalIconStyle provides style) {
                        when (item) {
                            is HomeItem.App -> icons[item.appKey]?.let { Image(it, contentDescription = null, modifier = Modifier.size(settings.iconSizeDp.dp)) }
                            is HomeItem.Builtin -> LookWidgetFace(item, cells, picture, icons)
                            else -> Unit
                        }
                    }
                }
            }
        }
        if (settings.homeSearchBar && settings.homeBarPosition == HomeBarPosition.ABOVE_DOCK) SearchPill()
        if (picture.dock.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .then(if (settings.dockBackground == DockBackground.NONE) Modifier else Modifier.background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(28.dp)))
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                picture.dock.forEach { app -> icons[app.key]?.let { Image(it, contentDescription = null, modifier = Modifier.size(minOf(settings.iconSizeDp, 52).dp)) } }
            }
        }
        if (settings.homeSearchBar && settings.homeBarPosition == HomeBarPosition.BELOW_DOCK) SearchPill()
    }
}

@Composable
private fun LookWidgetFace(item: HomeItem.Builtin, cells: DpSize, picture: LookPicture, icons: Map<String, ImageBitmap>) {
    val accent = Color(picture.look.wallpaper.accent)
    // As on the home screen: the card colour the look chose, else the tones of its wallpaper.
    val tones = remember(accent, item.tone) { plainLook(item.tone, accent, picture.look.wallpaper.light) ?: tonalLook(accent, dark = !picture.look.wallpaper.light) }
    CompositionLocalProvider(LocalWidgetLook provides tones) {
        if (item.kind == KirieWidget.APP_PANEL) {
            val panel = AppPanel.decode(picture.page.contents[item.id])
            val apps = LocalLookApps.current.let { byKey -> panel.apps.mapNotNull { key -> byKey[key]?.let { app -> app.copy(icon = icons[key] ?: app.icon) } } }
            Glass(corners = CardCorners) { AppPanelFace(panel.name, apps) { _, _ -> } }
        } else {
            WidgetPreview(item.kind, 1f, size = if (item.spanX > item.spanY * 2) widgetSize(item.kind, cells).let { DpSize(cells.width, it.height.coerceAtMost(cells.height)) } else widgetSize(item.kind, cells))
        }
    }
}

@Composable
private fun SearchPill() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).height(46.dp).background(Color.White.copy(alpha = 0.28f), CircleShape))
}

private const val PHONE_WIDTH = 360f
private const val PHONE_HEIGHT = 780f
private const val THUMB_WIDTH = 270
private const val THUMB_HEIGHT = 585
private const val ICON_PX = 96
