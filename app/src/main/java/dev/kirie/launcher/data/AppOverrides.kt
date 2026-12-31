package dev.kirie.launcher.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

/**
 * A user's changes to one app: a new name, an icon taken from an icon pack, a second app to swipe to.
 * Null fields keep the app's own.
 */
@Immutable
data class AppOverride(
    val label: String? = null,
    val iconPack: String? = null,
    val iconDrawable: String? = null,
    /** [AppInfo.key] of the app that swiping up on this one's home screen icon opens. */
    val swipeUp: String? = null,
    /** Leaves this app's icon in its own colours, whatever the icon style. */
    val plainIcon: Boolean = false,
    /** [AppInfo.key] of the app that swiping down on this one's home screen icon opens (Ultimate). */
    val swipeDown: String? = null,
    /** The widget (provider and Android's id for it) that swiping up on the icon pops up (Ultimate). */
    val popup: String? = null,
    val popupId: Int = -1,
) {
    val isEmpty: Boolean get() = label == null && iconDrawable == null && swipeUp == null && swipeDown == null && popup == null && !plainIcon
}

private val Context.overridesStore: DataStore<Preferences> by preferencesDataStore(name = "app_overrides", corruptionHandler = resetWhenCorrupt())

/** Per-app names and icons, keyed by [AppInfo.key]. Stored as one JSON object. */
class OverridesRepository(context: Context) {
    private val store = context.applicationContext.overridesStore
    private val key = stringPreferencesKey("overrides_v1")

    val overrides: Flow<Map<String, AppOverride>> = store.data.map { decode(it[key]) }

    suspend fun set(appKey: String, override: AppOverride?) {
        store.edit { p ->
            val all = decode(p[key]).toMutableMap()
            if (override == null || override.isEmpty) all.remove(appKey) else all[appKey] = override
            p[key] = encode(all)
        }
    }

    suspend fun replaceAll(all: Map<String, AppOverride>) {
        store.edit { p -> p[key] = encode(all) }
    }

    companion object {
        fun encode(all: Map<String, AppOverride>): String {
            val root = JSONObject()
            all.forEach { (k, v) ->
                val o = JSONObject()
                v.label?.let { o.put("label", it) }
                v.iconPack?.let { o.put("pack", it) }
                v.iconDrawable?.let { o.put("drawable", it) }
                v.swipeUp?.let { o.put("swipeUp", it) }
                v.swipeDown?.let { o.put("swipeDown", it) }
                v.popup?.let { o.put("popup", it).put("popupId", v.popupId) }
                if (v.plainIcon) o.put("plain", true)
                root.put(k, o)
            }
            return root.toString()
        }

        fun decode(json: String?): Map<String, AppOverride> {
            if (json.isNullOrBlank()) return emptyMap()
            return try {
                val root = JSONObject(json)
                root.keys().asSequence().associateWith { k ->
                    val o = root.getJSONObject(k)
                    AppOverride(
                        label = o.optString("label").takeIf { o.has("label") },
                        iconPack = o.optString("pack").takeIf { o.has("pack") },
                        iconDrawable = o.optString("drawable").takeIf { o.has("drawable") },
                        swipeUp = o.optString("swipeUp").takeIf { o.has("swipeUp") },
                        plainIcon = o.optBoolean("plain"),
                        swipeDown = o.optString("swipeDown").takeIf { o.has("swipeDown") },
                        popup = o.optString("popup").takeIf { o.has("popup") },
                        popupId = o.optInt("popupId", -1),
                    )
                }
            } catch (e: Exception) {
                emptyMap()
            }
        }
    }
}
