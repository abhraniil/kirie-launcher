package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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

/** What each action does, but not the app one: that has the apps themselves to choose from. */
private val ACTIONS = GestureAction.entries - GestureAction.OPEN_APP

/**
 * What one gesture does, or one of a pair ([sides] names them): an action, or any app. [second]
 * is which of the pair shows, kept outside so that the picture over the page can draw it.
 */
@Composable
internal fun GestureTopic(
    id: String,
    title: String,
    gestures: List<Gesture>,
    s: LauncherSettings,
    onChange: Change,
    apps: List<AppInfo>,
    second: Boolean = false,
    onSecond: (Boolean) -> Unit = {},
    sides: Pair<String, String>? = null,
    note: String? = null,
    open: (String) -> Unit,
) {
    val context = LocalContext.current
    val settings = GESTURES.filter { it.gesture in gestures }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    Section(title, note = note, keywords = "gestures home screen") {
        if (inSearch()) {
            settings.forEach { g ->
                val action = g.get(s)
                val app = if (action == GestureAction.OPEN_APP) s.gestureApps[g.gesture]?.let { appsByKey[it]?.label } else null
                ActionRow(g.label, onClick = { open(id) }, value = app ?: gestureActionName(action))
            }
            return@Section
        }
        if (sides != null) SegmentedRow("Which way", listOf(false, true), second, { if (it) sides.second else sides.first }, onSecond, labelled = false)
        val g = settings[if (second) 1 else 0]
        val action = g.get(s)
        key(g.gesture) {
            var pickApp by remember { mutableStateOf(action == GestureAction.OPEN_APP) }
            WordTabs(listOf("Do something", "Open an app"), if (pickApp) 1 else 0) { pickApp = it == 1 }
            if (pickApp) {
                val app = s.gestureApps[g.gesture].takeIf { action == GestureAction.OPEN_APP }
                AppGrid(
                    apps, setOfNotNull(app),
                    onTap = { picked -> onChange { g.set(it, GestureAction.OPEN_APP).copy(gestureApps = it.gestureApps + (g.gesture to picked.key)) } },
                    onText = "Chosen", offText = "Not chosen", columns = 5,
                )
            } else {
                IconRow(
                    g.label, ACTIONS, { it == action }, ::gestureActionName, { v -> onChange { g.set(it, v) } },
                    single = true, labelled = false,
                ) { v, on -> HueIcon(gestureActionIcon(v), gestureActionHue(v), on) }
            }
        }
        if (action.needsAccessibility && !gesturesAllowed()) {
            LinkRow("Allow in Accessibility", "Android asks for this one", warn = true) { SystemActions.openAccessibilitySettings(context) }
        }
    }
}

/** Whether Kirie's accessibility service is on, looked at again each time settings comes back into view. */
@Composable
private fun gesturesAllowed(): Boolean {
    val context = LocalContext.current
    var on by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        on = NotchGestureService.isEnabled(context)
        onPauseOrDispose { }
    }
    return on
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
    GestureAction.RECENTS -> Icons.Outlined.History
    GestureAction.WIDGETS -> Icons.Outlined.Widgets
    GestureAction.KIRIE_SETTINGS -> Icons.Outlined.Settings
    GestureAction.OPEN_APP -> Icons.AutoMirrored.Outlined.OpenInNew
    GestureAction.TORCH -> Icons.Outlined.FlashlightOn
    GestureAction.SCREENSHOT -> Icons.Outlined.Screenshot
    GestureAction.POWER_MENU -> Icons.Outlined.PowerSettingsNew
    GestureAction.NEXT_WALLPAPER -> Icons.Outlined.Wallpaper
}

private fun gestureActionHue(action: GestureAction): Hue? = when (action) {
    GestureAction.NOTIFICATIONS, GestureAction.SEARCH -> Hue.BLUE
    GestureAction.OPEN_DRAWER, GestureAction.QUICK_SETTINGS -> Hue.TEAL
    GestureAction.RECENTS, GestureAction.OPEN_APP, GestureAction.NEXT_WALLPAPER -> Hue.GREEN
    GestureAction.WIDGETS, GestureAction.SCREENSHOT -> Hue.PINK
    GestureAction.TORCH -> Hue.AMBER
    GestureAction.LOCK_SCREEN -> Hue.ORANGE
    GestureAction.KIRIE_SETTINGS -> Hue.VIOLET
    GestureAction.POWER_MENU -> Hue.RED
    GestureAction.NONE -> null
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
 * Gestures > Top edge: the status bar, and an action for one, two and three taps on the notch, in any
 * app. Choosing one isn't enough; Kirie's accessibility service must also be on, so the way to do
 * that shows until it is.
 */
@Composable
internal fun TopEdgeTopic(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    var taps by rememberSaveable { mutableIntStateOf(1) }
    val actions = s.notchActions()
    Section("Top edge", note = if (supported) null else "Taps on the notch need Android 9.", keywords = "notch camera cutout gestures") {
        SwitchRow("Hide the status bar", "", s.hideStatusBar) { v -> onChange { it.copy(hideStatusBar = v) } }
        SegmentedRow("Tap the notch, in any app", NOTCH_TAPS.indices.toList(), taps, { NOTCH_TAPS[it] }, { taps = it })
        IconRow(
            "Taps on the notch", NotchAction.entries, { it == actions[taps] }, ::notchActionName, { v -> onChange { it.withNotchAction(taps, v) } },
            single = true, enabled = supported, labelled = false,
        ) { v, on -> HueIcon(notchActionIcon(v), notchActionHue(v), on) }
        if (s.notchTaps && supported && !inSearch() && !gesturesAllowed()) {
            NotchSetup({ SystemActions.openAccessibilitySettings(context) }, { SystemActions.openKirieAppInfo(context) })
        }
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
    NotchAction.RECENTS -> Icons.Outlined.History
}

private fun notchActionHue(action: NotchAction): Hue? = when (action) {
    NotchAction.NONE -> null
    NotchAction.TORCH -> Hue.AMBER
    NotchAction.SCREENSHOT -> Hue.PINK
    NotchAction.LOCK_SCREEN -> Hue.ORANGE
    NotchAction.NOTIFICATIONS -> Hue.BLUE
    NotchAction.QUICK_SETTINGS -> Hue.TEAL
    NotchAction.RECENTS -> Hue.GREEN
}
