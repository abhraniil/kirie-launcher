package dev.kirie.launcher.data

import dev.kirie.launcher.wallpaper.ThemeWallpaper

/**
 * One-tap looks: each sets the icon style and shape, accent, name colour, dock, folders, drawer
 * card and search bar together. Apps, widgets, layout and gestures are never touched. Each has a
 * [wallpaper] that suits it, which is only set when the person asks for it.
 */
class ThemePreset(
    val id: String,
    val title: String,
    val description: String,
    val wallpaper: ThemeWallpaper,
    private val look: (LauncherSettings) -> LauncherSettings,
) {
    fun apply(s: LauncherSettings): LauncherSettings = look(s)

    /** True when [s] already looks like this preset. */
    fun matches(s: LauncherSettings): Boolean = apply(s) == s

    companion object {
        /** Copies every field a preset can change from [from] onto [into]: used for Undo. */
        fun lookOf(from: LauncherSettings, into: LauncherSettings): LauncherSettings = into.copy(
            accent = from.accent,
            labelColor = from.labelColor,
            iconShape = from.iconShape,
            iconLook = from.iconLook,
            folderFill = from.folderFill,
            dockBackground = from.dockBackground,
            drawerBackground = from.drawerBackground,
            drawerOpacity = from.drawerOpacity,
            drawerTint = from.drawerTint,
            drawerAnimation = from.drawerAnimation,
            homeBarStyle = from.homeBarStyle,
            homeBarOpacity = from.homeBarOpacity,
            homeBarMono = from.homeBarMono,
            pageEffect = from.pageEffect,
        )

        val ALL: List<ThemePreset> = listOf(
            ThemePreset("cut", "Paper cut", "Symbols cut out of paper", ThemeWallpaper.PAPER) {
                it.copy(
                    accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO,
                    iconShape = IconShape.SQUIRCLE, iconLook = IconLook.CUT, folderFill = FolderFill.PAPER,
                    dockBackground = DockBackground.NONE,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.NONE,
                    drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.LIGHT, homeBarOpacity = 100,
                    homeBarMono = true, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("white", "White", "Black on white, nothing else", ThemeWallpaper.WHITE) {
                it.copy(
                    accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO,
                    iconShape = IconShape.CIRCLE, iconLook = IconLook.WHITE, folderFill = FolderFill.PAPER,
                    dockBackground = DockBackground.NONE,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.NONE,
                    drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.LIGHT, homeBarOpacity = 100,
                    homeBarMono = true, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("black", "Black", "Soft black, easy at night", ThemeWallpaper.BLACK) {
                it.copy(
                    accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO,
                    iconShape = IconShape.CIRCLE, iconLook = IconLook.BLACK, folderFill = FolderFill.INK,
                    dockBackground = DockBackground.NONE,
                    drawerBackground = DrawerBackground.INK, drawerOpacity = 90, drawerTint = DrawerTint.NONE,
                    drawerAnimation = DrawerAnimation.FADE, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 100,
                    homeBarMono = true, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("glass", "Glass", "See-through icons, dock and bar", ThemeWallpaper.SEA) {
                it.copy(
                    accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO,
                    iconShape = IconShape.SQUIRCLE, iconLook = IconLook.GLASS, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.GLASS,
                    drawerBackground = DrawerBackground.TRANSLUCENT, drawerOpacity = 60, drawerTint = DrawerTint.NONE,
                    drawerAnimation = DrawerAnimation.ZOOM, homeBarStyle = HomeBarStyle.GLASS, homeBarOpacity = 70,
                    homeBarMono = true, pageEffect = PageEffect.FADE,
                )
            },
            ThemePreset("tone", "Tone", "Everything in the wallpaper's colour", ThemeWallpaper.SAND) {
                it.copy(
                    accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO,
                    iconShape = IconShape.CIRCLE, iconLook = IconLook.WALLPAPER, folderFill = FolderFill.FROSTED,
                    dockBackground = DockBackground.TRANSLUCENT,
                    drawerBackground = DrawerBackground.PAPER, drawerOpacity = 80, drawerTint = DrawerTint.ACCENT,
                    drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.PIXEL, homeBarOpacity = 100,
                    homeBarMono = true, pageEffect = PageEffect.SLIDE,
                )
            },
            ThemePreset("night", "Night colour", "App colours on soft black", ThemeWallpaper.NIGHT) {
                it.copy(
                    accent = Accent.WALLPAPER, labelColor = LabelColor.AUTO,
                    iconShape = IconShape.SQUIRCLE, iconLook = IconLook.DARK, folderFill = FolderFill.INK,
                    dockBackground = DockBackground.INK,
                    drawerBackground = DrawerBackground.INK, drawerOpacity = 90, drawerTint = DrawerTint.NONE,
                    drawerAnimation = DrawerAnimation.RISE, homeBarStyle = HomeBarStyle.DARK, homeBarOpacity = 90,
                    homeBarMono = true, pageEffect = PageEffect.SLIDE,
                )
            },
        )

        /** [s] with the look Kirie starts with. Auto names stay Auto, which suits any wallpaper. */
        fun standard(s: LauncherSettings): LauncherSettings {
            val fresh = lookOf(LauncherSettings(), s)
            return if (s.labelColor == LabelColor.AUTO) fresh.copy(labelColor = LabelColor.AUTO) else fresh
        }

        /** The name of the look in use. */
        fun nameOf(s: LauncherSettings): String =
            ALL.firstOrNull { it.matches(s) }?.title ?: if (standard(s) == s) "Standard" else "Your own"
    }
}
