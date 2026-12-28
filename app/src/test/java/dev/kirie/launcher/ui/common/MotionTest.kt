package dev.kirie.launcher.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import dev.kirie.launcher.data.Backup
import dev.kirie.launcher.ui.settings.switchThumb
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    // ---- Elastic pull ----

    @Test
    fun `a pull gives less and less, and never more than its most`() {
        assertEquals(0f, elastic(0f, 100f), 0f)
        assertTrue(elastic(20f, 100f) in 8f..11f)
        assertTrue(elastic(200f, 100f) - elastic(180f, 100f) < elastic(20f, 100f))
        assertTrue(elastic(100_000f, 100f) < 100f)
        assertEquals(-elastic(50f, 100f), elastic(-50f, 100f), 0.001f)
    }

    @Test
    fun `going back takes in the pull before the list moves`() {
        assertEquals(30f, takenIn(50f, -20f), 0f)
        assertEquals(0f, takenIn(50f, -80f), 0f)
        assertEquals(50f, takenIn(50f, 20f), 0f)
        assertEquals(0f, takenIn(0f, -20f), 0f)
    }

    // ---- Drag tilt ----

    @Test
    fun `what is dragged leans the way it goes, no further than it may, and comes to rest`() {
        val tilt = DragTilt(most = 14f)
        var furthest = 0f
        repeat(60) { furthest = maxOf(furthest, tilt.step(3_000f, 0.016f)) }
        assertEquals(14f, tilt.angle, 0.5f)
        // The swing past it stays small.
        assertTrue("$furthest", furthest < 14f * 1.25f)
        repeat(120) { tilt.step(0f, 0.016f) }
        assertTrue(tilt.atRest)
        repeat(30) { tilt.step(-600f, 0.016f) }
        assertTrue(tilt.angle < 0f)
    }

    @Test
    fun `slow frames don't make it swing out of hand`() {
        val tilt = DragTilt(most = 14f)
        repeat(200) { i -> assertTrue(kotlin.math.abs(tilt.step(if (i % 20 < 10) 4_000f else -4_000f, 0.032f)) < 40f) }
    }

    // ---- Switch ----

    @Test
    fun `the thumb rests round at both ends, draws out on the way and is pressed together past them`() {
        assertEquals(Rect(4f, 4f, 28f, 28f), switchThumb(0f, 0f))
        assertEquals(Rect(24f, 4f, 48f, 28f), switchThumb(1f, 0f))
        val fast = switchThumb(0.5f, 11f)
        assertTrue(fast.width > 30f && fast.height < 20f)
        val landing = switchThumb(1.1f, 0f)
        assertEquals(48f, landing.right, 0f)
        assertTrue(landing.width < 24f && landing.height > 24f)
    }

    // ---- Menu ----

    private fun menu(item: IntRect, menu: IntSize = IntSize(300, 500)): Pair<IntOffset, TransformOrigin> {
        var origin = TransformOrigin.Center
        val at = MenuPlace(48, 8) { origin = it }.calculatePosition(item, IntSize(1000, 2000), LayoutDirection.Ltr, menu)
        return at to origin
    }

    @Test
    fun `a menu grows from the side that faces its item`() {
        // Under it, from its top.
        val (under, fromTop) = menu(IntRect(100, 200, 300, 400))
        assertEquals(IntOffset(100, 400), under)
        assertEquals(0f, fromTop.pivotFractionY, 0f)
        assertEquals(1 / 3f, fromTop.pivotFractionX, 0.01f)
        // At the bottom of the screen over it, from its end.
        val (over, fromBottom) = menu(IntRect(100, 1700, 300, 1900))
        assertEquals(IntOffset(100, 1200), over)
        assertEquals(1f, fromBottom.pivotFractionY, 0f)
        // In line with the item's own right where there is no room to its right, and never against the edge.
        assertEquals(650, menu(IntRect(750, 200, 950, 400)).first.x)
        assertEquals(692, menu(IntRect(800, 200, 1000, 400)).first.x)
    }

    @Test
    fun `a menu taller than the screen still starts on it`() {
        assertEquals(0, menu(IntRect(100, 900, 300, 1100), IntSize(300, 2000)).first.y)
    }

    // ---- Search ----

    @Test
    fun `the search page opens from the bar to the whole screen`() {
        val bar = Rect(40f, 1500f, 960f, 1600f)
        fun opening(p: Float) = (UnrollShape(bar, p).createOutline(Size(1000f, 2000f), LayoutDirection.Ltr, Density(1f)) as Outline.Rounded).roundRect
        assertEquals(bar.topLeft, Offset(opening(0f).left, opening(0f).top))
        assertEquals(50f, opening(0f).topLeftCornerRadius.x, 0f)
        assertEquals(Size(1000f, 2000f), Size(opening(1f).width, opening(1f).height))
        assertEquals(0f, opening(1f).topLeftCornerRadius.x, 0f)
    }

    // ---- Backup ----

    @Test
    fun `a backup that failed says why`() {
        assertTrue("space" in Backup.problemOf(IOException("write failed: ENOSPC (No space left on device)")))
        assertEquals(Backup.CANT_WRITE, Backup.problemOf(SecurityException("no")))
    }
}
