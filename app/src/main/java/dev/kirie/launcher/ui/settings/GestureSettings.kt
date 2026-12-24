package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.NotchAction
import dev.kirie.launcher.data.needsAccessibility
import dev.kirie.launcher.gesture.NotchGestureService
import dev.kirie.launcher.system.SystemActions

internal class GestureSetting(
    val gesture: Gesture,
    val label: String,
    val icon: ImageVector,
    val get: (LauncherSettings) -> GestureAction,
    val set: (LauncherSettings, GestureAction) -> LauncherSettings,
)

private val MAIN_GESTURES = listOf(
    GestureSetting(Gesture.SWIPE_UP, "Swipe up", Icons.Rounded.ArrowUpward, { it.swipeUpAction }, { s, v -> s.copy(swipeUpAction = v) }),
    GestureSetting(Gesture.SWIPE_DOWN, "Swipe down", Icons.Rounded.ArrowDownward, { it.swipeDownAction }, { s, v -> s.copy(swipeDownAction = v) }),
    GestureSetting(Gesture.DOUBLE_TAP, "Double tap", Icons.Rounded.TouchApp, { it.doubleTapAction }, { s, v -> s.copy(doubleTapAction = v) }),
)

internal val MORE_GESTURES = listOf(
    GestureSetting(Gesture.PINCH_IN, "Pinch in", Icons.Rounded.CloseFullscreen, { it.pinchInAction }, { s, v -> s.copy(pinchInAction = v) }),
    GestureSetting(Gesture.PINCH_OUT, "Pinch out", Icons.Rounded.OpenInFull, { it.pinchOutAction }, { s, v -> s.copy(pinchOutAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_UP, "Two fingers up", Icons.Rounded.KeyboardArrowUp, { it.twoFingerUpAction }, { s, v -> s.copy(twoFingerUpAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_DOWN, "Two fingers down", Icons.Rounded.KeyboardArrowDown, { it.twoFingerDownAction }, { s, v -> s.copy(twoFingerDownAction = v) }),
    GestureSetting(Gesture.HOME_BUTTON, "Home, when already home", Icons.Rounded.Home, { it.homeButtonAction }, { s, v -> s.copy(homeButtonAction = v) }),
)

/** The Gestures tab: the three used most. */
@Composable
internal fun MainGestures(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    if (LocalSettingsQuery.current.isNotBlank()) {
        Section("Gestures") { GestureRows(MAIN_GESTURES, s, onChange, apps) }
    } else {
        Tiles(Modifier.padding(top = 20.dp)) { GestureRows(MAIN_GESTURES, s, onChange, apps) }
    }
}

@Composable
internal fun MoreGestures(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    Section("More gestures", note = "Pinches and two-finger swipes work anywhere on the home screen, even over icons.") {
        GestureRows(MORE_GESTURES, s, onChange, apps)
    }
}

/** A picker row per gesture in [list], and a way to turn on the service when one of them needs it. */
@Composable
private fun GestureRows(list: List<GestureSetting>, s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        onPauseOrDispose { }
    }
    var picking by remember { mutableStateOf<GestureSetting?>(null) }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }

    list.forEach { g ->
        val action = g.get(s)
        val opens = if (action == GestureAction.OPEN_APP) s.gestureApps[g.gesture]?.let { appsByKey[it]?.label } else null
        PickerRow(
            g.label,
            GestureAction.entries,
            action,
            name = ::gestureActionName,
            description = if (action != GestureAction.OPEN_APP) "" else opens?.let { "Opens $it" } ?: "No app chosen",
            onSelect = { v ->
                onChange { g.set(it, v) }
                if (v == GestureAction.OPEN_APP) picking = g
            },
            icon = g.icon,
            optionIcon = ::gestureActionIcon,
        )
    }
    if (!serviceOn && list.any { it.get(s).needsAccessibility }) {
        LinkRow("Allow in Accessibility", "Needed for Lock, Recents, Screenshot and Power menu", warn = true, icon = Icons.Rounded.Accessibility) {
            SystemActions.openAccessibilitySettings(context)
        }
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
    GestureAction.NONE -> Icons.Rounded.Block
    GestureAction.OPEN_DRAWER -> Icons.Rounded.Apps
    GestureAction.SEARCH -> Icons.Rounded.Search
    GestureAction.NOTIFICATIONS -> Icons.Rounded.Notifications
    GestureAction.QUICK_SETTINGS -> Icons.Rounded.Tune
    GestureAction.LOCK_SCREEN -> Icons.Rounded.Lock
    GestureAction.RECENTS -> Icons.Rounded.ViewCarousel
    GestureAction.WIDGETS -> Icons.Rounded.Widgets
    GestureAction.KIRIE_SETTINGS -> Icons.Rounded.Settings
    GestureAction.OPEN_APP -> Icons.Rounded.Star
    GestureAction.TORCH -> Icons.Rounded.FlashlightOn
    GestureAction.SCREENSHOT -> Icons.Rounded.Screenshot
    GestureAction.POWER_MENU -> Icons.Rounded.PowerSettingsNew
    GestureAction.NEXT_WALLPAPER -> Icons.Rounded.Wallpaper
}

// ---- Notch taps ----

private class NotchTapSetting(
    val label: String,
    val get: (LauncherSettings) -> NotchAction,
    val set: (LauncherSettings, NotchAction) -> LauncherSettings,
)

private val NOTCH_TAPS = listOf(
    NotchTapSetting("Tap once", { it.notchSingleTap }, { s, v -> s.copy(notchSingleTap = v) }),
    NotchTapSetting("Tap twice", { it.notchDoubleTap }, { s, v -> s.copy(notchDoubleTap = v) }),
    NotchTapSetting("Tap three times", { it.notchTripleTap }, { s, v -> s.copy(notchTripleTap = v) }),
)

/**
 * Notch taps: an action for one, two and three taps on the notch, in any app. The switch alone
 * isn't enough; Kirie's accessibility service must also be on, so this checks for it each time
 * settings comes back into view and offers the setup guide until it is.
 */
@Composable
internal fun NotchPage(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        if (serviceOn) showSetup = false
        onPauseOrDispose { }
    }
    Section(
        "Notch taps",
        note = "Tap the camera cutout at the top of the screen. Pulling down there still opens notifications.",
        keywords = "camera cutout",
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            SwitchRow("Notch taps", "Needs Android 9", checked = false, enabled = false) {}
            return@Section
        }
        SwitchRow(
            "Notch taps",
            if (!s.notchTaps) "" else if (serviceOn) "On in every app" else "One step left",
            s.notchTaps,
        ) { on ->
            onChange { it.copy(notchTaps = on) }
            if (on && !serviceOn) showSetup = true
        }
        if (s.notchTaps && !serviceOn) {
            ActionRow("Finish setup", "Allow Kirie in Accessibility", { showSetup = true }, danger = true, icon = Icons.Rounded.Accessibility)
        }
        NOTCH_TAPS.forEach { t ->
            PickerRow(
                t.label,
                NotchAction.entries,
                t.get(s),
                name = ::notchActionName,
                onSelect = { v -> onChange { t.set(it, v) } },
                enabled = s.notchTaps,
                optionIcon = ::notchActionIcon,
            )
        }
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
    NotchAction.NONE -> Icons.Rounded.Block
    NotchAction.TORCH -> Icons.Rounded.FlashlightOn
    NotchAction.SCREENSHOT -> Icons.Rounded.Screenshot
    NotchAction.LOCK_SCREEN -> Icons.Rounded.Lock
    NotchAction.NOTIFICATIONS -> Icons.Rounded.Notifications
    NotchAction.QUICK_SETTINGS -> Icons.Rounded.Tune
    NotchAction.RECENTS -> Icons.Rounded.ViewCarousel
}
