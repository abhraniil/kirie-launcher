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
import org.json.JSONArray
import org.json.JSONObject

/** Where an icon sits: a cell on a home page, or a slot in the dock. */
sealed interface Slot {
    data class Home(val page: Int, val x: Int, val y: Int) : Slot
    data class Dock(val index: Int) : Slot
}

/**
 * An icon placed on the home screen or dock, pointing at an app by [AppInfo.key].
 * Folders and widgets will become further item kinds next to this one.
 */
@Immutable
data class HomeItem(val appKey: String, val slot: Slot)

@Immutable
data class HomeLayout(
    val items: List<HomeItem> = emptyList(),
    /** False until the first-run defaults (dock apps) have been written. */
    val initialized: Boolean = false,
) {
    val homeItems: List<HomeItem> get() = items.filter { it.slot is Slot.Home }
    val dockItems: List<HomeItem> get() = items.filter { it.slot is Slot.Dock }

    fun itemAt(slot: Slot): HomeItem? = items.firstOrNull { it.slot == slot }

    /** Number of home pages that hold at least one icon, counting empty pages in between. */
    val usedPageCount: Int
        get() = (homeItems.maxOfOrNull { (it.slot as Slot.Home).page } ?: 0) + 1
}

private val Context.layoutStore: DataStore<Preferences> by preferencesDataStore(name = "home_layout")

/**
 * Persists the home layout as a small JSON document inside DataStore.
 * JSON keeps the format easy to extend (folders, widgets) and to back up/restore.
 */
class LayoutRepository(context: Context) {
    private val store = context.applicationContext.layoutStore
    private val key = stringPreferencesKey("layout_v1")

    val layout: Flow<HomeLayout> = store.data.map { decode(it[key]) }

    suspend fun update(transform: (HomeLayout) -> HomeLayout) {
        store.edit { p ->
            val current = decode(p[key])
            val next = transform(current)
            if (next != current) p[key] = encode(next)
        }
    }

    private fun encode(layout: HomeLayout): String {
        val items = JSONArray()
        layout.items.forEach { item ->
            val o = JSONObject().put("app", item.appKey)
            when (val s = item.slot) {
                is Slot.Home -> o.put("c", "home").put("p", s.page).put("x", s.x).put("y", s.y)
                is Slot.Dock -> o.put("c", "dock").put("i", s.index)
            }
            items.put(o)
        }
        return JSONObject()
            .put("version", 1)
            .put("initialized", layout.initialized)
            .put("items", items)
            .toString()
    }

    private fun decode(json: String?): HomeLayout {
        if (json.isNullOrBlank()) return HomeLayout()
        return try {
            val root = JSONObject(json)
            val arr = root.optJSONArray("items") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val slot = when (o.optString("c")) {
                    "home" -> Slot.Home(o.getInt("p"), o.getInt("x"), o.getInt("y"))
                    "dock" -> Slot.Dock(o.getInt("i"))
                    else -> null
                } ?: return@mapNotNull null
                HomeItem(o.getString("app"), slot)
            }
            HomeLayout(items = items, initialized = root.optBoolean("initialized", false))
        } catch (e: Exception) {
            HomeLayout()
        }
    }
}
