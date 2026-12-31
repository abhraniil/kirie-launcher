package dev.kirie.launcher.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.flow.first
import kotlin.math.abs

/** How a topic opens and closes, and how the list and the phone move with it. */
internal fun <T> unfolding() = spring<T>(dampingRatio = 1f, stiffness = 420f)

/** What stays in view over a topic that was brought to the top of the list, clear of the fade there. */
private val PEEK = 14.dp

/** How tall the parts of a list are, in pixels, whatever is opening or closing at the moment. */
private class ListHeights {
    /** Each topic's row, with the heading over it. */
    val rows = mutableStateMapOf<String, Int>()

    /** The room and heading over each card, by the id of its first topic. */
    val gaps = mutableStateMapOf<String, Int>()

    /** What is in each topic that has been open, at its full height. */
    val bodies = mutableStateMapOf<String, Int>()
}

/**
 * A tab's topics, one text row each with its value at the end. A tap opens a topic right under its
 * row and closes the one that was open. [scroll] is the list's own: an opened topic that isn't all in
 * view is brought there.
 */
@Composable
internal fun TopicList(
    topics: List<SettingsTopic>,
    open: String?,
    /** The topic to bring into view at once, as the list comes up. */
    wanted: String?,
    onWantedShown: () -> Unit,
    scroll: ScrollState,
    /** How much of the list is in view once everything has come to rest, in pixels. */
    room: () -> Int,
    /** Whether the keyboard is gone and the phone over the list has its full height. */
    resting: () -> Boolean,
    /** Gets how tall the list is, in pixels, with the open topic at its full height. */
    onHeight: (Int) -> Unit,
    onTap: (SettingsTopic) -> Unit,
    onOpen: (String) -> Unit,
) {
    val heights = remember { ListHeights() }
    val seen = remember { arrayOf(if (wanted == open) null else open) }
    val roomNow by rememberUpdatedState(room)
    val restingNow by rememberUpdatedState(resting)
    val reportHeight by rememberUpdatedState(onHeight)
    val peek = with(LocalDensity.current) { PEEK.roundToPx() }

    LaunchedEffect(open, topics.size) {
        snapshotFlow {
            val body = if (open == null) 0 else heights.bodies[open]
            if (body == null || topics.any { it.id !in heights.rows }) null else topics.sumOf { heights.over(it.id) + heights.rows.getValue(it.id) } + body
        }.collect { if (it != null) reportHeight(it) }
    }
    LaunchedEffect(open) {
        if (open == seen[0]) return@LaunchedEffect
        val atOnce = open == wanted
        seen[0] = open
        if (open == null) return@LaunchedEffect
        snapshotFlow { heights.bodies[open] != null && topics.all { it.id in heights.rows } }.first { it }
        // The phone over the list learns the new height, and from it how much room it leaves.
        repeat(2) { withFrameNanos { } }
        val before = topics.takeWhile { it.id != open }.sumOf { heights.over(it.id) + heights.rows.getValue(it.id) }
        val top = before + heights.over(open)
        val bottom = top + heights.rows.getValue(open) + heights.bodies.getValue(open)
        val from = scroll.value
        val to = when {
            top - peek < from -> top - peek
            bottom > from + roomNow() -> minOf(top - peek, bottom - roomNow())
            else -> from
        }.coerceAtLeast(0)
        if (atOnce) onWantedShown()
        scroll.scroll {
            // The list is still growing, so each step goes to a place and not by a distance.
            if (!atOnce) Animatable(from.toFloat()).animateTo(to.toFloat(), unfolding()) { scrollBy(value - scroll.value) }
            // A closing keyboard makes room that pushes the list back, until the phone takes that room. So
            // the place is held until both have come to rest.
            var frames = 0
            while ((abs(scroll.value - to) > 1 || !restingNow()) && frames++ < 150) {
                scrollBy((to - scroll.value).toFloat())
                withFrameNanos { }
            }
        }
    }

    Column {
        cards(topics).forEachIndexed { c, card ->
            key(card.first().id) {
                val group = card.first().group
                if (c > 0 || group != null) {
                    Box(Modifier.onSizeChanged { heights.gaps[card.first().id] = it.height }) {
                        if (group != null) GroupLabel(group) else Spacer(Modifier.height(if (shortScreen()) 6.dp else CARD_GAP))
                    }
                }
                Column(
                    Modifier
                        .shadow(6.dp, CARD, ambientColor = CARD_SHADE, spotColor = CARD_SHADE)
                        .background(KirieTheme.colors.card, CARD)
                        .clip(CARD)
                        .padding(horizontal = 16.dp),
                ) {
                    card.forEachIndexed { i, topic ->
                        key(topic.id) {
                            val isOpen = topic.id == open
                            // The hairline is drawn over the row, so it costs no height.
                            val line = if (i > 0) KirieTheme.colors.line else Color.Transparent
                            Column(
                                Modifier.onSizeChanged { heights.rows[topic.id] = it.height }.drawWithContent {
                                    drawContent()
                                    drawRect(line, Offset(4.dp.toPx(), 0f), Size(size.width - 8.dp.toPx(), 1.dp.toPx()))
                                },
                            ) {
                                if (topic.plain) topic.content(onOpen) else TopicRow(topic, isOpen) { onTap(topic) }
                            }
                            if (!topic.plain && topic.onTap == null) {
                                AnimatedVisibility(
                                    isOpen,
                                    enter = expandVertically(unfolding<IntSize>(), Alignment.Top) + fadeIn(KirieMotion.effects()),
                                    exit = shrinkVertically(unfolding<IntSize>(), Alignment.Top) + fadeOut(KirieMotion.effects()),
                                ) {
                                    Column(Modifier.onSizeChanged { heights.bodies[topic.id] = it.height }.padding(bottom = 12.dp)) { topic.content(onOpen) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The topics in the cards they are drawn on: a new card begins at a heading and where a topic asks for one. */
private fun cards(topics: List<SettingsTopic>): List<List<SettingsTopic>> {
    val cards = mutableListOf<MutableList<SettingsTopic>>()
    topics.forEach { if (cards.isEmpty() || it.group != null || it.newCard) cards += mutableListOf(it) else cards.last() += it }
    return cards
}

private val CARD = RoundedCornerShape(28.dp)
private val CARD_GAP = 14.dp
private val CARD_SHADE = Color(0x593C3C82)

/** A topic's name, how it stands now, and an arrow that turns when it opens. */
@Composable
private fun TopicRow(topic: SettingsTopic, isOpen: Boolean, onTap: () -> Unit) {
    val colors = KirieTheme.colors
    val opens = topic.onTap == null
    // The arrow points on to what a tap brings, and down once that is showing.
    val on = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 90f else -90f
    val turn = animateFloatAsState(if (isOpen) 0f else on, KirieMotion.effects(), label = "arrow")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(KirieShapes.Inner)
            .clickable(role = Role.Button, onClickLabel = if (!opens) null else if (isOpen) "Close" else "Open", onClick = onTap)
            .semantics { if (opens) stateDescription = if (isOpen) "Open" else "Closed" }
            .fillMaxWidth()
            .heightIn(min = topicRowHeight())
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        val title = titleStyle().copy(fontWeight = if (isOpen) FontWeight.Bold else FontWeight.Medium)
        if (largeText()) {
            // Side by side they would break each other's words.
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(topic.title, style = title)
                RowValue(topic.value())
            }
        } else {
            Text(topic.title, style = title, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            RowValue(topic.value())
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = if (isOpen) colors.accent else colors.muted,
            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = if (opens) turn.value else on },
        )
    }
}

/** How tall the room over a card is, in pixels; nothing over a topic that doesn't start one. */
private fun ListHeights.over(id: String) = gaps[id] ?: 0
