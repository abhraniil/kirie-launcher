package dev.kirie.launcher.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.notifications.AppNotifications
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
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
            .semantics {
                contentDescription = app.label
                val unread = notifications?.count ?: 0
                if (unread > 0) stateDescription = if (unread == 1) "1 notification" else "$unread notifications"
                // The press itself is a raw gesture, which TalkBack can't see.
                onLongClick("Show menu") {
                    menuUsed = true
                    menuOpen = true
                    true
                }
            }
        if (inRow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = gestures.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                BadgedIcon(app, iconSize, notifications?.count ?: 0, style.dots, Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value })
                Spacer(Modifier.width(16.dp))
                IconLabel(app.label, labelSize * 1.3f, onWallpaper, Modifier.weight(1f), isNew = isNew, inRow = true)
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = gestures.padding(vertical = 4.dp),
            ) {
                BadgedIcon(app, iconSize, notifications?.count ?: 0, style.dots, Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value })
                if (showLabel) {
                    Spacer(Modifier.height(4.dp))
                    IconLabel(
                        app.label,
                        labelSize,
                        onWallpaper,
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        isNew = isNew,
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

/**
 * The name under (or, with [inRow], beside) an icon. A long name shrinks a little before it is
 * cut short. Under an icon, pass a [size] from [homeLabelSize]: cells don't grow with the font.
 */
@Composable
internal fun IconLabel(
    label: String,
    size: TextUnit,
    onWallpaper: Boolean,
    modifier: Modifier = Modifier,
    /** Newly installed: an accent dot goes before the name. */
    isNew: Boolean = false,
    inRow: Boolean = false,
) {
    val style = LocalIconStyle.current
    val colors = KirieTheme.colors
    val text = remember(label, isNew, colors.accent) {
        buildAnnotatedString {
            if (isNew) withStyle(SpanStyle(color = colors.accent, fontSize = 0.75.em)) { append("●\u2009") }
            append(label)
        }
    }
    // Trying sizes costs extra text layouts, so names that surely fit skip it.
    val surelyFits = label.length <= if (LocalNarrowCells.current || size.value * LocalDensity.current.fontScale > 13.5f) 5 else 8
    val autoSize = remember(size, inRow, surelyFits) {
        if (inRow || surelyFits) null
        else TextAutoSize.StepBased(minFontSize = (size.value * 0.84f).sp, maxFontSize = size, stepSize = 0.5.sp)
    }
    BasicText(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = autoSize,
        style = TextStyle(
            color = if (onWallpaper) style.labelColor else colors.ink,
            fontSize = size,
            fontWeight = FontWeight.Medium,
            fontFamily = style.labelFont,
            textAlign = if (inRow) TextAlign.Start else TextAlign.Center,
            shadow = if (onWallpaper && style.labelShadow) LabelShadow else null,
        ),
        modifier = modifier,
    )
}

private val LabelShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1.5f), 6f)

/** A plain accent dot (or count). A faint dark halo, not a border, keeps it clear of the icon. */
@Composable
fun NotificationDot(count: Int, style: DotStyle, iconSize: Dp, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    // A new notification on a dot gives it a short bump, so the change is noticed. Dots that
    // simply come into view (scrolling the drawer, switching pages) don't animate.
    val pop = remember { Animatable(1f) }
    var lastCount by remember { mutableStateOf(count) }
    LaunchedEffect(count) {
        if (count > lastCount) {
            pop.animateTo(1.25f, tween(90))
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        lastCount = count
    }
    val bumped = modifier.graphicsLayer {
        scaleX = pop.value
        scaleY = pop.value
    }
    if (style == DotStyle.COUNT) {
        val h = (iconSize * 0.32f).coerceAtLeast(18.dp)
        // Sized from the badge, not the font scale, so the number always fits.
        val textSize = with(LocalDensity.current) { (h * 0.62f).toSp() }
        Box(
            bumped
                .offset(x = h * 0.15f, y = -h * 0.1f)
                .height(h)
                .widthIn(min = h)
                .background(colors.accent, CircleShape)
                .padding(horizontal = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (count > 99) "99+" else "$count",
                maxLines = 1,
                style = TextStyle(fontFamily = Brand, fontSize = textSize, lineHeight = textSize, color = colors.onAccent, fontWeight = FontWeight.Bold),
            )
        }
    } else {
        val d = (iconSize * 0.22f).coerceAtLeast(10.dp)
        // Set in a little, so it touches a round icon's edge instead of floating off its corner.
        val inset = iconSize * 0.03f
        Box(
            bumped
                .offset(x = -inset, y = inset)
                .size(d)
                .drawBehind {
                    drawCircle(Color.Black.copy(alpha = 0.16f), radius = size.minDimension / 2 + 1.dp.toPx())
                    drawCircle(colors.accent)
                },
        )
    }
}

/**
 * An app's long-press menu: its name, the newest notification, its shortcuts (tap to open, pin to
 * put on the home screen), then the round Edit / App info / Uninstall buttons and the other [actions].
 */
@Composable
fun AppMenu(app: AppInfo, open: Boolean, actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    val extras = LocalAppMenuExtras.current
    val colors = KirieTheme.colors
    // Kept while the menu closes, so it doesn't shrink on its way out.
    var shortcuts by remember(app.key) { mutableStateOf(emptyList<AppShortcut>()) }
    LaunchedEffect(app.key, open) {
        if (open && extras != null) shortcuts = withContext(Dispatchers.IO) { extras.shortcutsFor(app) }
    }
    KirieDropdown(open, onDismiss) {
        // The app's icon and name, so it's clear which app the menu belongs to.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 12.dp),
        ) {
            Image(app.icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = app.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink),
            )
        }
        val note = extras?.notificationFor(app)
        if (note != null && (note.title != null || note.text != null)) NotificationPreview(note)
        shortcuts.forEachIndexed { i, shortcut ->
            MenuRow(
                label = shortcut.label,
                shape = groupShape(i, shortcuts.size),
                enabled = shortcut.enabled,
                leading = {
                    val icon = shortcut.icon
                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(28.dp))
                    else Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.muted, modifier = Modifier.size(22.dp))
                },
                trailing = extras?.pinShortcut?.let { pin ->
                    {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    pin(shortcut)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "Add ${shortcut.label} to home", tint = colors.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                onClick = {
                    onDismiss()
                    extras?.openShortcut(shortcut)
                },
            )
        }
        val (system, own) = actions.partition { isSystemAction(it.label) }
        if (system.isNotEmpty()) SystemActionRow(system, onDismiss)
        MenuActionRows(own, onDismiss)
    }
}

/** The app's newest notification, on the accent so it is seen first. */
@Composable
private fun NotificationPreview(note: AppNotifications) {
    val colors = KirieTheme.colors
    Column(
        Modifier
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(MENU_CORNER))
            .background(colors.accentSoft)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        note.title?.let {
            Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onAccentSoft))
        }
        note.text?.let {
            Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontSize = 14.sp, lineHeight = 18.sp, color = colors.onAccentSoft))
        }
        if (note.count > 1) {
            Text("+${note.count - 1} more", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = colors.onAccentSoft), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Edit, App info and Uninstall: round buttons side by side, each with its name underneath. */
@Composable
private fun SystemActionRow(actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    val error = MaterialTheme.colorScheme.error
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        actions.forEach { action ->
            val destructive = isDestructive(action.label)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(KirieShapes.Inner)
                    .clickable(role = Role.Button) {
                        onDismiss()
                        action.onClick()
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .background(if (destructive) error.copy(alpha = 0.12f) else colors.accentSoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(menuIconFor(action.label), contentDescription = null, tint = if (destructive) error else colors.onAccentSoft, modifier = Modifier.size(22.dp))
                }
                Text(
                    action.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.ink),
                )
            }
        }
    }
}

/**
 * Kirie's long-press menu card. It grows from the item it belongs to and floats on a soft shadow.
 * With [modal] off, a touch outside closes the menu and still reaches what is under it.
 */
@Composable
internal fun KirieDropdown(open: Boolean, onDismiss: () -> Unit, modal: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    if (open) DismissOnHome(onDismiss)
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = modal),
        shape = RoundedCornerShape(28.dp),
        containerColor = KirieTheme.colors.sheet,
        shadowElevation = 8.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.widthIn(min = 244.dp, max = 300.dp),
        content = content,
    )
}

/** Menu actions as a group of rows with an icon each; Uninstall and Delete in the error colour. */
@Composable
internal fun MenuActionRows(actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    val colors = KirieTheme.colors
    val error = MaterialTheme.colorScheme.error
    actions.forEachIndexed { i, action ->
        val destructive = isDestructive(action.label)
        MenuRow(
            label = action.label,
            shape = groupShape(i, actions.size),
            color = if (destructive) error else colors.ink,
            leading = {
                Icon(menuIconFor(action.label), contentDescription = null, tint = if (destructive) error else colors.accent, modifier = Modifier.size(22.dp))
            },
            onClick = {
                onDismiss()
                action.onClick()
            },
        )
    }
}

/** One tile of a menu group. */
@Composable
private fun MenuRow(
    label: String,
    shape: Shape,
    onClick: () -> Unit,
    color: Color = KirieTheme.colors.ink,
    enabled: Boolean = true,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(KirieTheme.colors.card)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .heightIn(min = 52.dp)
            .padding(start = 12.dp, end = if (trailing == null) 16.dp else 2.dp),
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = color),
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** Big corners at the ends of a menu group, small ones between its rows. */
private fun groupShape(index: Int, count: Int): Shape {
    val top = if (index == 0) MENU_CORNER else 6.dp
    val bottom = if (index == count - 1) MENU_CORNER else 6.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** The menu's own 28dp corner less the 8dp round its rows. */
private val MENU_CORNER = 20.dp

/** How much an icon is squeezed while [press] is held: a quick spring both ways. */
@Composable
internal fun pressScaleOf(press: MutableInteractionSource, active: Boolean = true): State<Float> {
    val pressed by press.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed && active) 0.9f else 1f,
        animationSpec = KirieMotion.quick(),
        label = "press",
    )
}
