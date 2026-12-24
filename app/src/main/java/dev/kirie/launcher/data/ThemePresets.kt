package dev.kirie.launcher.data

/**
 * One-tap looks: each sets the accent, icon shape, label font and colour, dock, folders, drawer
 * card and search bar style together. Wallpaper, apps, widgets, layout and gestures are never touched.
 * [swatch] colours (ARGB) are only for the preview card: a stand-in wallpaper gradient.
 */
class ThemePreset(
    val id: String,
    val title: String,
    val description: String,
    val swatch: List<Long>,
    private val look: (LauncherSettings) -> LauncherSettings,
) {
    /**
     * [s] with this preset's look. The wallpaper stays, so Auto labels stay Auto: a preset's
     * white names would be unreadable on a light one.
     */
    fun apply(s: LauncherSettings): LauncherSettings =
        look(s).let { if (s.labelColor == LabelColor.AUTO) it.copy(labelColor = LabelColor.AUTO) else it }

    /** True when [s] already looks like this preset. */
    fun matches(s: LauncherSettings): Boolean = apply(s) == s

    companion object {
        /** Copies every field a preset can change from [from] onto [into]: used for Undo. */
        fun lookOf(from: LauncherSettings, into: LauncherSettings): LauncherSettings = into.copy(
            accent = from.accent,
            labelFont = from.labelFont,
            labelColor = from.labelColor,
            labelShadow = from.labelShadow,
            iconShape = from.iconShape,
            themedIcons = from.themedIcons,
            folderFill = from.folderFill,
            dockBackground = from.dockBackground,
            dockDivider = from.dockDivider,
            drawerBackground = from.drawerBackground,
            drawerOpacity = from.drawerOpacity,
            drawerTint = from.drawerTint,
            drawerCorners = from.drawerCorners,
            drawerBlur = from.drawerBlur,
            drawerAnimation = from.drawerAnimation,
            homeBarStyle = from.homeBarStyle,
            homeBarOpacity = from.homeBarOpacity,
            homeBarMono = from.homeBarMono,
            homeBarOutline = from.homeBarOutline,
            pageEffect = from.pageEffect,
        )

        val ALL: List<ThemePreset> = listOf(
            // The defaults, so a fresh install shows this one in use.
            ThemePreset("kirie", "Kirie", "Colours from your wallpaper", listOf(0xFFFFC2A1, 0xFFE27D8F, 0xFF5B4B8A)) {
                it.copy(
                    accent = Accent.WALLPAPER, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.SYSTEM, themedIcons = false, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.TRANSLUCENT, dockDivider = false,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.NONE, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.PIXEL, homeBarOpacity = 90,
                    homeBarMono = false, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("pixel", "Pixel", "Round icons, no dock", listOf(0xFFBFE3F5, 0xFF6FA3D8, 0xFF2B4A82)) {
                it.copy(
                    accent = Accent.WALLPAPER, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.CIRCLE, themedIcons = false, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.NONE, dockDivider = false,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.ACCENT, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.SLIDE, homeBarStyle = HomeBarStyle.PIXEL, homeBarOpacity = 90,
                    homeBarMono = false, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("glass", "Glass", "Frosted dock, bar and drawer", listOf(0xFF8FE3FF, 0xFF7C83FD, 0xFF43207A)) {
                it.copy(
                    accent = Accent.WALLPAPER, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.SQUIRCLE, themedIcons = false, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.GLASS, dockDivider = false,
                    drawerBackground = DrawerBackground.TRANSLUCENT, drawerOpacity = 60, drawerTint = DrawerTint.NONE, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.ZOOM, homeBarStyle = HomeBarStyle.GLASS, homeBarOpacity = 70,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("sumi", "Sumi night", "Dark ink, quiet icons", listOf(0xFF4A5568, 0xFF232A38, 0xFF0D0F16)) {
                it.copy(
                    accent = Accent.WALLPAPER, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.SQUIRCLE, themedIcons = true, folderFill = FolderFill.INK,
                    dockBackground = DockBackground.INK, dockDivider = false,
                    drawerBackground = DrawerBackground.INK, drawerOpacity = 90, drawerTint = DrawerTint.NONE, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.FADE, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("sakura", "Sakura", "Soft pink glass", listOf(0xFFFFE0EA, 0xFFF59BBF, 0xFFA8486B)) {
                it.copy(
                    accent = Accent.SAKURA, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.CIRCLE, themedIcons = false, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.GLASS, dockDivider = false,
                    drawerBackground = DrawerBackground.TRANSLUCENT, drawerOpacity = 75, drawerTint = DrawerTint.SAKURA, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.LIGHT, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("matcha", "Matcha", "Calm green, themed icons", listOf(0xFFE0EDC8, 0xFF93B96B, 0xFF33552F)) {
                it.copy(
                    accent = Accent.MATCHA, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.CIRCLE, themedIcons = true, folderFill = FolderFill.PAPER,
                    dockBackground = DockBackground.NONE, dockDivider = false,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.MATCHA, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.FADE, homeBarStyle = HomeBarStyle.LIGHT, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("indigo", "Indigo", "Deep blue, solid dock", listOf(0xFFA9C6F5, 0xFF3F68B5, 0xFF14264F)) {
                it.copy(
                    accent = Accent.INDIGO, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.ROUNDED, themedIcons = false, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.PAPER, dockDivider = false,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.INDIGO, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.ACCENT, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("kincha", "Kincha", "Gold on ink, serif names", listOf(0xFFF6DDA0, 0xFFC4913A, 0xFF33220C)) {
                it.copy(
                    accent = Accent.KINCHA, labelFont = LabelFont.MINCHO, labelColor = LabelColor.WASHI, labelShadow = true,
                    iconShape = IconShape.SQUIRCLE, themedIcons = false, folderFill = FolderFill.INK,
                    dockBackground = DockBackground.INK, dockDivider = false,
                    drawerBackground = DrawerBackground.INK, drawerOpacity = 80, drawerTint = DrawerTint.KINCHA, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
        )
    }
}
