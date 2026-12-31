package dev.kirie.launcher.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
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
    /**
     * Places a widget that is ready. Set by the home screen, which knows the grid and page.
     * [target] is the "tap to add" placeholder it fills, or null for a brand-new widget.
     */
    var onReady: ((appWidgetId: Int, info: AppWidgetProviderInfo, target: String?, page: Int?) -> Unit)? = null
        set(value) {
            field = value
            if (pendingPhase == READY) finish()
        }

    private var pendingId = -1
    private var pendingPhase = 0
    private var pendingTarget: String? = null
    private var pendingPage: Int? = null

    fun saveState(): Bundle = Bundle().apply {
        putInt("id", pendingId)
        putInt("phase", pendingPhase)
        putString("target", pendingTarget)
        pendingPage?.let { putInt("page", it) }
    }

    fun restoreState(state: Bundle?) {
        if (state == null) return
        pendingId = state.getInt("id", -1)
        pendingPhase = state.getInt("phase")
        pendingTarget = state.getString("target")
        pendingPage = state.getInt("page", -1).takeIf { it >= 0 }
    }

    /** Adds [info] as a new widget, or into the placeholder with id [target]. */
    fun add(info: AppWidgetProviderInfo, target: String? = null, page: Int? = null) {
        if (pendingId >= 0) {
            Toast.makeText(activity, "Finish setting up the current widget first", Toast.LENGTH_SHORT).show()
            return
        }
        val id = try {
            host.allocateId()
        } catch (_: Exception) {
            fail("Couldn't reserve a place for this widget")
            return
        }
        pendingId = id
        pendingTarget = target
        pendingPage = page
        pendingPhase = REQUEST_BIND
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
        if (pendingId == -1 || requestCode != pendingPhase) return true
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
        val info = host.infoFor(pendingId) ?: return fail("Couldn't bind this widget")
        if (info.configure != null) {
            pendingPhase = REQUEST_CONFIGURE
            if (host.startConfigure(activity, pendingId, REQUEST_CONFIGURE)) return
            if (!host.configurationOptional(info)) return fail("Couldn't open this widget's setup")
        }
        finish()
    }

    private fun finish() {
        pendingPhase = READY
        val callback = onReady ?: return
        val id = pendingId
        val info = host.infoFor(id) ?: return fail("Couldn't finish adding this widget")
        val target = pendingTarget
        val page = pendingPage
        clearPending()
        callback(id, info, target, page)
    }

    private fun clearPending() {
        pendingId = -1
        pendingPhase = 0
        pendingTarget = null
        pendingPage = null
    }

    private fun cancel() {
        if (pendingId != -1) host.deleteId(pendingId)
        clearPending()
    }

    private fun fail(message: String) {
        cancel()
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_BIND = 4101
        private const val REQUEST_CONFIGURE = 4102
        private const val READY = 4103
    }
}
