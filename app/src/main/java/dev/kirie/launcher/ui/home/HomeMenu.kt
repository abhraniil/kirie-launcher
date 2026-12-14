package dev.kirie.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One action of the edit mode's bottom bar. */
@Immutable
data class HomeMenuAction(val label: String, val glyph: DrawScope.(Color) -> Unit, val onClick: () -> Unit)

/** What the home screen can do in edit mode. [exit] takes the page to show, or -1 to stay. */
@Stable
class HomeEdit(
    val enter: () -> Unit,
    val exit: (page: Int) -> Unit,
    val addPage: () -> Unit,
    val setHomePage: (Int) -> Unit,
    val removePage: (Int) -> Unit,
)

/** How far pages shrink in edit mode, and how close the neighbours come. */
internal const val EDIT_SCALE = 0.8f
internal const val EDIT_PULL = 0.14f

private val Glow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 6f)

/** The edit mode's row of actions near the bottom: outline icons over the wallpaper. */
@Composable
fun EditBar(visible: Boolean, actions: List<HomeMenuAction>, motion: Float, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween((220 * motion).toInt())) + slideInVertically(tween((260 * motion).toInt())) { it / 3 },
        exit = fadeOut(tween((160 * motion).toInt())) + slideOutVertically(tween((200 * motion).toInt())) { it / 3 },
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 36.dp),
        ) {
            actions.forEach { action ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(role = Role.Button, onClick = action.onClick)
                        .padding(vertical = 10.dp),
                ) {
                    Canvas(Modifier.size(34.dp)) {
                        // A soft dark halo first, so the white outline reads on any wallpaper.
                        translate(top = 1.dp.toPx()) { action.glyph(this, Color.Black.copy(alpha = 0.35f)) }
                        action.glyph(this, Color.White)
                    }
                    Text(
                        action.label,
                        maxLines = 1,
                        style = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Color.White, shadow = Glow),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

/**
 * Edit mode's frame round one page: a thin outline, a house at the top that marks (and
 * sets) the home page, and a remove button on an empty page. Tapping the page leaves edit mode on it.
 */
@Composable
internal fun BoxScope.EditPageFrame(
    page: Int,
    isHome: Boolean,
    removable: Boolean,
    edit: HomeEdit,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .matchParentSize()
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.14f))
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Show this page") { edit.exit(page) },
    )
    RoundButton(
        description = if (isHome) "Home page" else "Make this the home page",
        modifier = Modifier.align(Alignment.TopCenter).offset(y = (-22).dp),
        filled = isHome,
        onClick = { edit.setHomePage(page) },
    ) { c -> drawHouse(c, filled = isHome) }
    if (removable) {
        RoundButton(
            description = "Remove page",
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-22).dp),
            filled = false,
            onClick = { edit.removePage(page) },
        ) { c -> drawCross(c) }
    }
}

/** The "+" card after the last page: tap to add an empty page. */
@Composable
internal fun PlusPage(onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(96.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.94f))
                .clickable(role = Role.Button, onClickLabel = "Add a page", onClick = onAdd)
                .semantics { contentDescription = "Add a page" },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(36.dp)) {
                val s = 3.dp.toPx()
                val ink = Color(0xFF3A3A3A)
                drawLine(ink, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), s, StrokeCap.Round)
                drawLine(ink, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), s, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun RoundButton(
    description: String,
    modifier: Modifier,
    filled: Boolean,
    onClick: () -> Unit,
    glyph: DrawScope.(Color) -> Unit,
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.Black.copy(alpha = 0.35f))
            .border(1.5.dp, Color.White, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) { glyph(if (filled) Color(0xFF2A2A2A) else Color.White) }
    }
}

private fun DrawScope.drawHouse(c: Color, filled: Boolean) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.5f, h * 0.08f)
        lineTo(w * 0.92f, h * 0.46f)
        lineTo(w * 0.8f, h * 0.46f)
        lineTo(w * 0.8f, h * 0.92f)
        lineTo(w * 0.2f, h * 0.92f)
        lineTo(w * 0.2f, h * 0.46f)
        lineTo(w * 0.08f, h * 0.46f)
        close()
    }
    if (filled) drawPath(path, c, style = Fill)
    else drawPath(path, c, style = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round))
}

private fun DrawScope.drawCross(c: Color) {
    val s = 2.dp.toPx()
    drawLine(c, Offset(size.width * 0.2f, size.height * 0.2f), Offset(size.width * 0.8f, size.height * 0.8f), s, StrokeCap.Round)
    drawLine(c, Offset(size.width * 0.8f, size.height * 0.2f), Offset(size.width * 0.2f, size.height * 0.8f), s, StrokeCap.Round)
}
