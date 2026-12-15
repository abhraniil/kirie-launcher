package dev.kirie.launcher.ui.home

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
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

/** One action of the edit mode's bottom bar: a Material icon on a colourful circle. */
@Immutable
data class HomeMenuAction(val label: String, val icon: ImageVector, val colors: List<Color>, val onClick: () -> Unit)

/** Colour pairs (top-left → bottom-right) for the edit bar's circles. */
object EditColors {
    val Wallpaper = listOf(Color(0xFFFF8A80), Color(0xFFE040FB))
    val Look = listOf(Color(0xFFFFD54F), Color(0xFFFF6E40))
    val Widgets = listOf(Color(0xFF40C4FF), Color(0xFF536DFE))
    val Settings = listOf(Color(0xFF69F0AE), Color(0xFF00BFA5))
    val Add = listOf(Color(0xFF82B1FF), Color(0xFF7C4DFF))
}

/** What the home screen can do in edit mode. [exit] takes the page to show, or -1 to stay. */
@Stable
class HomeEdit(
    val enter: () -> Unit,
    val exit: (page: Int) -> Unit,
    val addPage: () -> Unit,
    val setHomePage: (Int) -> Unit,
    val removePage: (Int) -> Unit,
    /** Swaps a page with its neighbour (from, to) and follows it there. */
    val movePage: (Int, Int) -> Unit = { _, _ -> },
)

/** How far pages shrink in edit mode, and how close the neighbours come. */
internal const val EDIT_SCALE = 0.78f
internal const val EDIT_PULL = 0.2f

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
            actions.forEachIndexed { i, action ->
                val press = remember { MutableInteractionSource() }
                val pressed by press.collectIsPressedAsState()
                val squeeze = androidx.compose.animation.core.animateFloatAsState(
                    if (pressed) 0.86f else 1f,
                    if (pressed) tween(100) else androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f),
                    label = "editPress",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        // The buttons pop in one after another, left to right, instead of as a block.
                        .animateEnterExit(
                            enter = fadeIn(tween((180 * motion).toInt(), delayMillis = (40 * i * motion).toInt())) +
                                androidx.compose.animation.scaleIn(
                                    androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 400f),
                                    initialScale = 0.6f,
                                ),
                            exit = fadeOut(tween((120 * motion).toInt())),
                        )
                        .width(84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = action.onClick)
                        .padding(vertical = 10.dp),
                ) {
                    Box(
                        Modifier
                            .graphicsLayer { scaleX = squeeze.value; scaleY = squeeze.value }
                            .size(54.dp)
                            .shadow(8.dp, CircleShape)
                            .background(Brush.linearGradient(action.colors), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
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
 * sets) the home page, a remove button on an empty page, and arrows on the sides that move
 * the page one place earlier or later. Tapping the page leaves edit mode on it.
 */
@Composable
internal fun BoxScope.EditPageFrame(
    page: Int,
    isHome: Boolean,
    removable: Boolean,
    edit: HomeEdit,
    canMoveEarlier: Boolean = false,
    canMoveLater: Boolean = false,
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
        icon = if (isHome) Icons.Rounded.Home else Icons.Outlined.Home,
        colors = if (isHome) EditColors.Widgets else null,
        onClick = { edit.setHomePage(page) },
    )
    if (removable) {
        RoundButton(
            description = "Remove page",
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-22).dp),
            icon = Icons.Rounded.Close,
            colors = listOf(Color(0xFFFF8A80), Color(0xFFFF5252)),
            onClick = { edit.removePage(page) },
        )
    }
    // In right-to-left layouts the pager runs the other way, so "earlier" sits on the right.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (canMoveEarlier) {
        RoundButton(
            description = "Move page earlier",
            modifier = Modifier.align(Alignment.CenterStart).offset(x = (-22).dp),
            icon = if (rtl) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
            colors = null,
            onClick = { edit.movePage(page, page - 1) },
        )
    }
    if (canMoveLater) {
        RoundButton(
            description = "Move page later",
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 22.dp),
            icon = if (rtl) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            colors = null,
            onClick = { edit.movePage(page, page + 1) },
        )
    }
}

/** The "+" card after the last page: tap to add an empty page. */
@Composable
internal fun PlusPage(onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(96.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.linearGradient(EditColors.Add))
                .clickable(role = Role.Button, onClickLabel = "Add a page", onClick = onAdd)
                .semantics { contentDescription = "Add a page" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
        }
    }
}

@Composable
private fun RoundButton(
    description: String,
    modifier: Modifier,
    icon: ImageVector,
    colors: List<Color>?,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(44.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .then(if (colors != null) Modifier.background(Brush.linearGradient(colors)) else Modifier.background(Color.Black.copy(alpha = 0.4f)))
            .border(1.dp, Color.White.copy(alpha = if (colors != null) 0.0f else 0.8f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}
