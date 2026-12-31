package dev.kirie.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/** What an app card holds: apps by [AppInfo.key], and what they are called together. Kept in [WidgetStore]. */
data class AppPanel(val name: String = "", val apps: List<String> = emptyList()) {
    fun toggle(key: String) = copy(apps = if (key in apps) apps - key else (apps + key).take(MAX))

    fun encode(): String = JSONObject().put("name", name).put("apps", JSONArray(apps)).toString()

    companion object {
        const val MAX = 12

        fun decode(text: String?): AppPanel {
            if (text.isNullOrBlank()) return AppPanel()
            return runCatching {
                val o = JSONObject(text)
                val apps = o.optJSONArray("apps") ?: JSONArray()
                AppPanel(o.optString("name"), (0 until apps.length()).map { apps.getString(it) }.distinct().take(MAX))
            }.getOrDefault(AppPanel())
        }
    }
}
