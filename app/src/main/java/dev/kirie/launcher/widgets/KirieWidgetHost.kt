package dev.kirie.launcher.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.UserHandle
import android.util.Log
import android.util.SizeF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import kotlin.math.abs

/**
 * Hosts Android app widgets for the home screen. One instance lives for the whole app;
 * [MainActivity] starts and stops listening with its own lifecycle.
 */
class KirieWidgetHost private constructor(context: Context) {
    private val appContext = context.applicationContext
    val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)

    private val host = object : AppWidgetHost(appContext, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
            KirieWidgetView(context)
    }

    fun startListening() = try {
        host.startListening()
    } catch (e: Exception) {
        // Some devices throw if the widget service is restarting; widgets then refresh on the next start.
        Log.w(TAG, "startListening failed", e)
    }

    fun stopListening() = try {
        host.stopListening()
    } catch (e: Exception) {
        Log.w(TAG, "stopListening failed", e)
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(id: Int) = if (id < 0) Unit else try {
        host.deleteAppWidgetId(id)
    } catch (e: Exception) {
        Log.w(TAG, "deleteAppWidgetId failed", e)
    }

    fun infoFor(id: Int): AppWidgetProviderInfo? = if (id < 0) null else manager.getAppWidgetInfo(id)

    /** The installed widget with this provider ("package/class"), or null if its app isn't here. */
    fun providerInfo(provider: String, profiles: List<UserHandle>): AppWidgetProviderInfo? {
        val component = componentOf(provider) ?: return null
        return providers(profiles).firstOrNull { it.provider == component }
    }

    /**
     * Binds a restored or imported widget without asking, when Android allows it (the person
     * ticked "Always allow" once) and the widget needs no setup screen. Returns the new widget
     * id, or null when the person has to add it by hand.
     */
    fun bindQuietly(info: AppWidgetProviderInfo): Int? {
        if (info.configure != null && !configurationOptional(info)) return null
        val id = allocateId()
        if (bindIfAllowed(id, info)) return id
        deleteId(id)
        return null
    }

    fun configurationOptional(info: AppWidgetProviderInfo): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0

    fun bindIfAllowed(id: Int, info: AppWidgetProviderInfo): Boolean = try {
        manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)
    } catch (e: Exception) {
        Log.w(TAG, "bind failed", e)
        false
    }

    fun createView(context: Context, id: Int): KirieWidgetView? {
        if (id < 0) return null
        val info = infoFor(id) ?: return null
        return try {
            host.createView(context, id, info) as KirieWidgetView
        } catch (e: Exception) {
            Log.w(TAG, "createView failed for $id", e)
            null
        }
    }

    /** Every widget offered by the apps of [profiles], for the widget picker. */
    fun providers(profiles: List<UserHandle>): List<AppWidgetProviderInfo> =
        profiles.flatMap { user ->
            try {
                manager.getInstalledProvidersForProfile(user)
            } catch (e: Exception) {
                emptyList()
            }
        }

    /**
     * Opens the widget's own setup screen, if it has one. The result arrives in the activity's
     * onActivityResult with [requestCode].
     */
    fun startConfigure(activity: android.app.Activity, id: Int, requestCode: Int): Boolean = try {
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, null)
        true
    } catch (e: Exception) {
        Log.w(TAG, "configure failed for $id", e)
        false
    }

    companion object {
        private const val TAG = "KirieWidgets"
        private const val HOST_ID = 0x4B31 // "K1"

        @Volatile private var instance: KirieWidgetHost? = null

        fun get(context: Context): KirieWidgetHost =
            instance ?: synchronized(this) { instance ?: KirieWidgetHost(context).also { instance = it } }

        fun providerName(info: AppWidgetProviderInfo): String = info.provider.flattenToString()

        fun componentOf(provider: String): ComponentName? = ComponentName.unflattenFromString(provider)
    }
}

/**
 * A widget's view. It behaves like any widget, except that a long press is spotted here
 * (before the widget's own buttons or lists can claim it), so the home screen can show the
 * widget's menu and let it be dragged.
 */
class KirieWidgetView(context: Context) : AppWidgetHostView(context) {
    /** Called with screen coordinates when the long press fires. */
    var onLongPress: ((x: Float, y: Float) -> Unit)? = null
    /** Called with screen coordinates while the finger moves after a long press. */
    var onLongPressMove: ((x: Float, y: Float) -> Unit)? = null
    /** Called when the finger lifts after a long press; [cancelled] if the touch was cancelled. */
    var onLongPressEnd: ((cancelled: Boolean) -> Unit)? = null
    /**
     * In a stack, swiping up or down flips to the next widget. A list inside this one still
     * scrolls, but once it is at its end (or on the strip by the stack's dots) the stack turns.
     */
    var inStack = false

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawY = 0f
    private val hit = Rect()
    private var longPressed = false

    private var cancelledChildren = false

    private val longPressRunnable = Runnable {
        longPressed = true
        cancelledChildren = false
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        // Keep Compose parents (the pager, home gestures) from taking this touch.
        parent?.requestDisallowInterceptTouchEvent(true)
        onLongPress?.invoke(downRawX, downRawY)
    }

    private fun track(ev: MotionEvent) {
        lastRawY = ev.rawY
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longPressed = false
                downX = ev.x; downY = ev.y
                downRawX = ev.rawX; downRawY = ev.rawY
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> if (!longPressed && (abs(ev.x - downX) > slop || abs(ev.y - downY) > slop)) {
                removeCallbacks(longPressRunnable)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN ->
                if (!longPressed) removeCallbacks(longPressRunnable)
        }
    }

    /**
     * Every touch passes through here first, even when a list or button inside the widget has
     * asked its parents not to intercept (which is why onInterceptTouchEvent alone missed long
     * presses on real widgets such as music players and chat lists). Once the long press fires,
     * the widget's own views get a cancel and Kirie owns the rest of the gesture.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        if (!longPressed) {
            super.dispatchTouchEvent(ev)
            // Claim the touch even over a blank part of the widget, so the long press can still fire.
            return true
        }
        if (!cancelledChildren) {
            cancelledChildren = true
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> onLongPressMove?.invoke(ev.rawX, ev.rawY)
            MotionEvent.ACTION_UP -> {
                longPressed = false
                onLongPressEnd?.invoke(false)
            }
            MotionEvent.ACTION_CANCEL -> {
                longPressed = false
                onLongPressEnd?.invoke(true)
            }
        }
        return true
    }

    /** Lists ask this as they start to scroll, even when they have nothing left to scroll to. */
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (disallowIntercept && inStack && !longPressed && !scrollsItself()) return
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    /** Whether something under the finger can still scroll the way the finger is going. */
    private fun scrollsItself(): Boolean {
        if (downX > width - DOTS_STRIP_DP * resources.displayMetrics.density) return false
        val direction = if (lastRawY < downRawY) 1 else -1
        return canScrollAt(this, downRawX.toInt(), downRawY.toInt(), direction)
    }

    private fun canScrollAt(view: View, rawX: Int, rawY: Int, direction: Int): Boolean {
        if (view.visibility != VISIBLE || !view.getGlobalVisibleRect(hit) || !hit.contains(rawX, rawY)) return false
        if (view.canScrollVertically(direction)) return true
        return view is ViewGroup && (0 until view.childCount).any { canScrollAt(view.getChildAt(it), rawX, rawY, direction) }
    }

    /** Tells the widget how big it is, in dp, so it can pick a fitting layout. */
    fun setSizeDp(widthDp: Float, heightDp: Float) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
            } else {
                @Suppress("DEPRECATION")
                updateAppWidgetSize(null, widthDp.toInt(), heightDp.toInt(), widthDp.toInt(), heightDp.toInt())
            }
        } catch (e: Exception) {
            Log.w("KirieWidgets", "updateAppWidgetSize failed", e)
        }
    }

    private companion object {
        /** The right edge of a stacked widget, by the dots, always flips the stack. */
        const val DOTS_STRIP_DP = 24
    }
}
