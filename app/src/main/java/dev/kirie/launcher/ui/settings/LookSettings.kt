package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.FolderPreviewStyle
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.accentColor
import dev.kirie.launcher.ui.theme.family
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Home > Icons. */
@Composable
internal fun IconsTopic(s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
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
        ) { shape, isSelected ->
            // The phone's own shape can't be drawn here, so it shows as the usual squircle.
            val path = IconRenderer.path(if (shape == IconShape.SYSTEM) IconShape.SQUIRCLE else shape, size.minDimension).asComposePath()
            drawPath(path, if (isSelected) colors.accent else colors.well)
        }
        val packOptions = listOf("") + packs.map { it.packageName }
        PickerRow(
            "Icon pack", packOptions, s.iconPack.takeIf { it in packOptions } ?: "",
            { pkg -> packs.firstOrNull { it.packageName == pkg }?.label ?: "None" },
            { v -> onChange { it.copy(iconPack = v) } },
            optionNote = { if (it.isEmpty() && packs.isEmpty()) "Packs you install show here" else "" },
        )
        NavRow("More", "Dots, folders, themed") { open("icons/more") }
    }
}

/** Home > Icons > Dots and folders. */
@Composable
internal fun DotsAndFoldersTopic(s: LauncherSettings, onChange: Change) {
    val themedSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    Section("Dots and folders", keywords = "icons notification badge background") {
        DotsRows(s, onChange)
        SwitchRow("Themed icons", if (themedSupported) "" else "Needs Android 13", s.themedIcons && themedSupported, enabled = themedSupported) { v -> onChange { it.copy(themedIcons = v) } }
        PickerRow("Folder icon", FolderPreviewStyle.entries, s.folderPreview, ::folderPreviewName, { v -> onChange { it.copy(folderPreview = v) } })
        PickerRow("Folder colour", FolderFill.entries, s.folderFill, ::folderFillName, { v -> onChange { it.copy(folderFill = v) } })
    }
}

/** The accents in the order they are offered: the wallpaper's own first. */
private val ACCENTS = listOf(Accent.WALLPAPER) + (Accent.entries - Accent.WALLPAPER)

/** More > Theme. The settings screen itself is the preview: it changes at once. */
@Composable
internal fun ThemeTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = KirieTheme.colors.dark
    Section("Theme", keywords = "appearance dark light mode palette material you motion speed") {
        BlockRow("Settings theme", "auto white black") {
            if (inSearch()) RowText("Settings theme", "", Modifier.padding(vertical = 6.dp))
            Row(Modifier.padding(bottom = 18.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsTheme.entries.forEach { theme ->
                    ThemePicture(theme, theme == s.settingsTheme, Modifier.weight(1f)) { onChange { it.copy(settingsTheme = theme) } }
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
        ) { accent, _ -> drawCircle(accentColor(context, accent, dark)) }
        EnumSegments("Animations", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } }
        SwitchRow("Hide the status bar", "", s.hideStatusBar) { v -> onChange { it.copy(hideStatusBar = v) } }
    }
}

/** One settings theme as a little page of text: white, black, or half of each. */
@Composable
private fun ThemePicture(theme: SettingsTheme, chosen: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val colors = KirieTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clip(KirieShapes.Card).selectable(selected = chosen, role = Role.RadioButton, onClick = onSelect).padding(vertical = 6.dp),
    ) {
        val shape = RoundedCornerShape(20.dp)
        Canvas(
            Modifier
                .size(96.dp, 168.dp)
                .clip(shape)
                .border(if (chosen) 3.dp else 1.5.dp, if (chosen) colors.accent else colors.muted.copy(alpha = 0.4f), shape),
        ) {
            drawRect(if (theme == SettingsTheme.BLACK) Color.Black else Color.White)
            if (theme == SettingsTheme.AUTO) drawRect(Color.Black, Offset(size.width / 2, 0f), Size(size.width / 2, size.height))
            val line = when (theme) {
                SettingsTheme.AUTO -> Color(0xFF8A8D91)
                SettingsTheme.WHITE -> Color(0xFF3C3E42)
                SettingsTheme.BLACK -> Color(0xFFD0D2D6)
            }
            listOf(0.55f, 0.8f, 0.7f, 0.76f, 0.62f).forEachIndexed { i, part ->
                drawRoundRect(line, Offset(16.dp.toPx(), (22 + i * 23).dp.toPx()), Size((size.width - 32.dp.toPx()) * part, 7.dp.toPx()), CornerRadius(4.dp.toPx()))
            }
        }
        Text(
            settingsThemeName(theme),
            style = titleStyle().copy(fontSize = 14.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium, color = if (chosen) colors.accent else colors.ink),
            modifier = Modifier.padding(top = 10.dp),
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
            // Auto is half white, half dark, so its check takes the accent.
            checkColor = { if (it == LabelColor.AUTO) colors.accent else if (Color(it.argb).luminance() > 0.36f) Color.Black else Color.White },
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
