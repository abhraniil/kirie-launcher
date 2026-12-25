package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.Style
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
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.FolderPreviewStyle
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

@Composable
internal fun IconsTopic(s: LauncherSettings, onChange: Change) {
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
        ) { shape, isSelected ->
            // The phone's own shape can't be drawn here, so it shows as the usual squircle.
            val path = IconRenderer.path(if (shape == IconShape.SYSTEM) IconShape.SQUIRCLE else shape, size.minDimension).asComposePath()
            drawPath(path, if (isSelected) colors.accent else colors.well)
        }
        DotsRows(s, onChange)
    }
    val packOptions = listOf("") + packs.map { it.packageName }
    val themedSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    Choices(
        "Icons",
        listOf(
            Pick(
                "Icon pack", Icons.Rounded.Style, packOptions, s.iconPack.takeIf { it in packOptions } ?: "",
                name = { pkg -> packs.firstOrNull { it.packageName == pkg }?.label ?: "None" },
                note = if (packs.isEmpty()) "None installed yet" else "",
            ) { v -> onChange { it.copy(iconPack = v) } },
            Toggle("Themed icons", Icons.Rounded.InvertColors, s.themedIcons && themedSupported, note = if (themedSupported) "" else "Needs Android 13", enabled = themedSupported) { v ->
                onChange { it.copy(themedIcons = v) }
            },
            Pick("Folder icon", Icons.Rounded.Folder, FolderPreviewStyle.entries, s.folderPreview, ::folderPreviewName) { v -> onChange { it.copy(folderPreview = v) } },
            Pick("Folder colour", Icons.Rounded.FolderOpen, FolderFill.entries, s.folderFill, ::folderFillName) { v -> onChange { it.copy(folderFill = v) } },
        ),
        keywords = "folders background",
    )
}

/** The accents in the order they are offered: the wallpaper's own first. */
private val ACCENTS = listOf(Accent.WALLPAPER) + (Accent.entries - Accent.WALLPAPER)

/** Extras > Theme. The settings screen itself is the preview: it changes colour at once. */
@Composable
internal fun ThemeTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = KirieTheme.colors.dark
    Section("Theme", keywords = "appearance dark light mode palette material you motion speed") {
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
        EnumSegments("Animations", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } }
        SwitchRow("Hide the status bar", "Swipe down from the top to see it", s.hideStatusBar) { v -> onChange { it.copy(hideStatusBar = v) } }
    }
}

/** Label colours in the order they are offered: the one that suits any wallpaper first. */
private val LABEL_COLORS = listOf(LabelColor.AUTO) + (LabelColor.entries - LabelColor.AUTO)

@Composable
internal fun LabelsTopic(s: LauncherSettings, onChange: Change) {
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
    }
}
