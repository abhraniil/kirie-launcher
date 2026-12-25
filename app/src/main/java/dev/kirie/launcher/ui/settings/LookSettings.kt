package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.ui.theme.accentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Icons, their names, folders and notification dots: all that the preview of a row of apps shows. */
@Composable
internal fun IconsAndLabelsPage(s: LauncherSettings, onChange: Change) {
    IconsSection(s, onChange)
    LabelsSection(s, onChange)
    Section("Folders") {
        EnumSegments("Folder icon", s.folderPreview, ::folderPreviewName) { v -> onChange { it.copy(folderPreview = v) } }
        EnumSegments("Folder background", s.folderFill, ::folderFillName) { v -> onChange { it.copy(folderFill = v) } }
    }
    DotsSection(s, onChange)
}

@Composable
private fun IconsSection(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
    Section("Icons", note = "To rename one app or change its icon, long-press it and tap Edit.") {
        SliderRow("Icon size", s.iconSizeDp, LauncherSettings.ICON_SIZE_RANGE, step = LauncherSettings.ICON_SIZE_STEP, unit = " dp", onValue = { v -> onChange { it.copy(iconSizeDp = v) } })
        SwatchRow(
            "Icon shape",
            IconShape.entries,
            s.iconShape,
            ::iconShapeName,
            { v -> onChange { it.copy(iconShape = v) } },
            checkColor = { colors.onAccent },
        ) { shape, isSelected ->
            // The phone's own shape can't be drawn here, so it shows as the usual squircle.
            val path = IconRenderer.path(if (shape == IconShape.SYSTEM) IconShape.SQUIRCLE else shape, size.minDimension).asComposePath()
            drawPath(path, if (isSelected) colors.accent else colors.well)
        }
        val packOptions = listOf("") + packs.map { it.packageName }
        PickerRow(
            "Icon pack",
            packOptions,
            s.iconPack.takeIf { it in packOptions } ?: "",
            name = { pkg -> packs.firstOrNull { it.packageName == pkg }?.label ?: "None" },
            onSelect = { v -> onChange { it.copy(iconPack = v) } },
            description = if (packs.isEmpty()) "Install any Nova or ADW icon pack to choose it here" else "",
            enabled = packs.isNotEmpty(),
        )
        val themedSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        SwitchRow(
            "Themed icons",
            if (themedSupported) "One colour, for apps that offer it" else "Needs Android 13",
            s.themedIcons && themedSupported,
            enabled = themedSupported,
        ) { v -> onChange { it.copy(themedIcons = v) } }
    }
}

/** The accents in the order they are offered: the wallpaper's own first. */
private val ACCENTS = listOf(Accent.WALLPAPER) + (Accent.entries - Accent.WALLPAPER)

/** Extras > Theme. The settings screen itself is the preview: it changes colour at once. */
@Composable
internal fun ThemeSection(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = KirieTheme.colors.dark
    Section("Theme", keywords = "appearance dark light mode palette material you") {
        EnumSegments("Settings theme", s.settingsTheme, ::settingsThemeName) { v -> onChange { it.copy(settingsTheme = v) } }
        SwatchRow(
            "Accent colour",
            ACCENTS,
            s.accent,
            // Beside the others a single word has to do.
            { if (it == Accent.WALLPAPER) "Auto" else accentName(it) },
            { v -> onChange { it.copy(accent = v) } },
            checkColor = { if (accentColor(context, it, dark).luminance() > 0.36f) Color.Black else Color.White },
        ) { accent, _ -> drawCircle(accentColor(context, accent, dark)) }
    }
}

/** Label colours in the order they are offered: the one that suits any wallpaper first. */
private val LABEL_COLORS = listOf(LabelColor.AUTO) + (LabelColor.entries - LabelColor.AUTO)

@Composable
private fun LabelsSection(s: LauncherSettings, onChange: Change) {
    val colors = KirieTheme.colors
    Section("Labels", keywords = "app names text font") {
        SegmentedRow(
            "Font", LabelFont.entries, s.labelFont, ::labelFontName, { v -> onChange { it.copy(labelFont = v) } },
            // Each choice is written in its own typeface.
            font = {
                when (it) {
                    LabelFont.SYSTEM -> FontFamily.Default
                    LabelFont.GOTHIC -> Gothic
                    LabelFont.MINCHO -> Mincho
                }
            },
        )
        EnumSegments("Size", s.labelSize, ::labelSizeName) { v -> onChange { it.copy(labelSize = v) } }
        SwatchRow(
            "Colour",
            LABEL_COLORS,
            s.labelColor,
            ::labelColorName,
            { v -> onChange { it.copy(labelColor = v) } },
            // Auto is half white, half dark, so its check takes the accent.
            checkColor = { if (it == LabelColor.AUTO) colors.accent else if (Color(it.argb).luminance() > 0.36f) Color.Black else Color.White },
        ) { c, _ ->
            // A rim in the well's tone keeps white and cream apart from the tile.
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
        SwitchRow("Shadow", "Helps on busy wallpapers", s.labelShadow) { v -> onChange { it.copy(labelShadow = v) } }
    }
}

@Composable
internal fun MotionSection(s: LauncherSettings, onChange: Change) {
    Section("Motion", keywords = "animation") {
        EnumSegments("Speed", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } }
        EnumSegments("Opening apps", s.openAnimation, ::openAnimationName) { v -> onChange { it.copy(openAnimation = v) } }
    }
}
