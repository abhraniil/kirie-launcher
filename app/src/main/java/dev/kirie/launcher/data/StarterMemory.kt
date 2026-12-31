package dev.kirie.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The starter look in use: what it added to the home screen and how things were before, so it can be
 * taken off again, also after a restart.
 */
data class StarterMemory(
    val look: StarterLook,
    val ids: Set<String>,
    val before: Before,
) {
    /** The settings a look changes, as they were, and whether photos were changing the wallpaper. */
    data class Before(
        val accent: Accent,
        val labelColor: LabelColor,
        val iconPack: String,
        val iconShape: IconShape,
        val iconLook: IconLook,
        val showHomeLabels: Boolean,
        val drawerBackground: DrawerBackground,
        val drawerOpacity: Int,
        val drawerTint: DrawerTint,
        val homeSearchBar: Boolean,
        val homeBarPosition: HomeBarPosition,
        val homeBarStyle: HomeBarStyle,
        val homeBarOpacity: Int,
        val homeBarMono: Boolean,
        val dockBackground: DockBackground,
        val folderFill: FolderFill,
        val homePage: Int,
        val rotation: Boolean,
    ) {
        /** [s] with these put back. */
        fun restore(s: LauncherSettings): LauncherSettings = s.copy(
            accent = accent, labelColor = labelColor, iconPack = iconPack, iconShape = iconShape, iconLook = iconLook,
            showHomeLabels = showHomeLabels, drawerBackground = drawerBackground, drawerOpacity = drawerOpacity, drawerTint = drawerTint,
            homeSearchBar = homeSearchBar, homeBarPosition = homeBarPosition, homeBarStyle = homeBarStyle, homeBarOpacity = homeBarOpacity,
            homeBarMono = homeBarMono, dockBackground = dockBackground, folderFill = folderFill, homePage = homePage,
        )

        companion object {
            fun of(s: LauncherSettings, rotation: Boolean) = Before(
                s.accent, s.labelColor, s.iconPack, s.iconShape, s.iconLook, s.showHomeLabels, s.drawerBackground, s.drawerOpacity,
                s.drawerTint, s.homeSearchBar, s.homeBarPosition, s.homeBarStyle, s.homeBarOpacity, s.homeBarMono, s.dockBackground,
                s.folderFill, s.homePage, rotation,
            )
        }
    }

    fun encode(): String = with(before) {
        JSONObject()
            .put("look", look.name)
            .put("ids", JSONArray(ids.toList()))
            .put("accent", accent.name).put("labelColor", labelColor.name).put("iconPack", iconPack)
            .put("iconShape", iconShape.name).put("iconLook", iconLook.name).put("showHomeLabels", showHomeLabels)
            .put("drawerBackground", drawerBackground.name).put("drawerOpacity", drawerOpacity).put("drawerTint", drawerTint.name)
            .put("homeSearchBar", homeSearchBar).put("homeBarPosition", homeBarPosition.name).put("homeBarStyle", homeBarStyle.name)
            .put("homeBarOpacity", homeBarOpacity).put("homeBarMono", homeBarMono).put("dockBackground", dockBackground.name)
            .put("folderFill", folderFill.name).put("homePage", homePage).put("rotation", rotation)
            .toString()
    }

    companion object {
        /** Null when there is nothing, or nothing that can be read. */
        fun decode(text: String?): StarterMemory? {
            if (text.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(text)
                val ids = o.getJSONArray("ids")
                StarterMemory(
                    StarterLook.valueOf(o.getString("look")),
                    (0 until ids.length()).mapTo(HashSet()) { ids.getString(it) },
                    Before(
                        Accent.valueOf(o.getString("accent")), LabelColor.valueOf(o.getString("labelColor")), o.getString("iconPack"),
                        IconShape.valueOf(o.getString("iconShape")), IconLook.valueOf(o.getString("iconLook")), o.getBoolean("showHomeLabels"),
                        DrawerBackground.valueOf(o.getString("drawerBackground")), o.getInt("drawerOpacity"), DrawerTint.valueOf(o.getString("drawerTint")),
                        o.getBoolean("homeSearchBar"), HomeBarPosition.valueOf(o.getString("homeBarPosition")), HomeBarStyle.valueOf(o.getString("homeBarStyle")),
                        o.getInt("homeBarOpacity"), o.getBoolean("homeBarMono"), DockBackground.valueOf(o.getString("dockBackground")),
                        FolderFill.valueOf(o.getString("folderFill")), o.getInt("homePage"), o.getBoolean("rotation"),
                    ),
                )
            }.getOrNull()
        }

        private fun prefs(context: Context) = context.getSharedPreferences("kirie_starter", Context.MODE_PRIVATE)

        fun read(context: Context): StarterMemory? = decode(prefs(context).getString("look", null))

        fun write(context: Context, memory: StarterMemory?) {
            prefs(context).edit().apply { if (memory == null) remove("look") else putString("look", memory.encode()) }.apply()
        }
    }
}
