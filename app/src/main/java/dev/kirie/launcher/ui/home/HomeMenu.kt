package dev.kirie.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.homeLabelSize
import dev.kirie.launcher.ui.common.pressScaleOf
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** One action of the edit mode's bottom bar. */
@Immutable
data class HomeMenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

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
    /** Lines up a page's icons, or puts them back where they were. */
    val tidyPage: (Int) -> Unit = {},
)

/** Lining up a page's icons, and taking that back. */
internal enum class TidyStep { LINE_UP, UNDO }

/** How far pages shrink in edit mode, and how close the neighbours come. */
internal const val EDIT_SCALE = 0.78f
internal const val EDIT_PULL = 0.2f

/** A page or the "+" card in edit mode: a mid grey, so it shows on a light wallpaper and a dark one. */
internal val PageTone = Color.Gray.copy(alpha = 0.26f)
internal val PageShape = RoundedCornerShape(36.dp)

/** Edit mode's floating bar near the bottom: Wallpaper, Themes, Widgets, Settings. */
@Composable
fun EditBar(visible: Boolean, actions: List<HomeMenuAction>, motion: Float, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween((180 * motion).toInt())) + slideInVertically(KirieMotion.spatial()) { it / 2 },
        exit = fadeOut(tween((160 * motion).toInt())) + slideOutVertically(tween((200 * motion).toInt())) { it / 3 },
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .shadow(10.dp, KirieShapes.Sheet)
                .background(colors.sheet, KirieShapes.Sheet)
                .padding(8.dp),
        ) {
            actions.forEachIndexed { i, action ->
                val press = remember { MutableInteractionSource() }
                val squeeze = pressScaleOf(press)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        // The buttons pop in one after another, left to right, instead of as a block.
                        .animateEnterExit(
                            enter = fadeIn(tween((160 * motion).toInt(), delayMillis = (35 * i * motion).toInt())) +
                                scaleIn(KirieMotion.spatial(), initialScale = 0.7f),
                            exit = fadeOut(tween((120 * motion).toInt())),
                        )
                        .clip(KirieShapes.Card)
                        .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = action.onClick)
                        .padding(vertical = 8.dp),
                ) {
                    Box(
                        Modifier
                            .graphicsLayer { scaleX = squeeze.value; scaleY = squeeze.value }
                            .size(48.dp)
                            .background(colors.accentSoft, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(action.icon, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        action.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = homeLabelSize(13.sp), color = colors.ink),
                    )
                }
            }
        }
    }
}

/**
 * Edit mode's card round one page: a soft tint, a house at the top that marks (and sets) the
 * home page, a remove button on an empty page, and arrows on the sides that move the page one
 * place earlier or later. A button under a page with gaps lines up its icons. Tapping the page leaves edit mode on it.
 */
@Composable
internal fun BoxScope.EditPageFrame(
    page: Int,
    isHome: Boolean,
    removable: Boolean,
    edit: HomeEdit,
    canMoveEarlier: Boolean = false,
    canMoveLater: Boolean = false,
    /** What the button under the page does to its icons; null leaves it out. */
    tidy: TidyStep? = null,
) {
    Box(
        Modifier
            .matchParentSize()
            .clip(PageShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Show this page") { edit.exit(page) },
    )
    if (isHome) {
        HomeMarker(Modifier.align(Alignment.TopCenter).offset(y = (-24).dp))
    } else {
        PageButton(
            description = "Make this the home page",
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-32).dp),
            icon = Icons.Outlined.Home,
            onClick = { edit.setHomePage(page) },
        )
    }
    if (removable) {
        PageButton(
            description = "Remove page",
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-32).dp),
            icon = Icons.Rounded.Close,
            onClick = { edit.removePage(page) },
        )
    }
    if (tidy != null) {
        PageButton(
            description = if (tidy == TidyStep.UNDO) "Put the icons back" else "Line up the icons",
            // Below the page, clear of the names in its last row.
            modifier = Modifier.align(Alignment.BottomCenter).offset(y = 44.dp),
            icon = if (tidy == TidyStep.UNDO) Icons.AutoMirrored.Rounded.Undo else Icons.Rounded.GridView,
            onClick = { edit.tidyPage(page) },
        )
    }
    // In right-to-left layouts the pager runs the other way, so "earlier" sits on the right.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    if (canMoveEarlier) {
        PageButton(
            description = "Move page earlier",
            modifier = Modifier.align(Alignment.CenterStart).offset(x = (-30).dp),
            icon = if (rtl) Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
            onClick = { edit.movePage(page, page - 1) },
        )
    }
    if (canMoveLater) {
        PageButton(
            description = "Move page later",
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 30.dp),
            icon = if (rtl) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            onClick = { edit.movePage(page, page + 1) },
        )
    }
}

/** The pill on top of the page that Home goes back to. */
@Composable
private fun HomeMarker(modifier: Modifier) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .height(48.dp)
            .shadow(6.dp, CircleShape)
            .background(colors.accent, CircleShape)
            .padding(start = 16.dp, end = 20.dp),
    ) {
        Icon(Icons.Rounded.Home, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(24.dp))
        Text("Home page", maxLines = 1, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.onAccent))
    }
}

/** The "+" card after the last page: tap to add an empty page. */
@Composable
internal fun PlusPage(onAdd: () -> Unit) {
    val colors = KirieTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp)
            .clip(PageShape)
            .background(PageTone)
            .clickable(role = Role.Button, onClick = onAdd),
    ) {
        Box(Modifier.size(88.dp).background(colors.sheet, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent, modifier = Modifier.size(40.dp))
        }
        Text(
            "Add a page",
            style = TextStyle(
                fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = Color.White,
                shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 10f),
            ),
        )
    }
}

/** A round button on a page's edge. Pages are drawn at [EDIT_SCALE], so its touch area is 64dp here. */
@Composable
private fun PageButton(description: String, modifier: Modifier, icon: ImageVector, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        modifier
            .size(64.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(8.dp)
            .shadow(6.dp, CircleShape)
            .background(colors.sheet, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(26.dp))
    }
}
