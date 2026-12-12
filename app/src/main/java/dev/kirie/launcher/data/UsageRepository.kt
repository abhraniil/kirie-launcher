package dev.kirie.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.usageStore: DataStore<Preferences> by preferencesDataStore(name = "usage")

/**
 * Counts how often each app is opened from Kirie, for the drawer's "Most used" order.
 * Stays on the device; only launches made through Kirie are counted.
 */
class UsageRepository(context: Context) {
    private val store = context.applicationContext.usageStore

    /** App key → number of launches. */
    val launchCounts: Flow<Map<String, Int>> = store.data.map { p ->
        p.asMap().entries.mapNotNull { (key, value) ->
            if (key.name.startsWith(PREFIX) && value is Int) key.name.removePrefix(PREFIX) to value else null
        }.toMap()
    }

    suspend fun recordLaunch(appKey: String) {
        store.edit { p ->
            val k = intPreferencesKey(PREFIX + appKey)
            p[k] = (p[k] ?: 0) + 1
        }
    }

    /** Drops the counts of an uninstalled package so the store doesn't grow forever. */
    suspend fun forgetPackage(packageName: String, userSerial: Long) {
        store.edit { p ->
            p.asMap().keys
                .filter { it.name.startsWith("$PREFIX$packageName/") && it.name.endsWith("#$userSerial") }
                .forEach { p.remove(it) }
        }
    }

    private companion object {
        const val PREFIX = "launch:"
    }
}
