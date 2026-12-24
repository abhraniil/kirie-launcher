package dev.kirie.launcher.ui.home

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How far the app drawer is open. A finger can hold it ([FingerDriven]); let go, it carries on
 * at the finger's speed on a spring, and it can be caught again on the way.
 *
 * Read [progress] only in graphics layers and draw code: it changes every frame.
 */
@Stable
class DrawerMotion(open: Boolean, private val scope: CoroutineScope, private val onSettle: (Boolean) -> Unit) : FingerDriven {
    private var position by mutableFloatStateOf(if (open) 1f else 0f)

    /** 0 is closed, 1 is open. The spring may run past either end; the drawer doesn't. */
    val progress: Float get() = position.coerceIn(0f, 1f)

    /** How far the drawer moves from closed to open, in px, so it stays under the finger. */
    var travel = 1f

    /** From this speed on (px per second) a flick decides, wherever the drawer is. */
    var fling = 1f

    /** The animation speed setting: above 1 is slower. */
    var pace = 1f

    private var target = position
    private var speed = 0f
    private var held = false
    private var heldFrom = 0f
    private var running: Job? = null

    /** On its way, and far enough from open that a touch is meant for the drawer, not its list. */
    val catchable: Boolean get() = running?.isActive == true && (target == 0f || progress < 0.85f)

    /** Opens or closes on the spring, unless a finger has it or it is already going there. */
    fun settle(open: Boolean) {
        val to = if (open) 1f else 0f
        if (held || (to == target && (running?.isActive == true || position == to))) return
        springTo(to)
    }

    override fun grab() {
        running?.cancel()
        position = progress
        heldFrom = position
        speed = 0f
        held = true
    }

    override fun moveBy(dy: Float) {
        position = (position - dy / travel).coerceIn(0f, 1f)
    }

    override fun letGo(velocity: Float) {
        held = false
        val open = settlesOpen(position, heldFrom, -velocity, fling)
        speed = -velocity / travel
        springTo(if (open) 1f else 0f)
        onSettle(open)
    }

    private fun springTo(to: Float) {
        target = to
        running?.cancel()
        running = scope.launch {
            // KirieMotion.spatial's pace without its overshoot: a full screen has nowhere to bounce.
            animate(
                initialValue = position,
                targetValue = to,
                initialVelocity = speed,
                animationSpec = spring(dampingRatio = 1f, stiffness = 420f / (pace * pace), visibilityThreshold = 0.0005f),
            ) { value, velocity ->
                position = value
                speed = velocity
            }
            speed = 0f
        }
    }
}

/**
 * Whether the drawer opens when it is let go at [progress], having been taken hold of at [from].
 * [upward] is the finger's speed. A flick wins; otherwise about a third of the way is enough.
 */
internal fun settlesOpen(progress: Float, from: Float, upward: Float, fling: Float): Boolean = when {
    upward > fling -> true
    upward < -fling -> false
    from < 0.5f -> progress > 0.3f
    else -> progress > 0.7f
}
