package dev.kirie.launcher.notifications

import android.os.Bundle
import android.os.Build
import android.content.Intent
import android.app.RemoteInput
import android.app.PendingIntent
import android.app.ActivityOptions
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

/** One notification as the home screen's Notifications widget (Ultimate) lists it. */
@Immutable
data class HomeNotification(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val time: Long,
    val open: PendingIntent?,
    /** The app's own "Reply" button, when it has one that takes typed text. */
    val reply: Notification.Action?,
)

/**
 * The notifications currently showing, per app. Filled by [KirieNotificationListener] while
 * the user has given Kirie notification access; empty otherwise.
 * Keys are "<package>#<user serial>", matching the end of an app's key.
 */
object NotificationStore {
    private val _byApp = MutableStateFlow<Map<String, AppNotifications>>(emptyMap())
    val byApp: StateFlow<Map<String, AppNotifications>> = _byApp.asStateFlow()

    private val _latest = MutableStateFlow<List<HomeNotification>>(emptyList())
    /** The newest ones, one each, for the Notifications widget. */
    val latest: StateFlow<List<HomeNotification>> = _latest.asStateFlow()

    internal fun publish(map: Map<String, AppNotifications>, newest: List<HomeNotification> = emptyList()) {
        _byApp.value = map
        _latest.value = newest
    }

    /** Sends [text] back through the app's own reply button; false when the notification no longer takes it. */
    fun reply(context: Context, action: Notification.Action, text: String): Boolean {
        val inputs = action.remoteInputs ?: return false
        val field = inputs.firstOrNull { it.allowFreeFormInput } ?: return false
        val intent = Intent()
        RemoteInput.addResultsToIntent(inputs, intent, Bundle().apply { putCharSequence(field.resultKey, text) })
        return try {
            action.actionIntent.send(context, 0, intent)
            true
        } catch (e: PendingIntent.CanceledException) {
            false
        }
    }

    /** Opens what the notification opens. */
    fun open(intent: PendingIntent): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Kirie is in front, so it may let the app it opens come forward.
            @Suppress("DEPRECATION")
            val allowed = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            intent.send(null, 0, null, null, null, null, allowed.toBundle())
        } else {
            intent.send()
        }
        true
    } catch (e: PendingIntent.CanceledException) {
        false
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
        val newest = grouped.values.flatten().sortedByDescending { it.postTime }.mapNotNull(::shown).take(MOST_SHOWN)
        NotificationStore.publish(grouped.mapValues { (_, list) ->
            val newest = list.maxByOrNull { it.postTime }!!
            val extras = newest.notification.extras
            AppNotifications(
                count = list.sumOf { it.notification.number.coerceAtLeast(1) }.coerceAtLeast(list.size),
                title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            )
        }, newest)
    }

    private fun shown(sbn: StatusBarNotification): HomeNotification? {
        val n = sbn.notification
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null
        val reply = n.actions?.firstOrNull { action -> action.remoteInputs?.any { it.allowFreeFormInput } == true }
        return HomeNotification(sbn.key, sbn.packageName, title, text, sbn.postTime, n.contentIntent, reply)
    }

    companion object {
        private const val MOST_SHOWN = 12
        fun component(context: Context) = ComponentName(context, KirieNotificationListener::class.java)
    }
}
