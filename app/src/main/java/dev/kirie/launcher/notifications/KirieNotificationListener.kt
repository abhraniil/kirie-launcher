package dev.kirie.launcher.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An app's unread notifications: how many, and the newest one's title and text for the preview. */
@Immutable
data class AppNotifications(val count: Int, val title: String?, val text: String?)

/**
 * The notifications currently showing, per app. Filled by [KirieNotificationListener] while
 * the user has given Kirie notification access; empty otherwise.
 * Keys are "<package>#<user serial>", matching the end of an app's key.
 */
object NotificationStore {
    private val _byApp = MutableStateFlow<Map<String, AppNotifications>>(emptyMap())
    val byApp: StateFlow<Map<String, AppNotifications>> = _byApp.asStateFlow()

    internal fun publish(map: Map<String, AppNotifications>) {
        _byApp.value = map
    }

    /** "pkg/cls#serial" → "pkg#serial". */
    fun keyForApp(appKey: String): String = appKey.substringBefore('/') + "#" + appKey.substringAfterLast('#')

    fun isAccessGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}

/**
 * Reads which apps have notifications, for the dots on their icons and the preview in their
 * long-press menu. It only keeps counts and the newest title/text in memory; nothing is stored
 * or sent anywhere.
 */
class KirieNotificationListener : NotificationListenerService() {

    // Reading every notification is a slow call, so it happens off the main thread, and a burst
    // of updates (a download's progress, say) is read once.
    private val thread by lazy { HandlerThread("kirie-dots").apply { start() } }
    private val worker by lazy { Handler(thread.looper) }
    private val refresh = Runnable { publish() }

    override fun onListenerConnected() = schedule()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = schedule()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = schedule()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = schedule()

    private fun schedule() {
        worker.removeCallbacks(refresh)
        worker.post(refresh)
    }

    override fun onListenerDisconnected() {
        worker.removeCallbacks(refresh)
        // Behind any read already running, so that one can't put the dots back.
        worker.post { NotificationStore.publish(emptyMap()) }
    }

    override fun onDestroy() {
        super.onDestroy()
        thread.quitSafely()
    }

    private fun publish() {
        val active = try {
            activeNotifications ?: return
        } catch (e: Exception) {
            Log.w("KirieDots", "Can't read notifications", e)
            return
        }
        val users = getSystemService(UserManager::class.java)
        val ranking = currentRanking
        val tmp = Ranking()
        val grouped = active
            .filter { sbn ->
                val n = sbn.notification
                val flags = n.flags
                val ongoing = flags and Notification.FLAG_ONGOING_EVENT != 0 || flags and Notification.FLAG_FOREGROUND_SERVICE != 0
                val summary = flags and Notification.FLAG_GROUP_SUMMARY != 0
                // Respect channels that turned their badge off.
                val badgeAllowed = ranking == null || !ranking.getRanking(sbn.key, tmp) || tmp.canShowBadge()
                !ongoing && !summary && badgeAllowed
            }
            .groupBy { sbn -> sbn.packageName + "#" + users.getSerialNumberForUser(sbn.user) }
        NotificationStore.publish(grouped.mapValues { (_, list) ->
            val newest = list.maxByOrNull { it.postTime }!!
            val extras = newest.notification.extras
            AppNotifications(
                count = list.sumOf { it.notification.number.coerceAtLeast(1) }.coerceAtLeast(list.size),
                title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            )
        })
    }

    companion object {
        fun component(context: Context) = ComponentName(context, KirieNotificationListener::class.java)
    }
}
