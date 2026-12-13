package dev.kirie.launcher.gesture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import dev.kirie.launcher.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Kirie's accessibility service. It does one thing: while "Double-tap the notch" is on, it places a
 * small invisible strip over the notch (camera cutout) and, when that strip is double-tapped,
 * asks Android to take a screenshot. It works over every app, not just the home screen.
 *
 * It reads no screen content and receives no accessibility events (see accessibility_notch.xml).
 * Android only lets accessibility services draw above the status bar and trigger screenshots,
 * which is why this has to be one. Screenshots need Android 9 (API 28); on Android 8 the service
 * is disabled in the manifest (values/bools.xml), so it never shows up in Accessibility settings.
 */
class NotchGestureService : AccessibilityService() {

    private val windowManager by lazy { getSystemService(WindowManager::class.java) }
    private var scope: CoroutineScope? = null
    private var strip: View? = null
    private var enabled = false
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /**
     * A change of notch (or of display size) does not always reach onConfigurationChanged, and when
     * it does, the window metrics can still describe the old cutout. The display listener fires
     * once the display itself has changed, so the strip is measured against the new cutout.
     */
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) refreshStrip()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, mainHandler)
        val s = MainScope()
        scope = s
        s.launch {
            SettingsRepository(this@NotchGestureService).settings
                .map { it.notchScreenshot }
                .distinctUntilChanged()
                .collect { on ->
                    enabled = on
                    refreshStrip()
                }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation or a new display size moves the notch, so place the strip again.
        refreshStrip()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        tearDown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        tearDown()
        super.onDestroy()
    }

    private fun tearDown() {
        if (instance === this) instance = null
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        scope?.cancel()
        scope = null
        removeStrip()
    }

    private fun refreshStrip() {
        val bounds = if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                currentBounds()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Can't measure the screen", e)
                null
            }
        } else {
            null
        }
        if (bounds == null) {
            removeStrip()
            return
        }
        val params = layoutParams(bounds)
        val view = strip
        try {
            if (view == null) {
                strip = createStripView().also { windowManager.addView(it, params) }
            } else {
                windowManager.updateViewLayout(view, params)
            }
        } catch (e: RuntimeException) {
            // WindowManager throws if the service is being torn down mid-call; there is nothing to show then.
            Log.w(TAG, "Can't place the notch strip", e)
            strip = null
        }
    }

    private fun removeStrip() {
        val view = strip ?: return
        strip = null
        try {
            windowManager.removeView(view)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Notch strip was already gone", e)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createStripView(): View {
        val config = ViewConfiguration.get(this)
        val density = resources.displayMetrics.density
        val tracker = NotchTapTracker(
            doubleTapTimeoutMs = ViewConfiguration.getDoubleTapTimeout().toLong(),
            touchSlop = config.scaledTouchSlop.toFloat(),
            pullDistance = PULL_DISTANCE_DP * density,
        )
        return View(this).apply {
            // Invisible to TalkBack: it has no content, and the gesture is a shortcut, not a control.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setOnTouchListener { v, e ->
                val gesture = when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { tracker.down(e.rawX, e.rawY); NotchTapTracker.Gesture.NONE }
                    MotionEvent.ACTION_MOVE -> tracker.move(e.rawX, e.rawY)
                    MotionEvent.ACTION_UP -> tracker.up(e.rawX, e.rawY, e.eventTime)
                    MotionEvent.ACTION_CANCEL -> { tracker.cancel(); NotchTapTracker.Gesture.NONE }
                    else -> NotchTapTracker.Gesture.NONE
                }
                when (gesture) {
                    NotchTapTracker.Gesture.DOUBLE_TAP -> {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                        }
                    }
                    NotchTapTracker.Gesture.PULL_DOWN -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                    NotchTapTracker.Gesture.NONE -> Unit
                }
                true
            }
        }
    }

    private fun layoutParams(b: StripBounds) = WindowManager.LayoutParams(
        b.width,
        b.height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = b.left
        y = b.top
        title = "Kirie notch gesture"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    /** The strip for the screen as it is now, or null when it should be hidden. */
    private fun currentBounds(): StripBounds? {
        val density = resources.displayMetrics.density
        val width: Int
        val height: Int
        var statusBar = 0
        var hasCutout = false
        var top: CutoutRect? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            width = metrics.bounds.width()
            height = metrics.bounds.height()
            val insets = metrics.windowInsets
            statusBar = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
            insets.displayCutout?.let { c ->
                hasCutout = c.boundingRects.isNotEmpty()
                top = c.boundingRectTop.takeIf { !it.isEmpty }?.let { CutoutRect(it.left, it.top, it.right, it.bottom) }
            }
        } else {
            val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            val size = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getRealSize(size)
            width = size.x
            height = size.y
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                display.cutout?.let { c ->
                    hasCutout = c.boundingRects.isNotEmpty()
                    top = c.boundingRectTop.takeIf { !it.isEmpty }?.let { CutoutRect(it.left, it.top, it.right, it.bottom) }
                }
            }
            // Android 9 has no way for a service to read the cutout, so it uses the top-centre strip.
        }
        if (statusBar <= 0) statusBar = legacyStatusBarHeight(density)
        return NotchStrip.compute(width, height, statusBar, density, hasCutout, top)
    }

    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun legacyStatusBarHeight(density: Float): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * density).toInt()
    }

    companion object {
        private const val TAG = "KirieNotch"
        private const val PULL_DISTANCE_DP = 24f

        @Volatile private var instance: NotchGestureService? = null

        /**
         * Runs an Android global action (lock screen, recent apps, quick settings…) through the
         * service. Returns false when the service isn't turned on.
         */
        fun perform(action: Int): Boolean = instance?.performGlobalAction(action) ?: false

        /** True if the person has turned Kirie on in Android's Accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val am = context.getSystemService(AccessibilityManager::class.java) ?: return false
            return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
                val info = it.resolveInfo?.serviceInfo ?: return@any false
                info.packageName == context.packageName && info.name == NotchGestureService::class.java.name
            }
        }
    }
}
