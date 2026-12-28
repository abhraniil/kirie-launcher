package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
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
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.icons.IconRenderer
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
internal fun IconsTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
    val canTheme = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    Section("Icons") {
        SliderRow("Size", s.iconSizeDp, LauncherSettings.ICON_SIZE_RANGE, step = LauncherSettings.ICON_SIZE_STEP, unit = " dp", onValue = { v -> onChange { it.copy(iconSizeDp = v) } })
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
        }
        DotsRows(s, onChange)
        if (canTheme) SwitchRow("Themed icons", "In your wallpaper's colours", s.themedIcons) { v -> onChange { it.copy(themedIcons = v) } }
    }
}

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
internal fun ThemeTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    Section("Theme", keywords = "appearance dark light mode palette material you motion speed") {
        BlockRow("Themes", ThemePreset.ALL.joinToString(" ") { it.title }) {
            if (inSearch()) RowText("Themes", "", Modifier.padding(vertical = 6.dp))
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ThemePreset.ALL.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { preset -> PresetPicture(preset, preset.matches(s), Modifier.weight(1f)) { onChange { preset.apply(it) } } }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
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

/** A theme as a little phone: its wallpaper with a dock at the end. */
@Composable
private fun PresetPicture(preset: ThemePreset, chosen: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val colors = KirieTheme.colors
    val scene = remember(preset) { Brush.verticalGradient(preset.swatch.map { Color(it) }) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clip(KirieShapes.Inner).selectable(selected = chosen, role = Role.RadioButton, onClick = onSelect).padding(vertical = 5.dp),
    ) {
        Canvas(Modifier.padding(horizontal = 5.dp).fillMaxWidth().height(if (LocalShortPage.current) 74.dp else 92.dp)) {
            val round = CornerRadius(16.dp.toPx())
            drawRoundRect(scene, cornerRadius = round)
            val edge = 7.dp.toPx()
            val dock = Size(size.width - edge * 2, 18.dp.toPx())
            val top = size.height - edge - dock.height
            drawRoundRect(Color.White.copy(alpha = 0.4f), Offset(edge, top), dock, CornerRadius(7.dp.toPx()))
            val app = 9.dp.toPx()
            val gap = (dock.width - app * 4) / 5
            repeat(4) { i -> drawRoundRect(Color.White, Offset(edge + gap + i * (app + gap), top + (dock.height - app) / 2), Size(app, app), CornerRadius(3.dp.toPx())) }
            if (chosen) {
                val out = 3.dp.toPx()
                drawRoundRect(colors.accent, Offset(-out, -out), Size(size.width + out * 2, size.height + out * 2), CornerRadius(19.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        }
        Text(
            preset.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = supportingStyle().copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal, color = if (chosen) colors.ink else colors.muted),
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** Label colours in the order they are offered: the one that suits any wallpaper first. */
private val LABEL_COLORS = listOf(LabelColor.AUTO) + (LabelColor.entries - LabelColor.AUTO)

/** Home > Names: the app names under the icons on the home screen. */
@Composable
internal fun NamesTopic(s: LauncherSettings, onChange: Change) {
    val colors = KirieTheme.colors
    Section("Names", keywords = "app labels text") {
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
        // The dock's own page has this too; whoever looks for names looks here.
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
                                    .heightIn(min = 44.dp)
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
