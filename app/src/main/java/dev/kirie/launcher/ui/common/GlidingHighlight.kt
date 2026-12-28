package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The mark of what is chosen, sliding from one choice to the next. The edge in front leaves first
 * and the one behind follows, so it stretches on the way.
 */
@Stable
class GlidingHighlight {
    private val left = Animatable(0f)
    private val top = Animatable(0f)
    private val right = Animatable(0f)
    private val bottom = Animatable(0f)
    private var placed by mutableStateOf(false)

    /** Where it is now, or null before it has been anywhere. Read it while drawing only. */
    fun now(): Rect? = if (placed) Rect(left.value, top.value, right.value, bottom.value) else null

    internal suspend fun moveTo(to: Rect) {
        if (!placed) {
            left.snapTo(to.left); top.snapTo(to.top); right.snapTo(to.right); bottom.snapTo(to.bottom)
            placed = true
            return
        }
        coroutineScope {
            launch { left.animateTo(to.left, if (to.left < left.value) LEAD else FOLLOW) }
            launch { right.animateTo(to.right, if (to.right > right.value) LEAD else FOLLOW) }
            launch { top.animateTo(to.top, if (to.top < top.value) LEAD else FOLLOW) }
            launch { bottom.animateTo(to.bottom, if (to.bottom > bottom.value) LEAD else FOLLOW) }
        }
    }

    private companion object {
        val LEAD = spring<Float>(dampingRatio = 0.86f, stiffness = 950f)
        val FOLLOW = spring<Float>(dampingRatio = 0.9f, stiffness = 480f)
    }
}

/** A highlight that goes to [target] whenever that changes. A new [key] starts it afresh, already in place. */
@Composable
fun rememberGlidingHighlight(target: Rect?, key: Any? = null): GlidingHighlight {
    val highlight = remember(key) { GlidingHighlight() }
    LaunchedEffect(highlight, target) { if (target != null) highlight.moveTo(target) }
    return highlight
}
