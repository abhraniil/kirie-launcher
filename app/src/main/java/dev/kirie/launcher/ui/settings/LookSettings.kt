package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.PageEffect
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
internal fun IconsPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    val colors = KirieTheme.colors
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
    IconsPreview(s, apps, names = s.showHomeLabels)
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
    Section("Folders") {
        EnumSegments("Folder icon", s.folderPreview, ::folderPreviewName) { v -> onChange { it.copy(folderPreview = v) } }
        EnumSegments("Folder background", s.folderFill, ::folderFillName) { v -> onChange { it.copy(folderFill = v) } }
        SwitchRow("Swipe up to open the first app", "On a home screen folder. A tap still opens the folder", s.folderSwipe) { v -> onChange { it.copy(folderSwipe = v) } }
    }
}

@Composable
internal fun AccentPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val live = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    AccentPreview()
    Section("Accent colour", keywords = "theme palette material you") {
        AccentFromWallpaper(
            colour = accentColor(context, Accent.WALLPAPER, dark),
            description = if (live) "Changes with your wallpaper" else "Needs Android 12, red until then",
            isSelected = s.accent == Accent.WALLPAPER,
        ) { onChange { it.copy(accent = Accent.WALLPAPER) } }
        SwatchRow(
            "Or always the same",
            Accent.entries.filter { it != Accent.WALLPAPER },
            s.accent,
            ::accentName,
            { v -> onChange { it.copy(accent = v) } },
            checkColor = { if (accentColor(context, it, dark).luminance() > 0.36f) Color.Black else Color.White },
        ) { accent, _ -> drawCircle(accentColor(context, accent, dark)) }
    }
}

/** The first and usual choice: the accent Android takes from the wallpaper. */
@Composable
private fun AccentFromWallpaper(colour: Color, description: String, isSelected: Boolean, onSelect: () -> Unit) {
    val onColour = if (colour.luminance() > 0.36f) Color.Black else Color.White
    SettingRow(
        "From wallpaper",
        description,
        Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect),
        icon = Icons.Rounded.Wallpaper,
    ) {
        Box(Modifier.size(44.dp).background(colour, CircleShape), contentAlignment = Alignment.Center) {
            if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = onColour, modifier = Modifier.size(24.dp))
        }
    }
}

/** Label colours in the order they are offered: the one that suits any wallpaper first. */
private val LABEL_COLORS = listOf(LabelColor.AUTO) + (LabelColor.entries - LabelColor.AUTO)

@Composable
internal fun LabelFontPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val colors = KirieTheme.colors
    IconsPreview(s, apps, names = true)
    Section("Label font", keywords = "app names text") {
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
internal fun MotionPage(s: LauncherSettings, onChange: Change) {
    Section("Motion", keywords = "animation") {
        EnumSegments("Speed", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } }
        EnumSegments("Opening apps", s.openAnimation, ::openAnimationName) { v -> onChange { it.copy(openAnimation = v) } }
        PickerRow("Swiping between pages", PageEffect.entries, s.pageEffect, ::pageEffectName, { v -> onChange { it.copy(pageEffect = v) } })
    }
}
