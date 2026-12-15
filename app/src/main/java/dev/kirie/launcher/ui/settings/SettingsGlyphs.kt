package dev.kirie.launcher.ui.settings

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** A small line icon drawn in one colour, in the same hand as the tab icons. */
internal typealias Glyph = DrawScope.(Color) -> Unit

private fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float) {
    val w = size.width
    drawLine(c, Offset(w * x1, w * y1), Offset(w * x2, w * y2), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.outline() = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.box(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 0.08f) {
    val s = size.width
    drawRoundRect(c, Offset(s * x, s * y), Size(s * w, s * h), CornerRadius(s * r), style = outline())
}

private fun DrawScope.ring(c: Color, x: Float, y: Float, r: Float) =
    drawCircle(c, size.width * r, Offset(size.width * x, size.width * y), style = outline())

private fun DrawScope.dot(c: Color, x: Float, y: Float, r: Float = 0.07f) =
    drawCircle(c, size.width * r, Offset(size.width * x, size.width * y))

private fun DrawScope.poly(c: Color, vararg pts: Float) {
    val w = size.width
    val p = Path().apply {
        moveTo(w * pts[0], w * pts[1])
        var i = 2
        while (i < pts.size) { lineTo(w * pts[i], w * pts[i + 1]); i += 2 }
    }
    drawPath(p, c, style = outline())
}

/** Arrow head pointing up at (x, y). */
private fun DrawScope.headUp(c: Color, x: Float, y: Float) = poly(c, x - 0.14f, y + 0.14f, x, y, x + 0.14f, y + 0.14f)
private fun DrawScope.headDown(c: Color, x: Float, y: Float) = poly(c, x - 0.14f, y - 0.14f, x, y, x + 0.14f, y - 0.14f)

// Sections

/** Nine dots: the home grid. */
internal val GlyphGrid: Glyph = { c ->
    for (x in listOf(0.2f, 0.5f, 0.8f)) for (y in listOf(0.2f, 0.5f, 0.8f)) dot(c, x, y)
}

/** A tray with three icons: the dock. */
internal val GlyphDock: Glyph = { c ->
    box(c, 0.06f, 0.5f, 0.88f, 0.36f, 0.12f)
    dot(c, 0.3f, 0.68f); dot(c, 0.5f, 0.68f); dot(c, 0.7f, 0.68f)
}

/** A big and a small tile: widgets. */
internal val GlyphWidget: Glyph = { c ->
    box(c, 0.08f, 0.08f, 0.84f, 0.4f)
    box(c, 0.08f, 0.58f, 0.36f, 0.34f)
    box(c, 0.56f, 0.58f, 0.36f, 0.34f)
}

/** A seal-like square with a dot: an app. */
internal val GlyphApp: Glyph = { c ->
    box(c, 0.12f, 0.12f, 0.76f, 0.76f, 0.24f)
    dot(c, 0.5f, 0.5f, 0.12f)
}

/** A magnifier. */
internal val GlyphSearch: Glyph = { c ->
    ring(c, 0.42f, 0.42f, 0.3f)
    line(c, 0.64f, 0.64f, 0.9f, 0.9f)
}

/** A fingertip with an upward trail. */
internal val GlyphGesture: Glyph = { c ->
    dot(c, 0.5f, 0.78f, 0.14f)
    line(c, 0.5f, 0.56f, 0.5f, 0.12f)
    headUp(c, 0.5f, 0.1f)
}

/** A phone outline with a notch. */
internal val GlyphNotch: Glyph = { c ->
    box(c, 0.22f, 0.06f, 0.56f, 0.88f, 0.12f)
    line(c, 0.42f, 0.16f, 0.58f, 0.16f)
}

/** A half-inked circle: colour. */
internal val GlyphColour: Glyph = { c ->
    val r = size.width * 0.4f
    drawCircle(c, r, center, style = outline())
    drawArc(c, 90f, 180f, useCenter = true, topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2))
}

/** A letter A: type. */
internal val GlyphFont: Glyph = { c ->
    poly(c, 0.18f, 0.9f, 0.5f, 0.1f, 0.82f, 0.9f)
    line(c, 0.31f, 0.58f, 0.69f, 0.58f)
}

/** Three speed lines: motion. */
internal val GlyphMotion: Glyph = { c ->
    line(c, 0.1f, 0.28f, 0.7f, 0.28f)
    line(c, 0.3f, 0.5f, 0.9f, 0.5f)
    line(c, 0.1f, 0.72f, 0.6f, 0.72f)
}

/** A tile with a dot on its corner: notification dots. */
internal val GlyphDots: Glyph = { c ->
    box(c, 0.1f, 0.2f, 0.7f, 0.7f, 0.2f)
    dot(c, 0.78f, 0.22f, 0.13f)
}

/** An arrow leaving a tile: shortcuts. */
internal val GlyphShortcut: Glyph = { c ->
    box(c, 0.1f, 0.3f, 0.6f, 0.6f, 0.16f)
    line(c, 0.45f, 0.55f, 0.88f, 0.12f)
    poly(c, 0.6f, 0.12f, 0.88f, 0.12f, 0.88f, 0.4f)
}

/** A clock: history. */
internal val GlyphHistory: Glyph = { c ->
    ring(c, 0.5f, 0.5f, 0.4f)
    poly(c, 0.5f, 0.26f, 0.5f, 0.5f, 0.68f, 0.62f)
}

/** An hourglass: mindful pause. */
internal val GlyphPause: Glyph = { c ->
    line(c, 0.22f, 0.1f, 0.78f, 0.1f)
    line(c, 0.22f, 0.9f, 0.78f, 0.9f)
    poly(c, 0.28f, 0.1f, 0.28f, 0.22f, 0.72f, 0.78f, 0.72f, 0.9f)
    poly(c, 0.72f, 0.1f, 0.72f, 0.22f, 0.28f, 0.78f, 0.28f, 0.9f)
}

/** An arrow up out of a tray: back up. */
internal val GlyphBackup: Glyph = { c ->
    poly(c, 0.1f, 0.6f, 0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.6f)
    line(c, 0.5f, 0.68f, 0.5f, 0.1f)
    headUp(c, 0.5f, 0.1f)
}

/** An arrow down into a tray: restore. */
internal val GlyphRestore: Glyph = { c ->
    poly(c, 0.1f, 0.6f, 0.1f, 0.9f, 0.9f, 0.9f, 0.9f, 0.6f)
    line(c, 0.5f, 0.1f, 0.5f, 0.68f)
    headDown(c, 0.5f, 0.68f)
}

/** A sun-like wheel: system. */
internal val GlyphSystem: Glyph = { c ->
    ring(c, 0.5f, 0.5f, 0.2f)
    for (i in 0 until 8) {
        val a = Math.toRadians(i * 45.0)
        val cx = 0.5f; val cy = 0.5f
        line(c, cx + 0.3f * Math.cos(a).toFloat(), cy + 0.3f * Math.sin(a).toFloat(), cx + 0.42f * Math.cos(a).toFloat(), cy + 0.42f * Math.sin(a).toFloat())
    }
}

// Rows

/** A framed hill: wallpaper. */
internal val GlyphWallpaper: Glyph = { c ->
    box(c, 0.08f, 0.14f, 0.84f, 0.72f, 0.1f)
    poly(c, 0.14f, 0.78f, 0.4f, 0.48f, 0.58f, 0.66f, 0.7f, 0.54f, 0.86f, 0.74f)
    dot(c, 0.68f, 0.32f)
}

/** A small house: default home app. */
internal val GlyphHome: Glyph = { c ->
    poly(c, 0.1f, 0.48f, 0.5f, 0.1f, 0.9f, 0.48f)
    poly(c, 0.22f, 0.38f, 0.22f, 0.9f, 0.78f, 0.9f, 0.78f, 0.38f)
}

/** A bar across the top: the status bar. */
internal val GlyphStatusBar: Glyph = { c ->
    box(c, 0.22f, 0.06f, 0.56f, 0.88f, 0.12f)
    line(c, 0.3f, 0.22f, 0.7f, 0.22f)
}

/** A plus in a tile: add a widget. */
internal val GlyphAdd: Glyph = { c ->
    box(c, 0.1f, 0.1f, 0.8f, 0.8f, 0.2f)
    line(c, 0.5f, 0.32f, 0.5f, 0.68f)
    line(c, 0.32f, 0.5f, 0.68f, 0.5f)
}

/** A circular arrow: reset. */
internal val GlyphReset: Glyph = { c ->
    val r = size.width * 0.36f
    drawArc(c, -60f, 300f, useCenter = false, topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2), style = outline())
    poly(c, 0.62f, 0.08f, 0.7f, 0.2f, 0.56f, 0.28f)
}

/** An eye with a slash: hidden apps. */
internal val GlyphHidden: Glyph = { c ->
    val w = size.width
    val eye = Path().apply {
        moveTo(w * 0.06f, w * 0.5f)
        quadraticTo(w * 0.5f, w * 0.06f, w * 0.94f, w * 0.5f)
        quadraticTo(w * 0.5f, w * 0.94f, w * 0.06f, w * 0.5f)
    }
    drawPath(eye, c, style = outline())
    ring(c, 0.5f, 0.5f, 0.12f)
    line(c, 0.16f, 0.84f, 0.84f, 0.16f)
}

/** A pin: pinned apps. */
internal val GlyphPin: Glyph = { c ->
    poly(c, 0.3f, 0.1f, 0.7f, 0.1f, 0.62f, 0.44f, 0.8f, 0.6f, 0.2f, 0.6f, 0.38f, 0.44f, 0.3f, 0.1f)
    line(c, 0.5f, 0.6f, 0.5f, 0.92f)
}

// Gestures

internal val GlyphSwipeUp: Glyph = { c -> line(c, 0.5f, 0.9f, 0.5f, 0.12f); headUp(c, 0.5f, 0.1f) }

internal val GlyphSwipeDown: Glyph = { c -> line(c, 0.5f, 0.1f, 0.5f, 0.88f); headDown(c, 0.5f, 0.9f) }

internal val GlyphDoubleTap: Glyph = { c ->
    dot(c, 0.5f, 0.5f, 0.12f)
    ring(c, 0.5f, 0.5f, 0.38f)
}

internal val GlyphPinchIn: Glyph = { c ->
    line(c, 0.08f, 0.08f, 0.4f, 0.4f); poly(c, 0.4f, 0.18f, 0.4f, 0.4f, 0.18f, 0.4f)
    line(c, 0.92f, 0.92f, 0.6f, 0.6f); poly(c, 0.6f, 0.82f, 0.6f, 0.6f, 0.82f, 0.6f)
}

internal val GlyphPinchOut: Glyph = { c ->
    line(c, 0.4f, 0.4f, 0.1f, 0.1f); poly(c, 0.1f, 0.32f, 0.1f, 0.1f, 0.32f, 0.1f)
    line(c, 0.6f, 0.6f, 0.9f, 0.9f); poly(c, 0.9f, 0.68f, 0.9f, 0.9f, 0.68f, 0.9f)
}

internal val GlyphTwoUp: Glyph = { c ->
    line(c, 0.32f, 0.9f, 0.32f, 0.12f); headUp(c, 0.32f, 0.1f)
    line(c, 0.68f, 0.9f, 0.68f, 0.12f); headUp(c, 0.68f, 0.1f)
}

internal val GlyphTwoDown: Glyph = { c ->
    line(c, 0.32f, 0.1f, 0.32f, 0.88f); headDown(c, 0.32f, 0.9f)
    line(c, 0.68f, 0.1f, 0.68f, 0.88f); headDown(c, 0.68f, 0.9f)
}

/** A page with a plus beside an edge: add a home page. */
internal val GlyphNewPage: Glyph = { c ->
    box(c, 0.2f, 0.08f, 0.6f, 0.84f, 0.1f)
    line(c, 0.5f, 0.36f, 0.5f, 0.64f)
    line(c, 0.36f, 0.5f, 0.64f, 0.5f)
}

/** A padlock: private apps. */
internal val GlyphLock: Glyph = { c ->
    box(c, 0.2f, 0.44f, 0.6f, 0.46f, 0.1f)
    poly(c, 0.32f, 0.44f, 0.32f, 0.3f, 0.36f, 0.18f, 0.5f, 0.12f, 0.64f, 0.18f, 0.68f, 0.3f, 0.68f, 0.44f)
    dot(c, 0.5f, 0.66f)
}

/** A sun half behind a cloud: the weather. */
internal val GlyphWeather: Glyph = { c ->
    ring(c, 0.36f, 0.36f, 0.16f)
    line(c, 0.36f, 0.06f, 0.36f, 0.12f); line(c, 0.06f, 0.36f, 0.12f, 0.36f); line(c, 0.15f, 0.15f, 0.19f, 0.19f)
    box(c, 0.3f, 0.52f, 0.62f, 0.3f, 0.15f)
}

/** A map pin: a place. */
internal val GlyphPlace: Glyph = { c ->
    poly(c, 0.5f, 0.92f, 0.24f, 0.5f, 0.26f, 0.3f, 0.38f, 0.14f, 0.5f, 0.1f, 0.62f, 0.14f, 0.74f, 0.3f, 0.76f, 0.5f, 0.5f, 0.92f)
    ring(c, 0.5f, 0.38f, 0.1f)
}
