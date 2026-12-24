package dev.kirie.launcher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Whether the widgets here can be seen and are standing still. The home screen can provide a
 * function that is false while a page swipes, or while the drawer or settings cover it, and
 * clocks and progress lines stop until it is true again. It is read outside composition, so a
 * change recomposes nothing. Provide one remembered function, not a new one each time.
 */
internal val LocalWidgetsLive = staticCompositionLocalOf<() -> Boolean> { { true } }

/** Runs [block] while Kirie is on screen and the widgets can be seen; starts it afresh each time they can again. */
@Composable
internal fun WhileSeen(key: Any?, block: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val live = rememberUpdatedState(LocalWidgetsLive.current)
    val run = rememberUpdatedState(block)
    LaunchedEffect(lifecycle, key) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { live.value() }.collectLatest { if (it) run.value() }
        }
    }
}

/**
 * The time, moved on every [stepMs] (on the second or the minute), but only while the widgets
 * can be seen: in the background nothing draws them, so waking up wastes battery. Coming back
 * reads the time at once, and so does a change of time, time zone or date (travel, daylight
 * saving, setting the clock by hand). Read it as late as possible: in draw code, if it can be.
 */
@Composable
internal fun rememberTime(stepMs: Long): LongState {
    val context = LocalContext.current
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    WhileSeen(stepMs) {
        while (true) {
            val time = System.currentTimeMillis()
            now.longValue = time
            delay(stepMs - time % stepMs + 15)
        }
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) { now.longValue = System.currentTimeMillis() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now
}

/** The time, a minute at a time. */
@Composable
internal fun rememberMinute(): Long = rememberTime(60_000).longValue
