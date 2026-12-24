package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AnimationSpeed
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.DrawerAnimation
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerCorners
import dev.kirie.launcher.data.DrawerIconSize
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerSpacing
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.DrawerTint
import dev.kirie.launcher.data.EdgePadding
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.FolderPreviewStyle
import dev.kirie.launcher.data.HomeBarLogo
import dev.kirie.launcher.data.HomeBarPosition
import dev.kirie.launcher.data.HomeBarStyle
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.OpenAnimation
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.SuggestedApps

// What each choice is called on screen. Stored values keep their old names.

// Home

internal fun edgePaddingName(v: EdgePadding) = when (v) {
    EdgePadding.NONE -> "None"; EdgePadding.SMALL -> "S"; EdgePadding.MEDIUM -> "M"; EdgePadding.LARGE -> "L"
}

internal fun edgePaddingWord(v: EdgePadding) = when (v) {
    EdgePadding.NONE -> "No"; EdgePadding.SMALL -> "Small"; EdgePadding.MEDIUM -> "Medium"; EdgePadding.LARGE -> "Large"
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
    HomeBarPosition.TOP -> "Top"; HomeBarPosition.ABOVE_DOCK -> "Above dock"; HomeBarPosition.BELOW_DOCK -> "Below dock"
}

internal fun barTapName(v: HomeBarTap) = when (v) {
    HomeBarTap.GOOGLE_APP -> "Google app"; HomeBarTap.BROWSER -> "Browser"; HomeBarTap.KIRIE -> "Kirie search"
}

internal fun barLogoName(v: HomeBarLogo) = when (v) {
    HomeBarLogo.ENGINE -> "Engine"; HomeBarLogo.KIRIE -> "Kirie"; HomeBarLogo.MAGNIFIER -> "Loupe"; HomeBarLogo.NONE -> "None"
}

// Drawer

internal fun drawerSortName(v: DrawerSort) = when (v) {
    DrawerSort.A_TO_Z -> "A–Z"; DrawerSort.MOST_USED -> "Used"; DrawerSort.RECENT -> "Recent"
    DrawerSort.NEWEST -> "New"; DrawerSort.COLOUR -> "Colour"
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

internal fun drawerAnimationName(v: DrawerAnimation) = when (v) {
    DrawerAnimation.RISE -> "Rise"; DrawerAnimation.SLIDE -> "Slide"; DrawerAnimation.FADE -> "Fade"; DrawerAnimation.ZOOM -> "Zoom"
}

internal fun drawerTintName(v: DrawerTint) = when (v) {
    DrawerTint.NONE -> "None"; DrawerTint.ACCENT -> "Accent"; DrawerTint.SAKURA -> "Sakura"; DrawerTint.MATCHA -> "Matcha"
    DrawerTint.INDIGO -> "Indigo"; DrawerTint.KINCHA -> "Gold"; DrawerTint.SUMI -> "Charcoal"
}

internal fun drawerCornersName(v: DrawerCorners) = when (v) {
    DrawerCorners.SQUARE -> "Square"; DrawerCorners.SOFT -> "Soft"; DrawerCorners.ROUND -> "Round"
}

internal fun drawerIconSizeName(v: DrawerIconSize) = when (v) {
    DrawerIconSize.SAME -> "As home"; DrawerIconSize.SMALL -> "S"; DrawerIconSize.MEDIUM -> "M"; DrawerIconSize.LARGE -> "L"
}

internal fun drawerSpacingName(v: DrawerSpacing) = when (v) {
    DrawerSpacing.COMPACT -> "Tight"; DrawerSpacing.NORMAL -> "Normal"; DrawerSpacing.AIRY -> "Airy"
}

internal fun searchPositionName(v: SearchBarPosition) = when (v) {
    SearchBarPosition.TOP -> "Top"; SearchBarPosition.BOTTOM -> "Bottom"; SearchBarPosition.HIDDEN -> "Hidden"
}

// Look

internal fun iconShapeName(v: IconShape) = when (v) {
    IconShape.SYSTEM -> "Phone"; IconShape.CIRCLE -> "Circle"; IconShape.SQUIRCLE -> "Squircle"
    IconShape.ROUNDED -> "Rounded"; IconShape.SQUARE -> "Square"; IconShape.TEARDROP -> "Drop"
}

internal fun folderPreviewName(v: FolderPreviewStyle) = when (v) {
    FolderPreviewStyle.GRID -> "Grid"; FolderPreviewStyle.STACK -> "Stack"; FolderPreviewStyle.BIG -> "First app"
}

internal fun folderFillName(v: FolderFill) = when (v) {
    FolderFill.FROSTED -> "Frost"; FolderFill.PAPER -> "Light"; FolderFill.ACCENT -> "Accent"
    FolderFill.INK -> "Dark"; FolderFill.CLEAR -> "None"
}

internal fun accentName(v: Accent) = when (v) {
    Accent.VERMILION -> "Red"; Accent.INDIGO -> "Indigo"; Accent.MATCHA -> "Matcha"
    Accent.SAKURA -> "Sakura"; Accent.KINCHA -> "Gold"; Accent.WALLPAPER -> "From wallpaper"
}

internal fun labelFontName(v: LabelFont) = when (v) {
    LabelFont.SYSTEM -> "Phone"; LabelFont.GOTHIC -> "Clean"; LabelFont.MINCHO -> "Serif"
}

internal fun labelSizeName(v: LabelSize) = when (v) {
    LabelSize.SMALL -> "S"; LabelSize.MEDIUM -> "M"; LabelSize.LARGE -> "L"
}

internal fun labelSizeWord(v: LabelSize) = when (v) {
    LabelSize.SMALL -> "Small"; LabelSize.MEDIUM -> "Medium"; LabelSize.LARGE -> "Large"
}

internal fun labelColorName(v: LabelColor) = when (v) {
    LabelColor.AUTO -> "Auto"; LabelColor.WHITE -> "White"; LabelColor.WASHI -> "Cream"
    LabelColor.INK -> "Dark"; LabelColor.VERMILION -> "Coral"
}

internal fun speedName(v: AnimationSpeed) = when (v) {
    AnimationSpeed.RELAXED -> "Relaxed"; AnimationSpeed.NORMAL -> "Normal"; AnimationSpeed.BRISK -> "Brisk"
}

internal fun openAnimationName(v: OpenAnimation) = when (v) {
    OpenAnimation.REVEAL -> "From icon"; OpenAnimation.ZOOM -> "Zoom"; OpenAnimation.SYSTEM -> "Android"
}

internal fun pageEffectName(v: PageEffect) = when (v) {
    PageEffect.SLIDE -> "Slide"; PageEffect.FOLD -> "Fold"; PageEffect.FADE -> "Fade"
    PageEffect.STACK -> "Card stack"; PageEffect.ZOOM -> "Zoom out"; PageEffect.SWING -> "Swing"
}

internal fun dotStyleName(v: DotStyle) = when (v) {
    DotStyle.OFF -> "Off"; DotStyle.DOT -> "Dot"; DotStyle.COUNT -> "Count"
}
