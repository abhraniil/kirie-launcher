package dev.kirie.launcher.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.util.Log
import java.util.Calendar

/** One step in the day's app use: an app came to the front, left it, or the screen went off. */
data class UseEvent(val time: Long, val kind: Kind, val packageName: String = "") {
    enum class Kind { FRONT, LEFT, SCREEN_OFF }
}

/**
 * Time spent in each app today, from Android's usage events. Android's own daily totals don't
 * start at midnight, so the events since midnight are added up here instead.
 */
object ScreenTime {
    /** Package → milliseconds in front since midnight. Empty without Usage access. Call off the main thread. */
    fun today(context: Context, now: Long = System.currentTimeMillis()): Map<String, Long> {
        if (!MostUsedApps.hasAccess(context)) return emptyMap()
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val start = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return try {
            val raw = usm.queryEvents(start, now) ?: return emptyMap()
            val events = ArrayList<UseEvent>()
            val e = UsageEvents.Event()
            while (raw.hasNextEvent()) {
                raw.getNextEvent(e)
                val kind = when (e.eventType) {
                    ACTIVITY_RESUMED -> UseEvent.Kind.FRONT
                    ACTIVITY_PAUSED -> UseEvent.Kind.LEFT
                    SCREEN_NON_INTERACTIVE, DEVICE_SHUTDOWN -> UseEvent.Kind.SCREEN_OFF
                    else -> continue
                }
                events += UseEvent(e.timeStamp, kind, e.packageName.orEmpty())
            }
            add(events, start, now)
        } catch (e: Exception) {
            Log.w("KirieScreenTime", "Usage events failed", e)
            emptyMap()
        }
    }

    /** Adds up [events] (in time order) between [start] and [end]; whichever app is in front counts. */
    fun add(events: List<UseEvent>, start: Long, end: Long): Map<String, Long> {
        val total = HashMap<String, Long>()
        var front: String? = null
        var since = start
        var first = true
        fun close(at: Long) {
            front?.let { total[it] = (total[it] ?: 0L) + (at - since).coerceAtLeast(0) }
            front = null
        }
        for (e in events) {
            when (e.kind) {
                UseEvent.Kind.FRONT -> if (front != e.packageName) {
                    close(e.time)
                    front = e.packageName
                    since = e.time
                }
                UseEvent.Kind.LEFT -> {
                    // Leaving first of all means it was already open at midnight.
                    if (first) { front = e.packageName; since = start }
                    if (front == e.packageName) close(e.time)
                }
                UseEvent.Kind.SCREEN_OFF -> close(e.time)
            }
            first = false
        }
        close(end)
        return total.filterValues { it > 0 }
    }

    /** "48m", "2h 5m", "3h". Under a minute reads "<1m". */
    fun label(millis: Long): String {
        val minutes = millis / 60_000
        return when {
            minutes < 1 -> "<1m"
            minutes < 60 -> "${minutes}m"
            minutes % 60 == 0L -> "${minutes / 60}h"
            else -> "${minutes / 60}h ${minutes % 60}m"
        }
    }

    // UsageEvents.Event constants, spelled out because some are newer than Kirie's oldest Android.
    private const val ACTIVITY_RESUMED = 1
    private const val ACTIVITY_PAUSED = 2
    private const val SCREEN_NON_INTERACTIVE = 16
    private const val DEVICE_SHUTDOWN = 26
}
