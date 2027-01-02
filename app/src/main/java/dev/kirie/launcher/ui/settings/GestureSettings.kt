package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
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

/** The two Ultimate adds, offered only once it is bought. */
private val EDGES = listOf(
    GestureSetting(Gesture.EDGE_LEFT, "Swipe from the left edge", { it.edgeLeftAction }, { s, v -> s.copy(edgeLeftAction = v) }),
    GestureSetting(Gesture.EDGE_RIGHT, "Swipe from the right edge", { it.edgeRightAction }, { s, v -> s.copy(edgeRightAction = v) }),
)

/**
 * Every action, with the one that opens an app near the end: it has the apps themselves to choose from.
 * Kirie's gestures service needs Android 9, so before that the actions that run through it aren't offered.
 */
private val ACTIONS = (GestureAction.entries - GestureAction.OPEN_APP - GestureAction.NONE + GestureAction.OPEN_APP + GestureAction.NONE)
    .filter { !it.needsAccessibility || android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P }

/** Gesture actions only Kirie Ultimate offers. */
private val ULTIMATE_ACTIONS = setOf(GestureAction.NEXT_WALLPAPER, GestureAction.VOICE_SEARCH)

/** Which topic a gesture has. */
private val Gesture.topic get() = when (this) {
    Gesture.SWIPE_UP -> "swipe-up"; Gesture.SWIPE_DOWN -> "swipe-down"
    Gesture.DOUBLE_TAP -> "double-tap"
    Gesture.PINCH_IN -> "pinch-in"; Gesture.PINCH_OUT -> "pinch-out"
    Gesture.TWO_FINGER_UP -> "two-fingers-up"; Gesture.TWO_FINGER_DOWN -> "two-fingers-down"
    Gesture.HOME_BUTTON -> "home-button"
    Gesture.EDGE_LEFT -> "edge-left"
    Gesture.EDGE_RIGHT -> "edge-right"
}

/** A topic for each gesture on the home screen. [homeButton] is the picture of the one at the phone's end. */
internal fun gestureTopics(s: LauncherSettings, onChange: Change, apps: List<AppInfo>, home: TopicPreview, homeButton: TopicPreview, ultimate: Boolean = false): List<SettingsTopic> =
    (if (ultimate) GESTURES + EDGES else GESTURES).mapIndexed { i, g ->
        val id = g.gesture.topic
        SettingsTopic(
            id, g.label, { g.valueIn(s, apps) }, if (g.gesture == Gesture.HOME_BUTTON) homeButton else home,
            group = if (i == 0) "On the home screen" else null,
            newCard = g.gesture == Gesture.PINCH_IN || g.gesture == Gesture.TWO_FINGER_UP || g.gesture == Gesture.EDGE_LEFT,
        ) { open -> GestureTopic(id, g, s, onChange, apps, ultimate, open) }
    }

/** What a gesture does now, by name. */
private fun GestureSetting.valueIn(s: LauncherSettings, apps: List<AppInfo>): String {
    val action = get(s)
    val app = if (action == GestureAction.OPEN_APP) s.gestureApps[gesture] else null
    return apps.firstOrNull { it.key == app }?.label ?: gestureActionName(action)
}

/** What one gesture does: an action, or any app. */
@Composable
private fun GestureTopic(id: String, g: GestureSetting, s: LauncherSettings, onChange: Change, apps: List<AppInfo>, ultimate: Boolean, open: (String) -> Unit) {
    val context = LocalContext.current
    val action = g.get(s)
    Section(g.label, keywords = "gestures home screen") {
        if (inSearch()) {
            ActionRow(g.label, onClick = { open(id) }, value = g.valueIn(s, apps))
            return@Section
        }
        // Ahead of what is stored: until an app is chosen the gesture keeps doing what it did.
        var pickApp by remember { mutableStateOf(action == GestureAction.OPEN_APP) }
        // Counts the taps that ask for an app: each brings the apps, which come up under the actions, into view.
        var asked by remember { mutableIntStateOf(0) }
        val appsInView = remember { BringIntoViewRequester() }
        LaunchedEffect(asked) {
            if (asked == 0) return@LaunchedEffect
            withFrameNanos { }
            appsInView.bringIntoView()
        }
        PillRow(
            g.label, if (ultimate) ACTIONS else ACTIONS - ULTIMATE_ACTIONS, if (pickApp) GestureAction.OPEN_APP else action, ::gestureActionName,
            { v ->
                pickApp = v == GestureAction.OPEN_APP
                if (pickApp) asked++ else onChange { g.set(it, v) }
            },
            columns = 2, labelled = false,
        )
        if (pickApp) {
            val app = s.gestureApps[g.gesture].takeIf { action == GestureAction.OPEN_APP }
            Box(Modifier.bringIntoViewRequester(appsInView)) {
                AppGrid(
                    apps, setOfNotNull(app),
                    onTap = { picked -> onChange { g.set(it, GestureAction.OPEN_APP).copy(gestureApps = it.gestureApps + (g.gesture to picked.key)) } },
                    onText = "Chosen", offText = "Not chosen", columns = 5, firstRows = 3,
                )
            }
        }
        if (g.gesture == Gesture.HOME_BUTTON) NoteText("When you are already on the home screen.")
        if (!pickApp && action.needsAccessibility && !gesturesAllowed()) {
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
    GestureAction.OPEN_APP -> "An app…"
    GestureAction.TORCH -> "Torch"
    GestureAction.SCREENSHOT -> "Screenshot"
    GestureAction.POWER_MENU -> "Power menu"
    GestureAction.NEXT_WALLPAPER -> "Next wallpaper"
    GestureAction.VOICE_SEARCH -> "Voice search"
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

/** A topic for one, two and three taps on the notch, in any app. */
internal fun notchTopics(s: LauncherSettings, onChange: Change, preview: TopicPreview): List<SettingsTopic> =
    NOTCH_TAPS.mapIndexed { taps, label ->
        SettingsTopic("notch-${taps + 1}", label, { notchActionName(s.notchActions()[taps]) }, preview, group = if (taps == 0) "Tap the notch, in any app" else null) { open ->
            NotchTopic(taps, label, s, onChange, open)
        }
    }

/**
 * What a number of taps on the notch does. Choosing isn't enough; Kirie's accessibility service must
 * also be on, so the way to do that shows until it is.
 */
@Composable
private fun NotchTopic(taps: Int, label: String, s: LauncherSettings, onChange: Change, open: (String) -> Unit) {
    val context = LocalContext.current
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    val action = s.notchActions()[taps]
    Section("Taps on the notch", keywords = "camera cutout gestures") {
        if (inSearch()) {
            ActionRow(label, onClick = { open("notch-${taps + 1}") }, value = notchActionName(action))
            return@Section
        }
        if (!supported) {
            NoteText("Taps on the notch need Android 9.")
            return@Section
        }
        PillRow(label, NOTCH_ACTIONS, action, ::notchActionName, { v -> onChange { it.withNotchAction(taps, v) } }, columns = 2, labelled = false)
        if (action != NotchAction.NONE && !gesturesAllowed()) {
            NotchSetup({ SystemActions.openAccessibilitySettings(context) }, { SystemActions.openKirieAppInfo(context) })
        }
    }
}

/** Nothing comes last, as for the other gestures. */
private val NOTCH_ACTIONS = NotchAction.entries - NotchAction.NONE + NotchAction.NONE

@Composable
internal fun StatusBarTopic(s: LauncherSettings, onChange: Change) {
    Section("Status bar", keywords = "gestures top edge") {
        SwitchRow("Hide the status bar", "", s.hideStatusBar) { v -> onChange { it.copy(hideStatusBar = v) } }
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
