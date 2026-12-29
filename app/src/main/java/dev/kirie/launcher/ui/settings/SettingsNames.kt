package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AnimationSpeed
import dev.kirie.launcher.data.AppFont
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.EdgePadding
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.FolderPreviewStyle
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.data.SuggestedApps

// What each choice is called on screen. Stored values keep their old names.

// Home

internal fun edgePaddingName(v: EdgePadding) = when (v) {
    EdgePadding.NONE -> "None"; EdgePadding.SMALL -> "Small"; EdgePadding.MEDIUM -> "Medium"; EdgePadding.LARGE -> "Large"
}

internal fun dockBackgroundName(v: DockBackground) = when (v) {
    DockBackground.NONE -> "None"; DockBackground.PAPER -> "Solid"; DockBackground.TRANSLUCENT -> "Clear"
    DockBackground.GLASS -> "Glass"; DockBackground.INK -> "Dark"
}

internal fun barStyleName(v: HomeBarStyle) = when (v) {
    HomeBarStyle.PIXEL -> "Pixel"; HomeBarStyle.GLASS -> "Glass"; HomeBarStyle.LIGHT -> "Light"
    HomeBarStyle.DARK -> "Dark"; HomeBarStyle.ACCENT -> "Accent"
}

internal fun barPositionName(v: HomeBarPosition) = when (v) {
    HomeBarPosition.TOP -> "Top"; HomeBarPosition.ABOVE_DOCK -> "Middle"; HomeBarPosition.BELOW_DOCK -> "Bottom"
}

internal fun barTapName(v: HomeBarTap) = when (v) {
    HomeBarTap.GOOGLE_APP -> "Google app"; HomeBarTap.BROWSER -> "Browser"; HomeBarTap.KIRIE -> "Kirie search"
}

// Drawer

internal fun drawerSortName(v: DrawerSort) = when (v) {
    DrawerSort.A_TO_Z -> "A to Z"; DrawerSort.MOST_USED -> "Most used"; DrawerSort.RECENT -> "Recent"
    DrawerSort.NEWEST -> "Newest"; DrawerSort.COLOUR -> "Colour"
}

internal fun drawerStyleName(v: DrawerStyle) = when (v) {
    DrawerStyle.GRID -> "Grid"; DrawerStyle.LIST -> "List"; DrawerStyle.PAGED -> "Pages"
}

internal fun drawerBackgroundName(v: DrawerBackground) = when (v) {
    DrawerBackground.PAPER -> "Solid"; DrawerBackground.TRANSLUCENT -> "Glass"
    DrawerBackground.INK -> "Dark"; DrawerBackground.CLEAR -> "Clear"
}

internal fun suggestedName(v: SuggestedApps) = when (v) {
    SuggestedApps.OFF -> "Off"; SuggestedApps.MOST_USED -> "Most used"; SuggestedApps.RECENT -> "Recent"; SuggestedApps.FOR_NOW -> "For now"
}

internal fun drawerTintName(v: DrawerTint) = when (v) {
    DrawerTint.NONE -> "None"; DrawerTint.ACCENT -> "Accent"; DrawerTint.SAKURA -> "Pink"; DrawerTint.MATCHA -> "Green"
    DrawerTint.INDIGO -> "Blue"; DrawerTint.KINCHA -> "Gold"; DrawerTint.SUMI -> "Dark"
}

internal fun searchPositionName(v: SearchBarPosition) = when (v) {
    SearchBarPosition.TOP -> "Top"; SearchBarPosition.BOTTOM -> "Bottom"; SearchBarPosition.HIDDEN -> "Hidden"
}

// Look

internal fun settingsThemeName(v: SettingsTheme) = when (v) {
    SettingsTheme.AUTO -> "Auto"; SettingsTheme.WHITE -> "White"; SettingsTheme.BLACK -> "Black"
}

internal fun iconLookName(v: IconLook) = when (v) {
    IconLook.COLOUR -> "Colour"; IconLook.DARK -> "Dark"; IconLook.WALLPAPER -> "Wallpaper"
    IconLook.GLASS -> "Glass"; IconLook.CUT -> "Paper cut"; IconLook.PLAIN -> "Plain"; IconLook.LINES -> "Lines"
    IconLook.MONO, IconLook.WHITE, IconLook.BLACK -> "Mono"
}

internal fun iconShapeName(v: IconShape) = when (v) {
    IconShape.SYSTEM -> "Phone"; IconShape.CIRCLE -> "Circle"; IconShape.SQUIRCLE -> "Squircle"
    IconShape.ROUNDED -> "Rounded"; IconShape.SQUARE -> "Square"; IconShape.TEARDROP -> "Drop"
}

internal fun folderPreviewName(v: FolderPreviewStyle) = when (v) {
    FolderPreviewStyle.GRID -> "Grid"; FolderPreviewStyle.STACK -> "Stack"; FolderPreviewStyle.BIG -> "One big"
}

internal fun folderFillName(v: FolderFill) = when (v) {
    FolderFill.FROSTED -> "Frosted"; FolderFill.PAPER -> "Solid"; FolderFill.ACCENT -> "Accent"
    FolderFill.INK -> "Dark"; FolderFill.CLEAR -> "Clear"
}

internal fun accentName(v: Accent) = when (v) {
    Accent.VERMILION -> "Red"; Accent.INDIGO -> "Blue"; Accent.MATCHA -> "Green"
    Accent.SAKURA -> "Pink"; Accent.KINCHA -> "Gold"; Accent.WALLPAPER -> "From wallpaper"
}

internal fun fontName(v: AppFont) = when (v) {
    AppFont.FIGTREE -> "Figtree"; AppFont.PHONE -> "Phone's own"; AppFont.INTER -> "Inter"; AppFont.OUTFIT -> "Outfit"
    AppFont.NUNITO -> "Nunito"; AppFont.SPACE_GROTESK -> "Grotesk"; AppFont.ATKINSON -> "Atkinson"; AppFont.CONDENSED -> "Condensed"
    AppFont.LITERATA -> "Serif"; AppFont.SLAB -> "Slab"; AppFont.MONO -> "Mono"; AppFont.HANDWRITTEN -> "Handwritten"
}

internal fun labelSizeName(v: LabelSize) = when (v) {
    LabelSize.SMALL -> "Small"; LabelSize.MEDIUM -> "Medium"; LabelSize.LARGE -> "Large"
}

internal fun labelColorName(v: LabelColor) = when (v) {
    LabelColor.AUTO -> "Auto"; LabelColor.WHITE -> "White"; LabelColor.WASHI -> "Cream"
    LabelColor.INK -> "Dark"; LabelColor.VERMILION -> "Coral"
}

internal fun speedName(v: AnimationSpeed) = when (v) {
    AnimationSpeed.RELAXED -> "Relaxed"; AnimationSpeed.NORMAL -> "Normal"; AnimationSpeed.BRISK -> "Brisk"
}

internal fun pageEffectName(v: PageEffect) = when (v) {
    PageEffect.SLIDE -> "Slide"; PageEffect.FOLD -> "Fold"; PageEffect.FADE -> "Fade"
    PageEffect.STACK -> "Stack"; PageEffect.ZOOM -> "Zoom"; PageEffect.SWING -> "Swing"
}

internal fun dotStyleName(v: DotStyle) = when (v) {
    DotStyle.OFF -> "Off"; DotStyle.DOT -> "Dot"; DotStyle.COUNT -> "Number"
}
