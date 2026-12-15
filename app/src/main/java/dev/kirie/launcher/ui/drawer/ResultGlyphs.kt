package dev.kirie.launcher.ui.drawer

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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Line icons for search results, drawn in one colour so they match Kirie's settings glyphs
 * instead of mixing font symbols (⚙ ☏ ✉) that every phone renders differently.
 */
internal typealias ResultGlyph = DrawScope.(Color) -> Unit

private fun DrawScope.stroke() = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.path(c: Color, vararg pts: Float, close: Boolean = false) {
    val w = size.width
    val p = Path().apply {
        moveTo(w * pts[0], w * pts[1])
        var i = 2
        while (i < pts.size) { lineTo(w * pts[i], w * pts[i + 1]); i += 2 }
        if (close) close()
    }
    drawPath(p, c, style = stroke())
}

private fun DrawScope.ring(c: Color, x: Float, y: Float, r: Float) =
    drawCircle(c, size.width * r, Offset(size.width * x, size.width * y), style = stroke())

private fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float) {
    val w = size.width
    drawLine(c, Offset(w * x1, w * y1), Offset(w * x2, w * y2), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
}

/** A magnifying glass. */
internal val GlyphSearch: ResultGlyph = { c ->
    ring(c, 0.42f, 0.42f, 0.26f)
    line(c, 0.61f, 0.61f, 0.86f, 0.86f)
}

/** A cog: a ring with eight short teeth. */
internal val GlyphCog: ResultGlyph = { c ->
    ring(c, 0.5f, 0.5f, 0.14f)
    ring(c, 0.5f, 0.5f, 0.28f)
    for (i in 0 until 8) {
        val a = Math.PI / 4 * i
        line(c, 0.5f + 0.28f * cos(a).toFloat(), 0.5f + 0.28f * sin(a).toFloat(), 0.5f + 0.4f * cos(a).toFloat(), 0.5f + 0.4f * sin(a).toFloat())
    }
}

/** A phone handset, tilted. */
internal val GlyphPhone: ResultGlyph = { c ->
    path(c, 0.2f, 0.3f, 0.32f, 0.16f, 0.44f, 0.3f, 0.36f, 0.42f, 0.58f, 0.64f, 0.7f, 0.56f, 0.84f, 0.68f, 0.7f, 0.8f, 0.2f, 0.3f)
}

/** A speech bubble. */
internal val GlyphMessage: ResultGlyph = { c ->
    val s = size.width
    drawRoundRect(c, Offset(s * 0.14f, s * 0.2f), Size(s * 0.72f, s * 0.48f), CornerRadius(s * 0.14f), style = stroke())
    path(c, 0.32f, 0.68f, 0.28f, 0.84f, 0.46f, 0.68f)
}

/** An envelope. */
internal val GlyphMail: ResultGlyph = { c ->
    val s = size.width
    drawRoundRect(c, Offset(s * 0.14f, s * 0.24f), Size(s * 0.72f, s * 0.52f), CornerRadius(s * 0.08f), style = stroke())
    path(c, 0.16f, 0.28f, 0.5f, 0.54f, 0.84f, 0.28f)
}

/** An arrow leaving a box: open a link or an app's shortcut. */
internal val GlyphOpen: ResultGlyph = { c ->
    path(c, 0.46f, 0.2f, 0.2f, 0.2f, 0.2f, 0.8f, 0.8f, 0.8f, 0.8f, 0.54f)
    line(c, 0.5f, 0.5f, 0.82f, 0.18f)
    path(c, 0.58f, 0.18f, 0.82f, 0.18f, 0.82f, 0.42f)
}

/** A stopwatch. */
internal val GlyphTimer: ResultGlyph = { c ->
    ring(c, 0.5f, 0.56f, 0.3f)
    line(c, 0.5f, 0.56f, 0.5f, 0.38f)
    line(c, 0.42f, 0.14f, 0.58f, 0.14f)
    line(c, 0.5f, 0.14f, 0.5f, 0.26f)
}

/** An alarm clock. */
internal val GlyphAlarm: ResultGlyph = { c ->
    ring(c, 0.5f, 0.54f, 0.3f)
    path(c, 0.5f, 0.38f, 0.5f, 0.54f, 0.62f, 0.62f)
    line(c, 0.16f, 0.26f, 0.28f, 0.14f)
    line(c, 0.84f, 0.26f, 0.72f, 0.14f)
}

/**
 * A soft colour for a contact's initial, picked from the name so the same person always gets
 * the same one (as in Google Contacts). Muted paper tones that sit well with the washi palette.
 */
internal fun monogramColor(name: String, dark: Boolean): Color {
    val light = listOf(0xFFF2D7CF, 0xFFD9E4F2, 0xFFDCE8D2, 0xFFF1DCE5, 0xFFF0E3C8, 0xFFE2DCF0)
    val deep = listOf(0xFF5A3A33, 0xFF33435A, 0xFF3C4A33, 0xFF553A47, 0xFF54472E, 0xFF443D57)
    val i = Math.floorMod(name.lowercase().hashCode(), light.size)
    return Color(if (dark) deep[i] else light[i])
}

/** A calendar page: a calendar event. */
internal val GlyphCalendar: ResultGlyph = { c ->
    val s = size.width
    drawRoundRect(c, Offset(s * 0.16f, s * 0.2f), Size(s * 0.68f, s * 0.64f), CornerRadius(s * 0.1f), style = stroke())
    line(c, 0.16f, 0.4f, 0.84f, 0.4f)
    line(c, 0.36f, 0.12f, 0.36f, 0.26f)
    line(c, 0.64f, 0.12f, 0.64f, 0.26f)
}

/** An open book: a Wikipedia article. */
internal val GlyphWiki: ResultGlyph = { c ->
    path(c, 0.5f, 0.3f, 0.32f, 0.22f, 0.12f, 0.24f, 0.12f, 0.78f, 0.32f, 0.76f, 0.5f, 0.84f, 0.68f, 0.76f, 0.88f, 0.78f, 0.88f, 0.24f, 0.68f, 0.22f, 0.5f, 0.3f)
    line(c, 0.5f, 0.3f, 0.5f, 0.84f)
}

/** A map pin: a place or directions. */
internal val GlyphPin: ResultGlyph = { c ->
    path(c, 0.5f, 0.9f, 0.26f, 0.52f, 0.24f, 0.34f, 0.34f, 0.18f, 0.5f, 0.12f, 0.66f, 0.18f, 0.76f, 0.34f, 0.74f, 0.52f, 0.5f, 0.9f)
    ring(c, 0.5f, 0.38f, 0.1f)
}

/** A shopping bag: find an app in the store. */
internal val GlyphBag: ResultGlyph = { c ->
    val s = size.width
    drawRoundRect(c, Offset(s * 0.18f, s * 0.34f), Size(s * 0.64f, s * 0.52f), CornerRadius(s * 0.08f), style = stroke())
    path(c, 0.36f, 0.42f, 0.36f, 0.26f, 0.42f, 0.16f, 0.5f, 0.14f, 0.58f, 0.16f, 0.64f, 0.26f, 0.64f, 0.42f)
}
