package dev.kirie.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.layoutStore: DataStore<Preferences> by preferencesDataStore(name = "home_layout", corruptionHandler = resetWhenCorrupt())

/**
 * Persists the home layout as a small JSON document inside DataStore.
 * Version 2 adds folders, widgets and shortcuts; version 1 documents (apps only) still load.
 */
class LayoutRepository(context: Context) {
    private val store = context.applicationContext.layoutStore
    private val key = stringPreferencesKey("layout_v1")

    private val pendingRestore = stringPreferencesKey("pending_restore")

    val layout: Flow<HomeLayout> = store.data.map { LayoutCodec.decode(it[key]) }

    suspend fun current(): HomeLayout = layout.first()

    suspend fun pendingRestore(): String? = store.data.first()[pendingRestore]

    suspend fun stageRestore(backup: String) {
        store.edit { it[pendingRestore] = backup }
    }

    /** Returns the actual previous layout only after the replacement is durable. */
    suspend fun replace(transform: (HomeLayout) -> HomeLayout, completesRestore: Boolean = false): HomeLayout {
        lateinit var previous: HomeLayout
        store.edit { p ->
            previous = LayoutCodec.decode(p[key])
            p[key] = LayoutCodec.encode(transform(previous))
            if (completesRestore) p.remove(pendingRestore)
        }
        return previous
    }

    suspend fun update(transform: (HomeLayout) -> HomeLayout) {
        store.edit { p ->
            val current = LayoutCodec.decode(p[key])
            val next = transform(current)
            if (next != current) p[key] = LayoutCodec.encode(next)
        }
    }
}

