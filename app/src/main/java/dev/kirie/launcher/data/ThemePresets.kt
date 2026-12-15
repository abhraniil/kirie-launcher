package dev.kirie.launcher.data

/**
 * One-tap looks: each sets the accent, icon shape, label font and colour, dock, drawer card and
 * search bar style together. Wallpaper, apps, widgets, layout and gestures are never touched.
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
            ThemePreset("washi", "Washi", "Kirie's own: paper drawer, vermilion", listOf(0xFFF6D5B8, 0xFFD9826A, 0xFF7A3B2E)) {
                it.copy(
                    accent = Accent.VERMILION, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.SYSTEM, themedIcons = false, dockBackground = DockBackground.TRANSLUCENT, dockDivider = false,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.NONE, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.PIXEL, homeBarOpacity = 90,
                    homeBarMono = false, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("pixel", "Pixel", "Wallpaper colours, round icons", listOf(0xFFB9D7F2, 0xFF6C9BD2, 0xFF2D4C7C)) {
                it.copy(
                    accent = Accent.WALLPAPER, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.CIRCLE, themedIcons = false, dockBackground = DockBackground.NONE, dockDivider = false,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.ACCENT, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.SLIDE, homeBarStyle = HomeBarStyle.PIXEL, homeBarOpacity = 90,
                    homeBarMono = false, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("glass", "Glass", "Frosted drawer and bar, squircles", listOf(0xFF9BE7FF, 0xFF7C83FD, 0xFF3A1C71)) {
                it.copy(
                    accent = Accent.INDIGO, labelFont = LabelFont.SYSTEM, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.SQUIRCLE, themedIcons = false, dockBackground = DockBackground.TRANSLUCENT, dockDivider = false,
                    drawerBackground = DrawerBackground.TRANSLUCENT, drawerOpacity = 60, drawerTint = DrawerTint.NONE, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.ZOOM, homeBarStyle = HomeBarStyle.GLASS, homeBarOpacity = 70,
                    homeBarMono = true, homeBarOutline = true, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("sumi", "Sumi night", "Ink drawer, paper-toned icons, Mincho", listOf(0xFF3A3632, 0xFF1F1C1A, 0xFF0B0A09)) {
                it.copy(
                    accent = Accent.VERMILION, labelFont = LabelFont.MINCHO, labelColor = LabelColor.WASHI, labelShadow = true,
                    iconShape = IconShape.ROUNDED, themedIcons = true, dockBackground = DockBackground.TRANSLUCENT, dockDivider = true,
                    drawerBackground = DrawerBackground.INK, drawerOpacity = 90, drawerTint = DrawerTint.SUMI, drawerCorners = DrawerCorners.SOFT,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.FADE, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.FOLD,
                )
            },
            ThemePreset("sakura", "Sakura", "Pink glass, soft drops", listOf(0xFFFFE3EC, 0xFFF7A1C4, 0xFFB0506A)) {
                it.copy(
                    accent = Accent.SAKURA, labelFont = LabelFont.GOTHIC, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.TEARDROP, themedIcons = false, dockBackground = DockBackground.TRANSLUCENT, dockDivider = false,
                    drawerBackground = DrawerBackground.TRANSLUCENT, drawerOpacity = 70, drawerTint = DrawerTint.SAKURA, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.ACCENT, homeBarOpacity = 80,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("matcha", "Matcha", "Clear drawer, calm green, themed icons", listOf(0xFFE4EED6, 0xFFA3C27E, 0xFF4E6B32)) {
                it.copy(
                    accent = Accent.MATCHA, labelFont = LabelFont.GOTHIC, labelColor = LabelColor.WHITE, labelShadow = true,
                    iconShape = IconShape.CIRCLE, themedIcons = true, dockBackground = DockBackground.NONE, dockDivider = false,
                    drawerBackground = DrawerBackground.CLEAR, drawerOpacity = 60, drawerTint = DrawerTint.MATCHA, drawerCorners = DrawerCorners.ROUND,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.FADE, homeBarStyle = HomeBarStyle.LIGHT, homeBarOpacity = 80,
                    homeBarMono = true, homeBarOutline = false, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("kincha", "Kincha", "Gold on ink, squircles", listOf(0xFFF3D9A4, 0xFFC9A04A, 0xFF3A2A10)) {
                it.copy(
                    accent = Accent.KINCHA, labelFont = LabelFont.MINCHO, labelColor = LabelColor.WASHI, labelShadow = true,
                    iconShape = IconShape.SQUIRCLE, themedIcons = false, dockBackground = DockBackground.PAPER, dockDivider = false,
                    drawerBackground = DrawerBackground.INK, drawerOpacity = 80, drawerTint = DrawerTint.KINCHA, drawerCorners = DrawerCorners.SOFT,
                    drawerBlur = true, drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 90,
                    homeBarMono = true, homeBarOutline = true, pageEffect = PageEffect.SLIDE,
                )
            },
        )
    }
}
