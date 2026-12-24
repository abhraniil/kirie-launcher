package dev.kirie.launcher.ui.common

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class IconMenuAction(val label: String, val onClick: () -> Unit)

/**
 * An app icon with an optional label.
 *
 * - Tap opens the app.
 * - Long-press shows [menuActions]; keep the finger down and move to drag the icon instead.
 */
@Composable
fun AppIcon(
    app: AppInfo,
    iconSize: Dp,
    showLabel: Boolean,
    onWallpaper: Boolean,
    drag: DragController,
    dragSource: DragSource,
    onOpen: (Rect) -> Unit,
    menuActions: List<IconMenuAction>,
    modifier: Modifier = Modifier,
    labelSize: TextUnit = 12.sp,
    /** One row with the label beside the icon (the drawer's list style). */
    inRow: Boolean = false,
    /** False while the home layout is locked: long-press only opens the menu. */
    draggable: Boolean = true,
    onDragStarted: () -> Unit = {},
    /** Newly installed and not opened yet: a small accent dot goes before the name. */
    isNew: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    var menuOpen by remember { mutableStateOf(false) }
    // Opened at least once: the menu (and its shortcut lookup) is only composed from then on.
    var menuUsed by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()

    val currentApp by rememberUpdatedState(app)
    val currentSource by rememberUpdatedState(dragSource)
    val currentOnDragStarted by rememberUpdatedState(onDragStarted)
    val currentDraggable by rememberUpdatedState(draggable)

    val beingDragged = dragSource != DragSource.Drawer && drag.payload.let { it != null && it.source == dragSource && it.appKey == app.key }
    val style = LocalIconStyle.current
    val labelColor = if (onWallpaper) style.labelColor else MaterialTheme.colorScheme.onSurface
    val notifications = if (style.dots == DotStyle.OFF) null else style.notifications[NotificationStore.keyForApp(app.key)]

    // Read only inside graphicsLayer, so the press animation redraws without recomposing.
    // Pressing an icon squeezes it a little (as on Pixel and iOS) instead of flashing a grey
    // box behind it; it springs back on release or when the press turns into a drag.
    val press = remember { MutableInteractionSource() }
    val pressScale = pressScaleOf(press, active = !beingDragged)
    Box(modifier, contentAlignment = Alignment.Center) {
        val gestures = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // Order matters: the drag detector below must see the finger-up first so
            // that releasing a long-press does not also count as a tap.
            .clickable(interactionSource = press, indication = null) { onOpen(bounds.current()) }
            .liveBounds(bounds)
            .pointerInput(Unit) {
                var pressAt = Offset.Zero
                var travelled = Offset.Zero
                var dragging = false
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        pressAt = bounds.current().topLeft + offset
                        travelled = Offset.Zero
                        dragging = false
                        menuUsed = true
                        menuOpen = true
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        travelled += amount
                        if (currentDraggable && !dragging && travelled.getDistance() > touchSlop) {
                            dragging = true
                            menuOpen = false
                            drag.start(DragPayload(currentSource, currentApp.key, currentApp.icon), pressAt + travelled)
                            currentOnDragStarted()
                        } else if (dragging) {
                            drag.moveTo(pressAt + travelled)
                        }
                    },
                    onDragEnd = { if (dragging) drag.end() },
                    onDragCancel = { if (dragging) drag.cancel() },
                )
            }
            .alpha(if (beingDragged) 0.3f else 1f)
            .semantics { contentDescription = app.label }
        val accent = KirieTheme.colors.accent
        val labelText = remember(app.label, isNew, accent, labelSize) {
            buildAnnotatedString {
                if (isNew) withStyle(SpanStyle(color = accent, fontSize = labelSize * 0.75f)) { append("●\u2009") }
                append(app.label)
            }
        }
        val labelStyle = TextStyle(
            fontSize = labelSize,
            fontFamily = style.labelFont,
            shadow = if (onWallpaper && style.labelShadow) Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 4f) else null,
        )
        if (inRow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = gestures.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                BadgedIcon(app, iconSize, notifications?.count ?: 0, style.dots, Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value })
                Spacer(Modifier.width(16.dp))
                Text(
                    text = labelText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = labelColor,
                    style = labelStyle.copy(fontSize = labelSize * 1.25f),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = gestures.padding(vertical = 4.dp),
            ) {
                BadgedIcon(app, iconSize, notifications?.count ?: 0, style.dots, Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value })
                if (showLabel) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = labelText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = labelColor,
                        style = labelStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                    )
                }
            }
        }

        if (menuUsed) AppMenu(app, menuOpen, menuActions, onDismiss = { menuOpen = false })
    }
}

/** The icon with its notification dot (or count) on the top-right corner. */
@Composable
private fun BadgedIcon(app: AppInfo, iconSize: Dp, count: Int, style: DotStyle, modifier: Modifier = Modifier) {
    Box(modifier) {
        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(iconSize))
        if (count > 0 && style != DotStyle.OFF) NotificationDot(count, style, iconSize, Modifier.align(Alignment.TopEnd))
    }
}

/** A vermilion seal-like dot, edged in paper so it reads on any icon. */
@Composable
fun NotificationDot(count: Int, style: DotStyle, iconSize: Dp, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    // A new notification on a dot gives it a short bump, so the change is noticed. Dots that
    // simply come into view (scrolling the drawer, switching pages) don't animate.
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var lastCount by remember { mutableStateOf(count) }
    LaunchedEffect(count) {
        if (count > lastCount) {
            pop.animateTo(1.25f, androidx.compose.animation.core.tween(90))
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        lastCount = count
    }
    @Suppress("NAME_SHADOWING")
    val modifier = modifier.graphicsLayer {
        scaleX = pop.value
        scaleY = pop.value
    }
    if (style == DotStyle.COUNT) {
        val h = (iconSize * 0.34f).coerceAtLeast(16.dp)
        Box(
            modifier
                .offset(x = h * 0.25f, y = -h * 0.2f)
                .height(h)
                .widthIn(min = h)
                .background(colors.accent, RoundedCornerShape(h / 2))
                .border(1.5.dp, Color(0xFFF7F3EC), RoundedCornerShape(h / 2))
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (count > 99) "99+" else "$count",
                style = TextStyle(fontSize = (h.value * 0.55f).sp, lineHeight = (h.value * 0.6f).sp, color = Color(0xFFF7F3EC), fontWeight = FontWeight.Medium),
            )
        }
    } else {
        val d = (iconSize * 0.24f).coerceAtLeast(10.dp)
        Box(
            modifier
                .offset(x = d * 0.15f, y = -d * 0.15f)
                .size(d)
                .background(colors.accent, CircleShape)
                .border(1.5.dp, Color(0xFFF7F3EC), CircleShape),
        )
    }
}

/**
 * An app's long-press menu: its name, the newest notification, its shortcuts (tap to open,
 * pin glyph to put on the home screen), then [actions].
 */
@Composable
fun AppMenu(app: AppInfo, open: Boolean, actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    val extras = LocalAppMenuExtras.current
    val colors = KirieTheme.colors
    val shortcuts by produceState(emptyList<AppShortcut>(), open, app.key) {
        value = if (open && extras != null) withContext(Dispatchers.IO) { extras.shortcutsFor(app) } else emptyList()
    }
    KirieDropdown(open, onDismiss) {
        // Header: the app's icon and name, so it's clear which app the menu belongs to.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Image(app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = app.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = dev.kirie.launcher.ui.theme.Mincho, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.ink),
            )
        }
        val note = if (open) extras?.notificationFor(app) else null
        if (note != null && (note.title != null || note.text != null)) {
            Row(
                Modifier
                    .padding(horizontal = 10.dp)
                    .padding(bottom = 6.dp)
                    .fillMaxWidth()
                    .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.well),
            ) {
                // An accent bar down the left edge, like an unread marker.
                Box(
                    Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(colors.accent),
                )
                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    note.title?.let {
                        Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, color = colors.ink)
                    }
                    note.text?.let {
                        Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    if (note.count > 1) {
                        Text("${note.count} notifications", style = MaterialTheme.typography.labelSmall, color = colors.accent, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        if (shortcuts.isNotEmpty()) MenuDivider(colors.lineSoft)
        shortcuts.forEach { shortcut ->
            DropdownMenuItem(
                text = { Text(shortcut.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.ink) },
                enabled = shortcut.enabled,
                leadingIcon = {
                    val icon = shortcut.icon
                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                    else Canvas(Modifier.size(18.dp)) { menuGlyphFor("open")(colors.muted) }
                },
                trailingIcon = extras?.pinShortcut?.let { pin ->
                    {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.well)
                                .clickable(onClickLabel = "Add ${shortcut.label} to home") {
                                    onDismiss()
                                    pin(shortcut)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.size(14.dp)) { drawPin(colors.muted) }
                        }
                    }
                },
                contentPadding = PaddingValues(horizontal = 16.dp),
                onClick = {
                    onDismiss()
                    extras?.openShortcut(shortcut)
                },
            )
        }
        if (actions.isNotEmpty()) MenuDivider(colors.lineSoft)
        MenuActionRows(actions, onDismiss)
    }
}

/**
 * Kirie's long-press menu card: rounded paper with a hairline edge and a soft shadow.
 * With [modal] off, a touch outside closes the menu and still reaches what is under it.
 */
@Composable
internal fun KirieDropdown(open: Boolean, onDismiss: () -> Unit, modal: Boolean = true, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val colors = KirieTheme.colors
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = modal),
        shape = RoundedCornerShape(22.dp),
        containerColor = colors.sheet,
        shadowElevation = 10.dp,
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.lineSoft),
        modifier = Modifier.widthIn(min = 220.dp, max = 300.dp),
        content = content,
    )
}

/** Menu actions with a line icon each; Uninstall and Delete in the accent colour. */
@Composable
internal fun MenuActionRows(actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    actions.forEach { action ->
        val destructive = isDestructive(action.label)
        DropdownMenuItem(
            text = { Text(action.label, color = if (destructive) colors.accent else colors.ink) },
            leadingIcon = { Canvas(Modifier.size(18.dp)) { menuGlyphFor(action.label)(if (destructive) colors.accent else colors.muted) } },
            contentPadding = PaddingValues(horizontal = 16.dp),
            onClick = {
                onDismiss()
                action.onClick()
            },
        )
    }
}

@Composable
private fun MenuDivider(color: Color) {
    HorizontalDivider(color = color, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
}

/** A small push-pin: "add to home screen". */
private fun DrawScope.drawPin(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = 1.5.dp.toPx()
    drawCircle(color, radius = w * 0.24f, center = Offset(w * 0.5f, h * 0.32f), style = Stroke(stroke))
    drawLine(color, Offset(w * 0.5f, h * 0.56f), Offset(w * 0.5f, h * 0.95f), stroke, StrokeCap.Round)
}

/** How much an icon is squeezed while [press] is held: quick in, springy out. */
@Composable
internal fun pressScaleOf(press: MutableInteractionSource, active: Boolean = true): androidx.compose.runtime.State<Float> {
    val pressed by press.collectIsPressedAsState()
    val down = pressed && active
    return animateFloatAsState(
        targetValue = if (down) 0.88f else 1f,
        animationSpec = if (down) tween(110) else spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "press",
    )
}
