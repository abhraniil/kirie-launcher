package dev.kirie.launcher.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first

/**
 * How far something hanging from the finger leans, in degrees: into the way it is moved, more the
 * faster it goes but at most [most], swinging a little as it comes to rest.
 */
internal class DragTilt(private val most: Float) {
    var angle = 0f
        private set
    private var swing = 0f
    private var pace = 0f

    val atRest: Boolean get() = angle == 0f && swing == 0f && pace == 0f

    /** One frame of [seconds] in which the finger went sideways at [velocity] (dp a second). */
    fun step(velocity: Float, seconds: Float): Float {
        // A finger's speed jumps about from frame to frame.
        pace += (velocity - pace) * (seconds / SMOOTHING).coerceAtMost(1f)
        val lean = (pace * DEGREES_PER_SPEED).coerceIn(-most, most)
        swing += ((lean - angle) * STIFFNESS - swing * DRAG) * seconds
        angle += swing * seconds
        if (abs(angle) < 0.05f && abs(swing) < 0.5f && abs(pace) < 4f) {
            angle = 0f
            swing = 0f
            pace = 0f
        }
        return angle
    }

    private companion object {
        const val SMOOTHING = 0.045f
        const val DEGREES_PER_SPEED = 0.018f
        const val STIFFNESS = 260f
        val DRAG = 2 * 0.5f * sqrt(STIFFNESS)
    }
}

/** The tilt of what [drag] carries, for a graphics layer. Rests while the finger does. [key] is what is dragged. */
@Composable
internal fun rememberDragTilt(drag: DragController, key: Any, most: Float): FloatState {
    val angle = remember(key) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current.density
    LaunchedEffect(key) {
        // Animations are turned off in Android's settings.
        if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        val tilt = DragTilt(most)
        var x = drag.position.x
        var last = withFrameNanos { it }
        while (true) {
            if (tilt.atRest) {
                snapshotFlow { drag.position.x }.first { it != x }
                last = withFrameNanos { it }
            }
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1e9f).coerceIn(0.001f, 0.032f)
            last = now
            val at = drag.position.x
            angle.floatValue = tilt.step((at - x) / density / seconds, seconds)
            x = at
        }
    }
    return angle
}
