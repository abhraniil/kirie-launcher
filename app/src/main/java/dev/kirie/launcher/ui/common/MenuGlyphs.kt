package dev.kirie.launcher.ui.common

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

/** A small line icon for a long-press menu row, drawn in one colour. */
internal typealias MenuGlyph = DrawScope.(Color) -> Unit

private fun DrawScope.s() = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.l(c: Color, x1: Float, y1: Float, x2: Float, y2: Float) {
    val w = size.width
    drawLine(c, Offset(w * x1, w * y1), Offset(w * x2, w * y2), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.p(c: Color, vararg pts: Float) {
    val w = size.width
    val path = Path().apply {
        moveTo(w * pts[0], w * pts[1])
        var i = 2
        while (i < pts.size) { lineTo(w * pts[i], w * pts[i + 1]); i += 2 }
    }
    drawPath(path, c, style = s())
}

private fun DrawScope.r(c: Color, x: Float, y: Float, w: Float, h: Float, rad: Float = 0.1f) {
    val z = size.width
    drawRoundRect(c, Offset(z * x, z * y), Size(z * w, z * h), CornerRadius(z * rad), style = s())
}

private fun DrawScope.o(c: Color, x: Float, y: Float, rad: Float) =
    drawCircle(c, size.width * rad, Offset(size.width * x, size.width * y), style = s())

private val Info: MenuGlyph = { c -> o(c, 0.5f, 0.5f, 0.4f); l(c, 0.5f, 0.46f, 0.5f, 0.72f); drawCircle(c, size.width * 0.05f, Offset(size.width * 0.5f, size.width * 0.31f)) }
private val Pencil: MenuGlyph = { c -> p(c, 0.2f, 0.8f, 0.24f, 0.62f, 0.66f, 0.2f, 0.8f, 0.34f, 0.38f, 0.76f, 0.2f, 0.8f); l(c, 0.58f, 0.28f, 0.72f, 0.42f) }
private val Bin: MenuGlyph = { c -> l(c, 0.18f, 0.28f, 0.82f, 0.28f); p(c, 0.4f, 0.28f, 0.42f, 0.16f, 0.58f, 0.16f, 0.6f, 0.28f); p(c, 0.26f, 0.28f, 0.3f, 0.84f, 0.7f, 0.84f, 0.74f, 0.28f) }
private val Minus: MenuGlyph = { c -> o(c, 0.5f, 0.5f, 0.4f); l(c, 0.32f, 0.5f, 0.68f, 0.5f) }
private val Plus: MenuGlyph = { c -> r(c, 0.14f, 0.14f, 0.72f, 0.72f, 0.18f); l(c, 0.5f, 0.32f, 0.5f, 0.68f); l(c, 0.32f, 0.5f, 0.68f, 0.5f) }
private val Folder: MenuGlyph = { c -> p(c, 0.12f, 0.8f, 0.12f, 0.22f, 0.4f, 0.22f, 0.48f, 0.32f, 0.88f, 0.32f, 0.88f, 0.8f, 0.12f, 0.8f) }
private val Eye: MenuGlyph = { c ->
    val w = size.width
    val path = Path().apply {
        moveTo(w * 0.1f, w * 0.5f)
        quadraticTo(w * 0.5f, w * 0.1f, w * 0.9f, w * 0.5f)
        quadraticTo(w * 0.5f, w * 0.9f, w * 0.1f, w * 0.5f)
    }
    drawPath(path, c, style = s())
    o(c, 0.5f, 0.5f, 0.12f)
}
private val Pin: MenuGlyph = { c -> o(c, 0.5f, 0.34f, 0.2f); l(c, 0.5f, 0.54f, 0.5f, 0.88f) }
private val Open: MenuGlyph = { c -> p(c, 0.44f, 0.18f, 0.18f, 0.18f, 0.18f, 0.82f, 0.82f, 0.82f, 0.82f, 0.56f); l(c, 0.48f, 0.52f, 0.82f, 0.18f); p(c, 0.58f, 0.18f, 0.82f, 0.18f, 0.82f, 0.42f) }
private val Layers: MenuGlyph = { c -> p(c, 0.5f, 0.14f, 0.88f, 0.36f, 0.5f, 0.58f, 0.12f, 0.36f, 0.5f, 0.14f); p(c, 0.12f, 0.6f, 0.5f, 0.82f, 0.88f, 0.6f) }
private val Turn: MenuGlyph = { c -> p(c, 0.3f, 0.34f, 0.5f, 0.14f, 0.7f, 0.34f); l(c, 0.5f, 0.14f, 0.5f, 0.86f); p(c, 0.3f, 0.66f, 0.5f, 0.86f, 0.7f, 0.66f) }
private val Dot: MenuGlyph = { c -> drawCircle(c, size.width * 0.08f, Offset(size.width * 0.5f, size.width * 0.5f)) }

/**
 * Picks the icon for a menu row from its label. Menu actions are built in several places with
 * plain labels, so the look is decided here, in one place, rather than at every call site.
 */
internal fun menuGlyphFor(label: String): MenuGlyph {
    val l = label.lowercase()
    return when {
        l == "app info" -> Info
        l.startsWith("edit") || l.startsWith("rename") -> Pencil
        l.startsWith("uninstall") || l.startsWith("delete") -> Bin
        l.startsWith("remove") -> Minus
        l.startsWith("stack") || l.startsWith("add to stack") -> Layers
        l.startsWith("turn") || l.startsWith("stop turning") -> Turn
        l.startsWith("take out") -> Open
        l.startsWith("add to folder") -> Folder
        l.startsWith("add") -> Plus
        l.startsWith("hide") || l.startsWith("unhide") || l.startsWith("show") -> Eye
        l.startsWith("pin") || l.startsWith("unpin") -> Pin
        l.startsWith("open") -> Open
        else -> Dot
    }
}

/** Actions that can't be undone from Kirie: drawn in the accent colour as a gentle warning. */
internal fun isDestructive(label: String): Boolean {
    val l = label.lowercase()
    return l.startsWith("uninstall") || l.startsWith("delete")
}
