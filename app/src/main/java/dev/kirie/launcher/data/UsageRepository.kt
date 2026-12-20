package dev.kirie.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.usageStore: DataStore<Preferences> by preferencesDataStore(name = "usage", corruptionHandler = resetWhenCorrupt())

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

    /** App key → when it was last opened from Kirie (epoch ms), for the drawer's "Recent" order. */
    val lastUsed: Flow<Map<String, Long>> = store.data.map { p ->
        p.asMap().entries.mapNotNull { (key, value) ->
            if (key.name.startsWith(LAST_PREFIX) && value is Long) key.name.removePrefix(LAST_PREFIX) to value else null
        }.toMap()
    }

    /** App key → opens per hour of the day (24 counts), for the drawer's "For now" suggestions. */
    val hourlyUse: Flow<Map<String, List<Int>>> = store.data.map { p ->
        p.asMap().entries.mapNotNull { (key, value) ->
            if (key.name.startsWith(HOURS_PREFIX) && value is String) key.name.removePrefix(HOURS_PREFIX) to SmartSuggest.parse(value) else null
        }.toMap()
    }

    /** Newest first. */
    val searchHistory: Flow<List<String>> = store.data.map { p ->
        p[HISTORY]?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun recordLaunch(appKey: String) {
        store.edit { p ->
            val k = intPreferencesKey(PREFIX + appKey)
            p[k] = (p[k] ?: 0) + 1
            p[longPreferencesKey(LAST_PREFIX + appKey)] = System.currentTimeMillis()
            val day = stringPreferencesKey(DAY_PREFIX + appKey)
            p[day] = "${today()}|${opensOn(p[day], today()) + 1}"
            val hours = stringPreferencesKey(HOURS_PREFIX + appKey)
            p[hours] = SmartSuggest.bump(p[hours], java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
        }
    }

    /** How many times [appKey] was opened from Kirie today. */
    suspend fun opensToday(appKey: String): Int =
        opensOn(store.data.first()[stringPreferencesKey(DAY_PREFIX + appKey)], today())

    /** Remembers a search that led somewhere (most recent first, at most [HISTORY_SIZE]). */
    suspend fun recordSearch(query: String) {
        val q = query.trim().replace("\n", " ")
        if (q.isEmpty()) return
        store.edit { p ->
            val old = p[HISTORY]?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
            p[HISTORY] = (listOf(q) + old.filterNot { it.equals(q, ignoreCase = true) }).take(HISTORY_SIZE).joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() {
        store.edit { it.remove(HISTORY) }
    }

    /** Drops the counts of an uninstalled package so the store doesn't grow forever. */
    suspend fun forgetPackage(packageName: String, userSerial: Long) {
        store.edit { p ->
            p.asMap().keys
                .filter {
                    listOf(PREFIX, LAST_PREFIX, DAY_PREFIX, HOURS_PREFIX).any { prefix -> it.name.startsWith("$prefix$packageName/") } &&
                        it.name.endsWith("#$userSerial")
                }
                .forEach { p.remove(it) }
        }
    }

    private companion object {
        /** Stored as "yyyyMMdd|count"; a count from another day reads as 0. */
        fun opensOn(stored: String?, day: String): Int =
            stored?.takeIf { it.substringBefore('|') == day }?.substringAfter('|')?.toIntOrNull() ?: 0

        fun today(): String = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())

        const val DAY_PREFIX = "day:"
        const val HOURS_PREFIX = "hours:"
        const val PREFIX = "launch:"
        const val LAST_PREFIX = "last:"
        const val HISTORY_SIZE = 8
        val HISTORY = stringPreferencesKey("search_history")
    }
}
