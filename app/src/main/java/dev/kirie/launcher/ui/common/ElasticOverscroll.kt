package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The end of a list or of the home pages: it gives a little under the finger, less the further it is
 * pulled, and springs back. The same on every Android version, where the system's own is a glow on
 * older ones.
 */
class ElasticOverscrollFactory(private val density: Density) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = ElasticOverscroll(with(density) { GIVE.toPx() })
    override fun equals(other: Any?) = other is ElasticOverscrollFactory && other.density == density
    override fun hashCode() = density.hashCode()
}

private class ElasticOverscroll(private val give: Float) : OverscrollEffect {
    /** How far the finger has gone past the end; what shows of it is [elastic]. */
    private var pull by mutableFloatStateOf(0f)
    private var sideways = false
    private var settling: Job? = null

    override val isInProgress: Boolean get() = pull != 0f

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        if (source != NestedScrollSource.UserInput) return performScroll(delta)
        settling?.cancel()
        if (delta.x != 0f) sideways = true else if (delta.y != 0f) sideways = false
        // On the way back the finger first takes in what was pulled out, then scrolls.
        val before = pull
        pull = takenIn(before, delta.along())
        val back = (pull - before).asOffset()
        val left = delta - back
        val scrolled = performScroll(left)
        val over = (left - scrolled).along()
        if (abs(over) > 0.5f) pull += over
        return back + scrolled
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        settling?.cancel()
        // Let go while pulled out: back at once, and the list goes on by itself.
        if (pull != 0f) {
            springBack(0f)
            performFling(velocity)
            return
        }
        val rest = velocity - performFling(velocity)
        // It came to its end with speed left: a small bump.
        val bump = (if (sideways) rest.x else rest.y).coerceIn(-give * MOST_BUMP, give * MOST_BUMP)
        if (abs(bump) > give) springBack(bump)
    }

    /** On its own and not as part of the fling: a page that is told to go elsewhere ends that, and must not stay pulled out. */
    private fun springBack(speed: Float) {
        if (layer.isAttached) settling = layer.coroutineScope.launch { settle(speed) } else pull = 0f
    }

    private suspend fun settle(speed: Float) {
        AnimationState(pull, speed).animateTo(0f, spring(dampingRatio = 1f, stiffness = 320f, visibilityThreshold = 0.5f)) { pull = value }
        pull = 0f
    }

    private fun Offset.along() = if (sideways) x else y
    private fun Float.asOffset() = if (sideways) Offset(this, 0f) else Offset(0f, this)

    private val layer: Modifier.Node = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                // Read in the layer only: pulling moves what is there without laying it out again.
                placeable.placeWithLayer(0, 0) {
                    val shown = elastic(pull, give)
                    if (sideways) translationX = shown else translationY = shown
                }
            }
        }
    }
    override val node: DelegatableNode get() = layer
}

/** [pull] after the finger moved by [delta]: only a move back towards the list takes from it, never past nothing. */
internal fun takenIn(pull: Float, delta: Float): Float = when {
    pull == 0f || delta == 0f || pull.sign == delta.sign -> pull
    abs(delta) >= abs(pull) -> 0f
    else -> pull + delta
}

/** What shows of a pull: about half of a small one, and never more than [give]. */
internal fun elastic(pull: Float, give: Float): Float =
    if (give <= 0f) 0f else pull.sign * give * (1f - 1f / (abs(pull) * 0.55f / give + 1f))

/** The most a list gives. */
private val GIVE = 110.dp

/** The fastest a list can hit its end, in [GIVE]s a second. */
private const val MOST_BUMP = 14f
