package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.NotchAction
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.needsAccessibility
import dev.kirie.launcher.gesture.NotchGestureService
import dev.kirie.launcher.system.SystemActions

private class GestureSetting(
    val gesture: Gesture,
    val label: String,
    val get: (LauncherSettings) -> GestureAction,
    val set: (LauncherSettings, GestureAction) -> LauncherSettings,
)

private val GESTURES = listOf(
    GestureSetting(Gesture.SWIPE_UP, "Swipe up", { it.swipeUpAction }, { s, v -> s.copy(swipeUpAction = v) }),
    GestureSetting(Gesture.SWIPE_DOWN, "Swipe down", { it.swipeDownAction }, { s, v -> s.copy(swipeDownAction = v) }),
    GestureSetting(Gesture.DOUBLE_TAP, "Double tap", { it.doubleTapAction }, { s, v -> s.copy(doubleTapAction = v) }),
    GestureSetting(Gesture.PINCH_IN, "Pinch in", { it.pinchInAction }, { s, v -> s.copy(pinchInAction = v) }),
    GestureSetting(Gesture.PINCH_OUT, "Pinch out", { it.pinchOutAction }, { s, v -> s.copy(pinchOutAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_UP, "Two fingers up", { it.twoFingerUpAction }, { s, v -> s.copy(twoFingerUpAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_DOWN, "Two fingers down", { it.twoFingerDownAction }, { s, v -> s.copy(twoFingerDownAction = v) }),
    GestureSetting(Gesture.HOME_BUTTON, "Press Home again", { it.homeButtonAction }, { s, v -> s.copy(homeButtonAction = v) }),
)

/** Gestures > Swipe: the two swipes, and how pages move under one to the side. */
@Composable
internal fun SwipeTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    Section("Swipe", keywords = "gestures home screen page") {
        GestureRows(listOf(Gesture.SWIPE_UP, Gesture.SWIPE_DOWN), s, onChange, apps)
        PickerRow("Between pages", PageEffect.entries, s.pageEffect, ::pageEffectName, { v -> onChange { it.copy(pageEffect = v) } })
    }
}

/** A page of Gestures with only what each of [gestures] does. */
@Composable
internal fun GestureTopic(title: String, gestures: List<Gesture>, s: LauncherSettings, onChange: Change, apps: List<AppInfo>, note: String? = null) {
    Section(title, note = note, keywords = "gestures home screen") { GestureRows(gestures, s, onChange, apps) }
}

/** What each gesture does, and a way to turn on the service some actions need. */
@Composable
private fun GestureRows(gestures: List<Gesture>, s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        onPauseOrDispose { }
    }
    var picking by remember { mutableStateOf<GestureSetting?>(null) }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val settings = GESTURES.filter { it.gesture in gestures }

    settings.forEach { g ->
        val action = g.get(s)
        val opens = s.gestureApps[g.gesture]?.let { appsByKey[it]?.label }
        PickerRow(
            // Alone on a page with its own name, it only has to say what happens.
            if (settings.size == 1 && !inSearch()) "Action" else g.label, GestureAction.entries, action, ::gestureActionName,
            { v ->
                onChange { g.set(it, v) }
                if (v == GestureAction.OPEN_APP) picking = g
            },
            description = if (action != GestureAction.OPEN_APP) "" else opens ?: "No app chosen",
            optionIcon = ::gestureActionIcon,
        )
    }
    if (!serviceOn && settings.any { it.get(s).needsAccessibility }) {
        LinkRow("Allow in Accessibility", "Android asks for this one", warn = true) { SystemActions.openAccessibilitySettings(context) }
    }

    picking?.let { g ->
        AppPickerDialog(
            title = "${g.label} opens",
            apps = apps,
            selected = s.gestureApps[g.gesture],
            onPick = { app -> onChange { it.copy(gestureApps = it.gestureApps + (g.gesture to app.key)) } },
            onDismiss = { picking = null },
        )
    }
}

private fun gestureActionName(action: GestureAction): String = when (action) {
    GestureAction.NONE -> "Nothing"
    GestureAction.OPEN_DRAWER -> "App drawer"
    GestureAction.SEARCH -> "Search"
    GestureAction.NOTIFICATIONS -> "Notifications"
    GestureAction.QUICK_SETTINGS -> "Quick settings"
    GestureAction.LOCK_SCREEN -> "Lock screen"
    GestureAction.RECENTS -> "Recent apps"
    GestureAction.WIDGETS -> "Widgets"
    GestureAction.KIRIE_SETTINGS -> "Kirie settings"
    GestureAction.OPEN_APP -> "Open an app"
    GestureAction.TORCH -> "Torch"
    GestureAction.SCREENSHOT -> "Screenshot"
    GestureAction.POWER_MENU -> "Power menu"
    GestureAction.NEXT_WALLPAPER -> "Next wallpaper"
}

private fun gestureActionIcon(action: GestureAction): ImageVector = when (action) {
    GestureAction.NONE -> Icons.Outlined.Block
    GestureAction.OPEN_DRAWER -> Icons.Outlined.Apps
    GestureAction.SEARCH -> Icons.Outlined.Search
    GestureAction.NOTIFICATIONS -> Icons.Outlined.Notifications
    GestureAction.QUICK_SETTINGS -> Icons.Outlined.Tune
    GestureAction.LOCK_SCREEN -> Icons.Outlined.Lock
    GestureAction.RECENTS -> Icons.Outlined.ViewCarousel
    GestureAction.WIDGETS -> Icons.Outlined.Widgets
    GestureAction.KIRIE_SETTINGS -> Icons.Outlined.Settings
    GestureAction.OPEN_APP -> Icons.AutoMirrored.Outlined.OpenInNew
    GestureAction.TORCH -> Icons.Outlined.FlashlightOn
    GestureAction.SCREENSHOT -> Icons.Outlined.Screenshot
    GestureAction.POWER_MENU -> Icons.Outlined.PowerSettingsNew
    GestureAction.NEXT_WALLPAPER -> Icons.Outlined.Wallpaper
}

// ---- Notch taps ----

private val NOTCH_TAPS = listOf("One tap", "Two taps", "Three taps")

/** What one, two and three taps on the notch do now: nothing at all while notch taps are off. */
internal fun LauncherSettings.notchActions(): List<NotchAction> =
    if (notchTaps) listOf(notchSingleTap, notchDoubleTap, notchTripleTap) else List(3) { NotchAction.NONE }

/**
 * The settings with [action] for [taps] taps on the notch (counted from 0). Notch taps are on while
 * any of them does something, so they need no switch of their own.
 */
internal fun LauncherSettings.withNotchAction(taps: Int, action: NotchAction): LauncherSettings {
    val (one, two, three) = notchActions().mapIndexed { i, old -> if (i == taps) action else old }
    return copy(
        notchTaps = listOf(one, two, three).any { it != NotchAction.NONE },
        notchSingleTap = one, notchDoubleTap = two, notchTripleTap = three,
    )
}

/**
 * Notch taps: an action for one, two and three taps on the notch, in any app. Choosing one isn't
 * enough; Kirie's accessibility service must also be on, so this checks for it each time settings
 * comes back into view and offers the setup guide until it is.
 */
@Composable
internal fun NotchTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        if (serviceOn) showSetup = false
        onPauseOrDispose { }
    }
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    Section(
        "Notch",
        note = if (!supported) "Taps on the notch need Android 9." else if (s.notchTaps) null else "Tap the camera at the top of the screen, in any app.",
        keywords = "camera cutout gestures",
    ) {
        s.notchActions().forEachIndexed { taps, action ->
            PickerRow(
                NOTCH_TAPS[taps], NotchAction.entries, action, ::notchActionName,
                { v ->
                    onChange { it.withNotchAction(taps, v) }
                    if (v != NotchAction.NONE && !serviceOn) showSetup = true
                },
                enabled = supported,
                optionIcon = ::notchActionIcon,
            )
        }
        if (s.notchTaps && !serviceOn) ActionRow("Finish setup", "Allow Kirie in Accessibility", { showSetup = true }, danger = true)
    }
    if (showSetup) {
        NotchSetupDialog(
            onOpenAccessibility = { SystemActions.openAccessibilitySettings(context) },
            onOpenAppInfo = { SystemActions.openKirieAppInfo(context) },
            onDismiss = { showSetup = false },
        )
    }
}

private fun notchActionName(action: NotchAction): String = when (action) {
    NotchAction.NONE -> "Nothing"
    NotchAction.TORCH -> "Torch"
    NotchAction.SCREENSHOT -> "Screenshot"
    NotchAction.LOCK_SCREEN -> "Lock screen"
    NotchAction.NOTIFICATIONS -> "Notifications"
    NotchAction.QUICK_SETTINGS -> "Quick settings"
    NotchAction.RECENTS -> "Recent apps"
}

private fun notchActionIcon(action: NotchAction): ImageVector = when (action) {
    NotchAction.NONE -> Icons.Outlined.Block
    NotchAction.TORCH -> Icons.Outlined.FlashlightOn
    NotchAction.SCREENSHOT -> Icons.Outlined.Screenshot
    NotchAction.LOCK_SCREEN -> Icons.Outlined.Lock
    NotchAction.NOTIFICATIONS -> Icons.Outlined.Notifications
    NotchAction.QUICK_SETTINGS -> Icons.Outlined.Tune
    NotchAction.RECENTS -> Icons.Outlined.ViewCarousel
}
