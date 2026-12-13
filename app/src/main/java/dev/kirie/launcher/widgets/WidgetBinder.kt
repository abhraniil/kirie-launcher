package dev.kirie.launcher.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast

/**
 * Walks a new widget through Android's steps: get an id, ask permission to bind it (the
 * "Allow Kirie to create widgets?" dialog, shown once per app), open the widget's own setup
 * screen if it has one, and finally hand it to [onReady] to be placed on the home screen.
 * If any step is cancelled, the id is released again.
 */
class WidgetBinder(
    private val activity: Activity,
    private val host: KirieWidgetHost,
) {
    /** Places a widget that is ready. Set by the home screen, which knows the grid and page. */
    var onReady: (appWidgetId: Int, info: AppWidgetProviderInfo) -> Unit = { id, _ -> host.deleteId(id) }

    private var pendingId = -1
    private var pendingInfo: AppWidgetProviderInfo? = null

    fun add(info: AppWidgetProviderInfo) {
        val id = host.allocateId()
        pendingId = id
        pendingInfo = info
        if (host.bindIfAllowed(id, info)) {
            configureOrFinish()
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            try {
                @Suppress("DEPRECATION")
                activity.startActivityForResult(intent, REQUEST_BIND)
            } catch (e: ActivityNotFoundException) {
                fail("This phone doesn't let Kirie add widgets")
            }
        }
    }

    /** Returns true when the result belonged to the widget flow. */
    fun onActivityResult(requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQUEST_BIND && requestCode != REQUEST_CONFIGURE) return false
        if (pendingId == -1) return true
        if (resultCode != Activity.RESULT_OK) {
            cancel()
            return true
        }
        when (requestCode) {
            REQUEST_BIND -> configureOrFinish()
            REQUEST_CONFIGURE -> finish()
        }
        return true
    }

    private fun configureOrFinish() {
        val info = host.infoFor(pendingId) ?: pendingInfo
        if (info?.configure != null && host.startConfigure(activity, pendingId, REQUEST_CONFIGURE)) return
        finish()
    }

    private fun finish() {
        val info = host.infoFor(pendingId) ?: pendingInfo ?: return cancel()
        val id = pendingId
        pendingId = -1
        pendingInfo = null
        onReady(id, info)
    }

    private fun cancel() {
        if (pendingId != -1) host.deleteId(pendingId)
        pendingId = -1
        pendingInfo = null
    }

    private fun fail(message: String) {
        cancel()
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_BIND = 4101
        private const val REQUEST_CONFIGURE = 4102
    }
}
