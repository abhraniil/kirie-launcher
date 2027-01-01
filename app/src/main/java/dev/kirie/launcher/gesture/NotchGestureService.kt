package dev.kirie.launcher.gesture

import dev.kirie.launcher.ui.legal.AccessConsentActivity

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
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
import android.widget.Toast
import dev.kirie.launcher.data.NotchAction
import dev.kirie.launcher.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Kirie's accessibility service. While "Notch taps" is on, it places a small invisible strip over
 * the notch (camera cutout) and runs the action chosen for one, two or three taps on it: torch,
 * screenshot, lock screen and so on. It works over every app, not just the home screen. It also
 * runs lock screen and recent apps for home-screen gestures (see [perform]).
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
    private var actions = NotchActions(NotchAction.NONE, NotchAction.NONE, NotchAction.NONE)
    private var tracker: NotchTapTracker? = null
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val tapTimeout = Runnable { tracker?.let { handle(it.timeout()) } }

    private val cameraManager by lazy { getSystemService(CameraManager::class.java) }
    private var torchOn = false
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) torchOn = enabled
        }
    }

    /** The first camera with a flash, or null when the phone has none. */
    private val torchCameraId: String? by lazy {
        try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager?.getCameraCharacteristics(id)?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Can't list cameras", e)
            null
        }
    }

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
                .map { NotchActions(it.notchSingleTap, it.notchDoubleTap, it.notchTripleTap, on = it.notchTaps) }
                .distinctUntilChanged()
                .collect { a ->
                    actions = a
                    tracker?.maxTaps = a.maxTaps
                    enabled = a.on && a.maxTaps > 0
                    refreshStrip()
                }
        }
        cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        // Agreeing to the disclosure later puts the strip up without a restart.
        AccessConsentActivity.listen(this, consentListener)
    }

    private val consentListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> mainHandler.post { refreshStrip() } }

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
        AccessConsentActivity.stopListening(this, consentListener)
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        cameraManager?.unregisterTorchCallback(torchCallback)
        mainHandler.removeCallbacks(tapTimeout)
        scope?.cancel()
        scope = null
        removeStrip()
    }

    private fun refreshStrip() {
        // Nothing runs until the person agreed to Kirie's own disclosure, even if the service was
        // turned on straight from Android's settings.
        val agreed = AccessConsentActivity.agreed(this, AccessConsentActivity.Access.ACCESSIBILITY)
        val bounds = if (enabled && agreed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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
        mainHandler.removeCallbacks(tapTimeout)
        tracker = null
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
        val t = NotchTapTracker(
            multiTapTimeoutMs = MULTI_TAP_TIMEOUT_MS,
            touchSlop = config.scaledTouchSlop.toFloat(),
            pullDistance = PULL_DISTANCE_DP * density,
            longPressMs = ViewConfiguration.getLongPressTimeout().toLong(),
        ).also { it.maxTaps = actions.maxTaps }
        tracker = t
        return View(this).apply {
            // Invisible to TalkBack: it has no content, and the gesture is a shortcut, not a control.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setOnTouchListener { _, e ->
                val result = when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        // Another touch: the tap waiting for a follow-up now waits on this one instead.
                        mainHandler.removeCallbacks(tapTimeout)
                        t.down(e.rawX, e.rawY, e.eventTime)
                        NotchTapTracker.Result.None
                    }
                    MotionEvent.ACTION_MOVE -> t.move(e.rawX, e.rawY)
                    MotionEvent.ACTION_UP -> t.up(e.rawX, e.rawY, e.eventTime)
                    MotionEvent.ACTION_CANCEL -> { t.cancel(); NotchTapTracker.Result.None }
                    else -> NotchTapTracker.Result.None
                }
                handle(result)
                true
            }
        }
    }

    private fun handle(result: NotchTapTracker.Result) {
        when (result) {
            NotchTapTracker.Result.None -> Unit
            NotchTapTracker.Result.Wait -> mainHandler.postDelayed(tapTimeout, MULTI_TAP_TIMEOUT_MS)
            NotchTapTracker.Result.PullDown -> {
                mainHandler.removeCallbacks(tapTimeout)
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            }
            is NotchTapTracker.Result.Taps -> {
                val action = actions.forTaps(result.count)
                if (action != NotchAction.NONE) {
                    strip?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    run(action)
                }
            }
        }
    }

    private fun run(action: NotchAction) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        when (action) {
            NotchAction.NONE -> Unit
            NotchAction.TORCH -> toggleTorch()
            NotchAction.SCREENSHOT -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            NotchAction.LOCK_SCREEN -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            NotchAction.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            NotchAction.QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            NotchAction.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
        }
    }

    private fun toggleTorch() {
        val id = torchCameraId
        if (id == null) {
            Toast.makeText(this, "This phone has no torch", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            cameraManager?.setTorchMode(id, !torchOn)
        } catch (e: CameraAccessException) {
            // The camera app (or another app) holds the camera, so the torch can't be switched now.
            Log.w(TAG, "Can't switch the torch", e)
            Toast.makeText(this, "Torch is busy: the camera is in use", Toast.LENGTH_SHORT).show()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Can't switch the torch", e)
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
        /**
         * Longest gap between taps in a double or triple tap, and so how long a single tap waits
         * before it runs when a longer tap also has an action. Android's own double-tap timeout
         * (300 ms) is a little tight for three taps in a row, so this is a touch longer.
         */
        private const val MULTI_TAP_TIMEOUT_MS = 350L

        @Volatile private var instance: NotchGestureService? = null

        /**
         * Runs an Android global action (lock screen, recent apps, quick settings…) through the
         * service. Returns false when the service isn't turned on.
         */
        fun perform(action: Int): Boolean {
            val service = instance ?: return false
            // False sends the person to the disclosure, which they haven't agreed to yet.
            if (!AccessConsentActivity.agreed(service, AccessConsentActivity.Access.ACCESSIBILITY)) return false
            return service.performGlobalAction(action)
        }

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

/** The action for each tap count, and whether notch taps are on at all. */
private data class NotchActions(
    val single: NotchAction,
    val double: NotchAction,
    val triple: NotchAction,
    val on: Boolean = false,
) {
    /** The longest tap sequence that does something, so shorter ones only wait when they must. */
    val maxTaps: Int = when {
        triple != NotchAction.NONE -> 3
        double != NotchAction.NONE -> 2
        single != NotchAction.NONE -> 1
        else -> 0
    }

    fun forTaps(count: Int): NotchAction = when (count) {
        1 -> single
        2 -> double
        3 -> triple
        else -> NotchAction.NONE
    }
}
