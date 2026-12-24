package dev.kirie.launcher.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring

/** Kirie moves on springs, so an animation that is interrupted carries on from where it was. */
object KirieMotion {
    /** Things that move or change size: a small overshoot. */
    fun <T> spatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.78f, stiffness = 420f)

    /** Small, quick things: a press, a chip, a switch. */
    fun <T> quick(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.7f, stiffness = 900f)

    /** Colours and fades: never overshoot. */
    fun <T> effects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 700f)
}
