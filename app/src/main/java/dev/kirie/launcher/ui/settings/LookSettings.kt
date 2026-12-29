package dev.kirie.launcher.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.common.LocalLookTools
import dev.kirie.launcher.ui.home.ThemeExtras
import dev.kirie.launcher.ui.home.ThemeGrid
import dev.kirie.launcher.ui.theme.DeepGrey
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.MidGrey
import dev.kirie.launcher.ui.theme.PaleGrey
import dev.kirie.launcher.ui.theme.accentColor
import dev.kirie.launcher.ui.theme.family
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Home > Icons. */
@Composable
internal fun IconsTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
    Section("Icons", keywords = "themed monochrome") {
        StyleRow(s, onChange, apps)
        SwatchRow(
            "Shape",
            IconShape.entries,
            s.iconShape,
            ::iconShapeName,
            { v -> onChange { it.copy(iconShape = v) } },
            checkColor = { colors.onAccent },
            labelled = false,
            ring = false,
        ) { shape, isSelected ->
            // The phone's own shape can't be drawn here, so it shows as the usual squircle.
            val path = IconRenderer.path(if (shape == IconShape.SYSTEM) IconShape.SQUIRCLE else shape, size.minDimension).asComposePath()
            drawPath(path, if (isSelected) colors.accent else colors.well)
        }
        SliderRow("Size", s.iconSizeDp, LauncherSettings.ICON_SIZE_RANGE, step = LauncherSettings.ICON_SIZE_STEP, unit = " dp", onValue = { v -> onChange { it.copy(iconSizeDp = v) } })
        // Without a pack on the phone there is nothing to choose.
        if (packs.isNotEmpty()) {
            val options = listOf("") + packs.map { it.packageName }
            PillRow(
                "Icon pack", options, s.iconPack.takeIf { it in options } ?: "",
                { pkg -> packs.firstOrNull { it.packageName == pkg }?.label ?: "None" },
                { v -> onChange { it.copy(iconPack = v) } },
                // Their names are long.
                columns = 2,
            )
            if (s.iconPack in options && s.iconPack.isNotEmpty() && s.iconLook != IconLook.COLOUR) NoteText("Icons from the pack keep their own colours. The style is for the rest.")
        }
        DotsRows(s, onChange)
    }
}

/** The styles offered. White and Black are Black and white that stays so by day and night; themes set them. */
private val ICON_LOOKS = listOf(IconLook.COLOUR, IconLook.DARK, IconLook.MONO, IconLook.WALLPAPER, IconLook.GLASS, IconLook.CUT)

/** Every icon style, shown on one of the person's own apps. */
@Composable
private fun StyleRow(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val tools = LocalLookTools.current
    val dark = isSystemInDarkTheme()
    val app = remember(apps, s.hiddenApps) {
        val shown = previewApps(apps, s.hiddenApps)
        // One with a clear symbol and colours of its own.
        listOf("maps", "photos", "calendar").firstNotNullOfOrNull { part -> shown.firstOrNull { part in it.packageName } } ?: shown.firstOrNull()
    }
    val pictures by produceState(emptyMap<IconLook, ImageBitmap>(), app, s.iconShape, s.accent, dark, tools) {
        if (app != null) value = ICON_LOOKS.associateWith { look ->
            // Without the icon pack, which would look the same in all of them.
            tools?.icons(listOf(app), s.copy(iconLook = look, iconPack = ""), null, STYLE_PX)?.first() ?: app.icon
        }
    }
    val now = if (s.iconLook == IconLook.WHITE || s.iconLook == IconLook.BLACK) IconLook.MONO else s.iconLook
    BlockRow("Style", ICON_LOOKS.joinToString(" ", transform = ::iconLookName)) {
        RowText("Style", "", Modifier.padding(vertical = 6.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ICON_LOOKS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { look -> StyleChoice(look, pictures[look], look == now, launcherAccent(s), Modifier.weight(1f)) { onChange { it.copy(iconLook = look) } } }
                }
            }
        }
    }
}

@Composable
private fun StyleChoice(look: IconLook, picture: ImageBitmap?, chosen: Boolean, wallpaper: Color, modifier: Modifier, onSelect: () -> Unit) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(KirieShapes.Inner)
            .selectable(selected = chosen, role = Role.RadioButton) {
                if (!chosen) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onSelect()
            }
            .padding(vertical = 4.dp),
    ) {
        Box(
            Modifier.size(62.dp).border(2.dp, if (chosen) colors.accent else Color.Transparent, RoundedCornerShape(21.dp)).padding(4.dp)
                // These two only show what they are on a wallpaper.
                .background(if (look == IconLook.GLASS || look == IconLook.CUT) wallpaper else Color.Transparent, RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.size(44.dp))
        }
        Text(
            iconLookName(look),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = supportingStyle().copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal, color = if (chosen) colors.ink else colors.muted),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Pixels of an icon in the style row: sharp at 44 dp on most phones. */
private const val STYLE_PX = 144

/** Home > Folders: how a closed one looks. */
@Composable
internal fun FoldersTopic(s: LauncherSettings, onChange: Change) {
    val accent = launcherAccent(s)
    Section("Folders", keywords = "icons background") {
        EnumSegments("Folder icon", s.folderPreview, ::folderPreviewName, labelled = false) { v -> onChange { it.copy(folderPreview = v) } }
        SwatchRow(
            "Folder colour", FolderFill.entries, s.folderFill, ::folderFillName, { v -> onChange { it.copy(folderFill = v) } },
            checkColor = {
                when (it) {
                    FolderFill.INK -> Color.White
                    FolderFill.ACCENT -> if (accent.luminance() > 0.36f) Color.Black else Color.White
                    // On the page itself.
                    FolderFill.CLEAR -> MidGrey
                    else -> Color.Black
                }
            },
            labelled = false,
        ) { fill, _ ->
            when (fill) {
                FolderFill.FROSTED -> disc(GlassDisc)
                FolderFill.PAPER -> disc(SolidColor(PaleGrey), rim = true)
                FolderFill.ACCENT -> disc(SolidColor(accent))
                FolderFill.INK -> disc(SolidColor(DeepGrey), rim = true)
                FolderFill.CLEAR -> emptyDisc()
            }
        }
    }
}

/** The accents in the order they are offered: the wallpaper's own first. */
private val ACCENTS = listOf(Accent.WALLPAPER) + (Accent.entries - Accent.WALLPAPER)

/** More > Theme: whole looks in one tap, the accent, and how settings itself looks. */
@Composable
internal fun ThemeTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    Section("Theme", keywords = "appearance dark light mode palette material you motion speed") {
        BlockRow("Themes", ThemePreset.ALL.joinToString(" ") { it.title } + " wallpaper standard look") {
            if (inSearch()) RowText("Themes", "", Modifier.padding(vertical = 6.dp))
            ThemeGrid(s, apps) { preset -> onChange { preset.apply(it) } }
            ThemeExtras(s, { onChange { ThemePreset.standard(it) } }, Modifier.padding(top = 8.dp, bottom = 4.dp))
        }
        SwatchRow(
            "Accent colour",
            ACCENTS,
            s.accent,
            // Beside the others a single word has to do.
            { if (it == Accent.WALLPAPER) "Auto" else accentName(it) },
            { v -> onChange { it.copy(accent = v) } },
            checkColor = { if (accentColor(context, it, dark).luminance() > 0.36f) Color.Black else Color.White },
        ) { accent, _ ->
            // Whatever the wallpaper brings.
            if (accent == Accent.WALLPAPER) disc(RainbowDisc) else disc(SolidColor(accentColor(context, accent, dark)))
        }
        EnumSegments("Settings screen", s.settingsTheme, ::settingsThemeName) { v -> onChange { it.copy(settingsTheme = v) } }
        EnumSegments("Animations", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } }
    }
}

private val RainbowDisc = Brush.sweepGradient(
    listOf(0xFF7A3FC4, 0xFFD93025, 0xFFF29900, 0xFF188038, 0xFF1A73E8, 0xFF7A3FC4).map { Color(it) },
)

/** Label colours in the order they are offered: the one that suits any wallpaper first. */
private val LABEL_COLORS = listOf(LabelColor.AUTO) + (LabelColor.entries - LabelColor.AUTO)

/** Home > App names: the app names under the icons on the home screen. */
@Composable
internal fun NamesTopic(s: LauncherSettings, onChange: Change) {
    val colors = KirieTheme.colors
    Section("App names", keywords = "labels text dock") {
        SegmentedRow(
            "App names", listOf(null) + LabelSize.entries, s.labelSize.takeIf { s.showHomeLabels }, { if (it == null) "Off" else labelSizeName(it) },
            { v -> onChange { if (v == null) it.copy(showHomeLabels = false) else it.copy(showHomeLabels = true, labelSize = v) } },
            labelled = false,
        )
        SwatchRow(
            "Colour",
            LABEL_COLORS,
            s.labelColor,
            ::labelColorName,
            { v -> onChange { it.copy(labelColor = v) } },
            // Auto is half white, half dark, so its check is grey.
            checkColor = { if (it == LabelColor.AUTO) MidGrey else if (Color(it.argb).luminance() > 0.36f) Color.Black else Color.White },
            labelled = false,
        ) { c, _ ->
            // A rim in the well's tone keeps white and cream apart from the page.
            drawCircle(colors.well)
            val r = size.minDimension / 2 - 3.dp.toPx()
            if (c == LabelColor.AUTO) {
                val topLeft = Offset(center.x - r, center.y - r)
                val box = Size(r * 2, r * 2)
                drawArc(Color(LabelColor.WHITE.argb), 90f, 180f, useCenter = true, topLeft = topLeft, size = box)
                drawArc(Color(LabelColor.INK.argb), -90f, 180f, useCenter = true, topLeft = topLeft, size = box)
            } else {
                drawCircle(Color(c.argb), r)
            }
        }
        if (s.dockSlots > 0) SwitchRow("Names in the dock", "", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
    }
}

/** More > Font: the font of the whole app, each choice written in itself, all in view at once. */
@Composable
internal fun FontTopic(s: LauncherSettings, onChange: Change) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    Section("Font", keywords = "text type typeface letters app names widgets") {
        BlockRow("Font", AppFont.entries.joinToString(" ", transform = ::fontName)) {
            if (inSearch()) RowText("Font", "", Modifier.padding(top = 6.dp, bottom = 4.dp))
            Column(Modifier.padding(vertical = 4.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppFont.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { font ->
                            val on = font == s.font
                            val fill by animateColorAsState(if (on) colors.accent else Color.Transparent, KirieMotion.effects(), label = "font")
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(CircleShape)
                                    .background(fill)
                                    .selectable(on, role = Role.RadioButton) {
                                        if (!on) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        onChange { it.copy(font = font) }
                                    }
                                    .padding(horizontal = 16.dp),
                            ) {
                                Text(fontName(font), maxLines = 1, overflow = TextOverflow.Ellipsis, style = titleStyle().copy(fontFamily = font.family, color = if (on) colors.onAccent else colors.ink))
                            }
                        }
                    }
                }
            }
        }
    }
}
