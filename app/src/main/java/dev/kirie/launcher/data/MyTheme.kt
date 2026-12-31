package dev.kirie.launcher.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A look the person made and named (Ultimate): the same things a ready theme sets. */
data class MyTheme(
    val name: String,
    val accent: Accent,
    val labelColor: LabelColor,
    val iconShape: IconShape,
    val iconLook: IconLook,
    val folderFill: FolderFill,
    val dockBackground: DockBackground,
    val drawerBackground: DrawerBackground,
    val drawerTint: DrawerTint,
    val homeBarStyle: HomeBarStyle,
    val pageEffect: PageEffect,
) {
    fun apply(s: LauncherSettings): LauncherSettings = s.copy(
        accent = accent, labelColor = labelColor, iconShape = iconShape, iconLook = iconLook, folderFill = folderFill,
        dockBackground = dockBackground, drawerBackground = drawerBackground, drawerTint = drawerTint,
        homeBarStyle = homeBarStyle, pageEffect = pageEffect,
    )

    fun matches(s: LauncherSettings): Boolean = apply(s) == s

    companion object {
        /** More than this is a list to search, not a choice. */
        const val MAX = 12

        fun of(name: String, s: LauncherSettings) = MyTheme(
            name.trim().take(24), s.accent, s.labelColor, s.iconShape, s.iconLook, s.folderFill,
            s.dockBackground, s.drawerBackground, s.drawerTint, s.homeBarStyle, s.pageEffect,
        )

        fun encode(themes: List<MyTheme>): String = JSONArray().apply {
            themes.forEach {
                put(
                    JSONObject().put("name", it.name).put("accent", it.accent.name).put("labelColor", it.labelColor.name)
                        .put("iconShape", it.iconShape.name).put("iconLook", it.iconLook.name).put("folderFill", it.folderFill.name)
                        .put("dock", it.dockBackground.name).put("drawer", it.drawerBackground.name).put("tint", it.drawerTint.name)
                        .put("bar", it.homeBarStyle.name).put("pages", it.pageEffect.name),
                )
            }
        }.toString()

        fun decode(text: String?): List<MyTheme> {
            if (text.isNullOrBlank()) return emptyList()
            return try {
                val all = JSONArray(text)
                val d = LauncherSettings()
                (0 until all.length()).mapNotNull { i ->
                    val o = all.optJSONObject(i) ?: return@mapNotNull null
                    MyTheme(
                        o.optString("name").ifBlank { return@mapNotNull null },
                        named(o, "accent", d.accent), named(o, "labelColor", d.labelColor), named(o, "iconShape", d.iconShape),
                        named(o, "iconLook", d.iconLook), named(o, "folderFill", d.folderFill), named(o, "dock", d.dockBackground),
                        named(o, "drawer", d.drawerBackground), named(o, "tint", d.drawerTint), named(o, "bar", d.homeBarStyle),
                        named(o, "pages", d.pageEffect),
                    )
                }.take(MAX)
            } catch (e: JSONException) {
                emptyList()
            }
        }

        private inline fun <reified T : Enum<T>> named(o: JSONObject, key: String, default: T): T =
            enumValues<T>().firstOrNull { it.name == o.optString(key) } ?: default
    }
}
