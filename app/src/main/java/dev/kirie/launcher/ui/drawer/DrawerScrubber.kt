package dev.kirie.launcher.ui.drawer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Room the list leaves at its end for the letters. The strip itself is a little wider to touch. */
internal val SCRUBBER_ROOM = 28.dp
private val TOUCH_WIDTH = 32.dp
private val BUBBLE = 64.dp

/**
 * The A–Z strip on the drawer's edge. Touch or slide along it to jump: the letters swell under
 * the finger and the current one shows in a big bubble beside it. On a short strip only every
 * second or third letter is written, but all of them can be reached.
 */
@Composable
internal fun Scrubber(letters: List<String>, onLetter: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val haptics = LocalHapticFeedback.current
    val currentOnLetter by rememberUpdatedState(onLetter)
    var active by remember { mutableStateOf<Int?>(null) }
    // The last letter touched, still shown while the bubble shrinks away.
    var last by remember { mutableIntStateOf(0) }
    var height by remember { mutableFloatStateOf(1f) }
    // Both are read only while drawing.
    val finger = remember { Animatable(0f) }
    val lift = animateFloatAsState(if (active != null) 1f else 0f, KirieMotion.spatial(), label = "scrubber")
    LaunchedEffect(active) {
        val target = active?.toFloat() ?: return@LaunchedEffect
        // A new touch starts at the finger; sliding moves there.
        if (lift.value < 0.1f) finger.snapTo(target) else finger.animateTo(target, KirieMotion.quick())
    }
    val bubbleShown by remember { derivedStateOf { lift.value > 0.01f } }

    val measurer = rememberTextMeasurer(cacheSize = 32)
    val texts = remember(letters, measurer, Brand) {
        val style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        letters.map { measurer.measure(it, style) }
    }
    // Letters lean towards the middle of the screen.
    val inward = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f

    Box(
        modifier
            .padding(vertical = 12.dp)
            .heightIn(max = 26.dp * letters.size)
            .fillMaxHeight()
            .width(TOUCH_WIDTH)
            .onSizeChanged { height = it.height.toFloat().coerceAtLeast(1f) }
            .clearAndSetSemantics {
                contentDescription = "Jump to letter"
                stateDescription = letters[last.coerceAtMost(letters.lastIndex)]
                progressBarRangeInfo = ProgressBarRangeInfo(
                    last.coerceAtMost(letters.lastIndex).toFloat(),
                    0f..letters.lastIndex.toFloat(),
                    (letters.size - 2).coerceAtLeast(0),
                )
                setProgress { value ->
                    last = value.roundToInt().coerceIn(0, letters.lastIndex)
                    currentOnLetter(last)
                    true
                }
            }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun pick(y: Float) {
                        val i = ((y / size.height.coerceAtLeast(1)) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        if (i != active) {
                            active = i
                            last = i
                            // A light tick per letter, as on Pixel's and One UI's scrollers.
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            currentOnLetter(i)
                        }
                    }
                    try {
                        pick(down.position.y)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            pick(change.position.y)
                            change.consume()
                        }
                    } finally {
                        active = null
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val slot = size.height / letters.size
            val tallest = texts.maxOf { it.size.height }
            val step = ceil(tallest / slot).toInt().coerceAtLeast(1)
            val up = lift.value.coerceAtLeast(0f)
            val x = size.width / 2f - inward * 3.dp.toPx()
            val slide = inward * 14.dp.toPx()
            texts.forEachIndexed { i, text ->
                if (i % step != 0) return@forEachIndexed
                val near = (1f - abs(i - finger.value) / 3f).coerceAtLeast(0f) * up
                val y = slot * (i + 0.5f)
                withTransform({
                    translate(left = slide * near)
                    scale(1f + 0.5f * near, 1f + 0.5f * near, pivot = Offset(x, y))
                }) {
                    drawText(
                        text,
                        color = if (near > 0.7f) colors.accent else colors.muted,
                        topLeft = Offset(x - text.size.width / 2f, y - text.size.height / 2f),
                    )
                }
            }
        }
        if (bubbleShown) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    // Bigger than the strip: let it hang out over the list.
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset(x = -(BUBBLE + 20.dp))
                    .size(BUBBLE)
                    .graphicsLayer {
                        val p = lift.value.coerceAtLeast(0f)
                        translationY = height * (finger.value + 0.5f) / letters.size - size.height / 2f
                        transformOrigin = TransformOrigin(if (inward < 0f) 1f else 0f, 0.5f)
                        scaleX = p
                        scaleY = p
                        alpha = p.coerceAtMost(1f)
                    }
                    .background(colors.accent, CircleShape),
            ) {
                Text(
                    letters[last.coerceAtMost(letters.lastIndex)],
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = colors.onAccent),
                )
            }
        }
    }
}
