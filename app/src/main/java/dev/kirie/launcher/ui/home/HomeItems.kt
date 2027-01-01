package dev.kirie.launcher.ui.home

import kotlin.math.roundToInt
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.asComposePath
import dev.kirie.launcher.icons.IconRenderer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.onLongClick
import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.FolderFill
import dev.kirie.launcher.data.FolderPreviewStyle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconLabel
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.KirieDropdown
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.LocalPlatedIcons
import dev.kirie.launcher.ui.common.MenuActionRows
import dev.kirie.launcher.ui.common.NotificationDot
import dev.kirie.launcher.ui.common.dragPreview
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.longPressDrag
import dev.kirie.launcher.ui.common.pressScaleOf
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.widgets.KirieWidgetHost
import java.util.Locale

/** The label shown for a folder; an unnamed folder is just "Folder". */
fun HomeItem.Folder.displayName(): String = name.ifBlank { "Folder" }

/**
 * A widget's menu, shown together with its [ResizeFrame]. It keeps clear of the frame's top and
 * bottom handles, and dragging a handle works on the first try: the touch closes the menu and
 * still reaches the handle.
 */
@Composable
internal fun WidgetMenu(title: String, open: Boolean, actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    // The menu doesn't take the keyboard focus, so Back has to be handled here.
    if (open && actions.isNotEmpty()) BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize().layout { measurable, constraints ->
            // The menu opens above or below this box, which is taller than the widget by a handle.
            val extra = HANDLE_ROOM.roundToPx()
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val box = measurable.measure(Constraints.fixed(width, height + extra * 2))
            layout(width, height) { box.place(0, -extra) }
        },
    ) { ItemMenu(title, open, actions, modal = false, onDismiss = onDismiss) }
}

/** Half a resize handle's touch area, plus a little air. */
private val HANDLE_ROOM = 24.dp

/** The long-press menu used by folders and widgets (app icons have their own in [AppIcon]). */
@Composable
internal fun ItemMenu(title: String, open: Boolean, actions: List<IconMenuAction>, modal: Boolean = true, onDismiss: () -> Unit) {
    // A locked layout can leave a widget with nothing to offer: then no menu at all.
    // Not left open either, or it would pop up once the layout is unlocked.
    LaunchedEffect(open, actions.isEmpty()) { if (open && actions.isEmpty()) onDismiss() }
    val hold = LocalStackHold.current
    if (hold != null && open && actions.isNotEmpty()) DisposableEffect(hold) {
        hold.intValue++
        onDispose { hold.intValue-- }
    }
    KirieDropdown(open && actions.isNotEmpty(), onDismiss, modal) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = KirieTheme.colors.ink),
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 12.dp),
        )
        MenuActionRows(actions, onDismiss)
    }
}

/**
 * A folder on the home screen or dock: a soft plate holding small previews of its first apps.
 * Tap to open, long-press for the menu, long-press and move to drag.
 */
@Composable
fun FolderIcon(
    folder: HomeItem.Folder,
    apps: List<AppInfo>,
    iconSize: Dp,
    showLabel: Boolean,
    labelSize: TextUnit,
    onWallpaper: Boolean,
    drag: DragController,
    draggable: Boolean,
    onOpen: (Rect) -> Unit,
    menuActions: List<IconMenuAction>,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val beingDragged = drag.isDragging(DragSource.Placed(folder.id))
    val plate = rememberGraphicsLayer()
    val style = LocalIconStyle.current
    val unread by remember(apps, style) {
        derivedStateOf {
            if (style.dots == DotStyle.OFF) 0 else apps.sumOf { style.notifications.value[NotificationStore.keyForApp(it.key)]?.count ?: 0 }
        }
    }

    val press = remember { MutableInteractionSource() }
    val pressScale = pressScaleOf(press, active = !beingDragged)
    Box(contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(interactionSource = press, indication = null, onClickLabel = "Open folder") { onOpen(bounds.current()) }
                .liveBounds(bounds)
                .longPressDrag(
                    drag = drag,
                    bounds = { bounds.current() },
                    // The first app's icon marks it as icon-sized; the plate is what is drawn under the finger.
                    payload = { if (draggable) DragPayload(DragSource.Placed(folder.id), icon = apps.firstOrNull()?.homeIcon, preview = plate) else null },
                    onLongPress = { menuOpen = true },
                    onDragStarted = { menuOpen = false },
                )
                .alpha(if (beingDragged) 0.3f else 1f)
                .semantics {
                    contentDescription = "Folder ${folder.displayName()}, ${if (apps.size == 1) "1 app" else "${apps.size} apps"}"
                    // The press itself is a raw gesture, which TalkBack can't see.
                    onLongClick("Show menu") { menuOpen = true; true }
                }
                .padding(vertical = 4.dp),
        ) {
            Box(Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value }) {
                Box(Modifier.dragPreview(plate, beingDragged)) { FolderPreview(apps, iconSize, onWallpaper) }
                if (unread > 0) NotificationDot(unread, style.dots, iconSize, Modifier.align(Alignment.TopEnd))
            }
            if (showLabel) {
                Spacer(Modifier.height(4.dp))
                IconLabel(
                    folder.displayName(),
                    labelSize,
                    onWallpaper,
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                )
            }
        }
        ItemMenu(folder.displayName(), menuOpen, menuActions) { menuOpen = false }
    }
}

/** An app's icon inside a closed folder. [bold] draws it a few times, nudged, to thicken fine lines. */
@Composable
private fun MiniIcon(image: ImageBitmap, bold: Boolean, modifier: Modifier) {
    if (!bold) {
        Image(image, contentDescription = null, modifier = modifier)
        return
    }
    Canvas(modifier) {
        val nudge = 0.5.dp.toPx()
        val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
        listOf(Offset(-nudge, 0f), Offset(nudge, 0f), Offset(0f, -nudge), Offset(0f, nudge), Offset.Zero).forEach { at ->
            translate(at.x, at.y) { drawImage(image, dstSize = whole, filterQuality = FilterQuality.High) }
        }
    }
}

/**
 * A closed folder: its first apps on a plate, in the folder look chosen in settings (a 2 × 2
 * grid, a fanned stack, or the first app large with a count), cut to the icon shape.
 */
@Composable
fun FolderPreview(apps: List<AppInfo>, iconSize: Dp, onWallpaper: Boolean) {
    val style = LocalIconStyle.current
    val colors = KirieTheme.colors
    val fill = when (style.folderFill) {
        FolderFill.FROSTED -> if (onWallpaper) lerp(Color.White, colors.accent, 0.12f).copy(alpha = 0.32f) else colors.well
        FolderFill.PAPER -> colors.sheet.copy(alpha = 0.95f)
        FolderFill.ACCENT -> colors.accent.copy(alpha = 0.85f)
        FolderFill.INK -> (if (colors.dark) colors.ground else colors.ink).copy(alpha = 0.68f)
        FolderFill.CLEAR -> Color.Transparent
    }
    // On a plate of its own colour see-through icons could vanish, so there they are solid.
    val seeThrough = onWallpaper && !LocalPlatedIcons.current && (style.folderFill == FolderFill.FROSTED || style.folderFill == FolderFill.CLEAR)
    // Lines icons are all but invisible at a folder's small size unless their strokes are thickened.
    val bold = style.iconLook == IconLook.LINES || style.iconLook == IconLook.PASTEL
    Box(
        Modifier
            .size(iconSize)
            .clip(folderShape(style.folderShape, iconSize))
            .background(fill),
        contentAlignment = Alignment.Center,
    ) {
        when (style.folderPreview) {
            FolderPreviewStyle.GRID -> {
                // Round plates cut into the corners of the grid, so it sits a little closer there.
                val round = style.folderShape !in setOf(IconShape.SYSTEM, IconShape.SQUIRCLE, IconShape.ROUNDED, IconShape.SQUARE)
                val mini = iconSize * if (round) 0.31f else 0.34f
                val gap = iconSize * if (round) 0.05f else 0.07f
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    apps.take(4).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { app -> MiniIcon(app.iconOn(seeThrough), bold, Modifier.size(mini)) }
                            if (row.size == 1) Spacer(Modifier.size(mini))
                        }
                    }
                }
            }
            FolderPreviewStyle.STACK -> {
                // Up to three icons fanned from back-left to front-right, the first app in front.
                val mini = iconSize * 0.52f
                val shown = apps.take(3)
                val step = iconSize * 0.13f
                Box(Modifier.size(mini + step * 2)) {
                    shown.asReversed().forEachIndexed { i, app ->
                        val n = shown.size - 1 - i
                        MiniIcon(
                            app.iconOn(seeThrough),
                            bold,
                            Modifier
                                .offset(x = step * (2 - n), y = step * n)
                                .graphicsLayer { rotationZ = (n - 1) * -8f; alpha = if (n == 0) 1f else 0.92f }
                                .size(mini),
                        )
                    }
                }
            }
            FolderPreviewStyle.BIG -> {
                apps.firstOrNull()?.let { MiniIcon(it.iconOn(seeThrough), bold, Modifier.size(iconSize * 0.62f)) }
                if (apps.size > 1) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(iconSize * 0.07f)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        // Part of the picture: sized from the icon, not the font scale.
                        val size = with(LocalDensity.current) { (iconSize * 0.2f).toSp() }
                        Text(
                            "+${apps.size - 1}",
                            maxLines = 1,
                            style = TextStyle(fontFamily = Brand, fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold, color = colors.onAccent),
                        )
                    }
                }
            }
        }
    }
}

/** The folder's outline: the icon shape, or Kirie's rounded square when icons keep the phone's own. */
private fun folderShape(shape: IconShape, size: Dp): androidx.compose.ui.graphics.Shape = when (shape) {
    IconShape.SYSTEM -> RoundedCornerShape(size * 0.3f)
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(38)
    IconShape.ROUNDED -> RoundedCornerShape(24)
    IconShape.SQUARE -> RoundedCornerShape(8)
    IconShape.TEARDROP -> RoundedCornerShape(50, 50, 12, 50)
    IconShape.HEXAGON, IconShape.DIAMOND, IconShape.PEBBLE, IconShape.FLOWER ->
        GenericShape { area, _ -> addPath(IconRenderer.path(shape, area.width).asComposePath()) }
}

/**
 * Kirie's own clock widget: the time as large as its cells allow, the date and the next alarm,
 * straight on the wallpaper. Tap opens the clock app.
 */
@Composable
fun ClockWidget(
    item: HomeItem.Builtin,
    drag: DragController,
    draggable: Boolean,
    onOpenClock: () -> Unit,
    menuActions: List<IconMenuAction>,
    onLongPress: () -> Unit = {},
) {
    val context = LocalContext.current
    // No card behind the text, so it follows Auto labels: ink on a light wallpaper.
    val darkText = LocalIconStyle.current.darkLabels
    val ink = if (darkText) Color(LabelColor.INK.argb) else Color.White
    val shadow = if (darkText) null else ClockShadow
    val now = rememberMinute()
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val beingDragged = drag.isDragging(DragSource.Placed(item.id))
    val preview = rememberGraphicsLayer()
    val time = remember(now) { clockTime(context, now) }
    val alarm = remember(now) { nextAlarm(context, now) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .clip(KirieShapes.Card)
                .clickable(onClickLabel = "Open clock", onClick = onOpenClock)
                .liveBounds(bounds)
                .longPressDrag(
                    drag = drag,
                    bounds = { bounds.current() },
                    payload = { grab ->
                        if (draggable) DragPayload(DragSource.Placed(item.id), spanX = item.spanX, spanY = item.spanY, grab = grab, preview = preview) else null
                    },
                    onLongPress = { menuOpen = true; onLongPress() },
                    onDragStarted = { menuOpen = false },
                )
                .semantics {
                    // The press itself is a raw gesture, which TalkBack can't see.
                    onLongClick("Show menu") { menuOpen = true; true }
                }
                .alpha(if (beingDragged) 0.3f else 1f)
                .dragPreview(preview, beingDragged)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            // The lines under the time follow the font size, so the room they take does too.
            val lineHeight = with(density) { 22.sp.toDp() }
            val showDate = maxHeight >= 40.dp + lineHeight
            // In font sizes rather than dp: how much text a line holds.
            val room = maxWidth / density.fontScale
            val alarmBeside = room >= 290.dp
            val alarmBelow = !alarmBeside && maxHeight >= 90.dp + lineHeight * 2
            val lines = if (!showDate) 0 else if (alarm != null && alarmBelow) 2 else 1
            val timeSize = with(density) {
                minOf((maxHeight - lineHeight * lines) / CLOCK_LINE, maxWidth / clockWidthEm(time), 132.dp).coerceAtLeast(12.dp).toSp()
            }
            val small = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, color = ink, shadow = shadow)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    time,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = timeSize,
                        lineHeight = timeSize * CLOCK_LINE, letterSpacing = (-0.035).em, color = ink, shadow = shadow,
                    ),
                )
                if (showDate) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            remember(now, room >= 200.dp) { clockDate(now, long = room >= 200.dp) },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = small,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (alarm != null && alarmBeside) {
                            Spacer(Modifier.width(14.dp))
                            ClockAlarm(alarm, small)
                        }
                    }
                }
                if (alarm != null && showDate && alarmBelow) ClockAlarm(alarm, small)
            }
        }
        WidgetMenu("Clock", menuOpen, menuActions) { menuOpen = false }
    }
}

@Composable
private fun ClockAlarm(alarm: String, style: TextStyle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Alarm, contentDescription = "Next alarm", tint = style.color, modifier = Modifier.size(17.dp))
        Text(alarm, maxLines = 1, style = style, modifier = Modifier.padding(start = 5.dp))
    }
}

/** Softer and wider than under labels: the big digits need less help. */
private val ClockShadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 12f)

/** The clock's line height, in font sizes: digits have nothing below the baseline. */
private const val CLOCK_LINE = 0.96f

/** Roughly how wide [time] is in Brand, in font sizes, with a little air at the sides. */
private fun clockWidthEm(time: String): Float =
    time.fold(0.1f) { width, c -> width + if (c.isLetterOrDigit()) 0.6f else 0.27f }

/** The time in the phone's own 12 or 24 hour format, without AM or PM. */
private fun clockTime(context: Context, now: Long): String {
    val skeleton = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
        .replace(Regex("[\\s\u202F\u00A0]*[aB]+[\\s\u202F\u00A0]*"), "")
    return DateFormat.format(pattern, now).toString()
}

/** "Thursday, 24 December", or "Thu, 24 Dec" where there is less room, in the order the language uses. */
private fun clockDate(now: Long, long: Boolean): String =
    DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), if (long) "EEEEdMMMM" else "EEEdMMM"), now).toString()

/** The next alarm's time, with its day when that isn't within a day from [now]. */
private fun nextAlarm(context: Context, now: Long): String? {
    val next = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
    val time = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    val skeleton = if (next.triggerTime - now < DateUtils.DAY_IN_MILLIS) time else "EEE$time"
    return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton), next.triggerTime).toString()
}

/**
 * An Android app widget. Long-pressing anywhere on it opens its menu; keep holding and move
 * to drag it to another free spot.
 */
@Composable
fun AppWidgetCell(
    item: HomeItem.Widget,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    inStack: Boolean = false,
    onLongPress: () -> Unit = {},
) {
    val context = LocalContext.current
    val host = remember { KirieWidgetHost.get(context) }
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val currentDraggable by rememberUpdatedState(draggable)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    // The drag below is set up once per view; read the latest size so a resized widget drags at its new size.
    val currentItem by rememberUpdatedState(item)
    val beingDragged = drag.isDragging(DragSource.Placed(item.id))
    val preview = rememberGraphicsLayer()
    val density = LocalDensity.current
    val slop = with(density) { 8.dp.toPx() }
    val view = remember(item.appWidgetId) { host.createView(context, item.appWidgetId) }

    Box(
        Modifier
            .fillMaxSize()
            .padding(4.dp)
            .liveBounds(bounds)
            .alpha(if (beingDragged) 0.3f else 1f)
            .dragPreview(preview, beingDragged)
            .semantics {
                onLongClick("Show menu") {
                    menuOpen = true
                    currentOnLongPress()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (view == null) {
            // The app that provided this widget is gone or the widget broke: offer removal.
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(KirieShapes.Card)
                    .background(KirieTheme.colors.card)
                    .clickable { menuOpen = true }
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "This widget is gone. Tap to remove it.",
                    style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = KirieTheme.colors.muted, textAlign = TextAlign.Center),
                )
            }
        } else {
            DisposableEffect(view) {
                var pressAt = Offset.Zero
                var dragging = false
                view.onLongPress = { x, y ->
                    pressAt = Offset(x, y)
                    dragging = false
                    menuOpen = true
                    currentOnLongPress()
                }
                view.onLongPressMove = { x, y ->
                    val at = Offset(x, y)
                    if (!dragging && currentDraggable && (at - pressAt).getDistance() > slop) {
                        dragging = true
                        menuOpen = false
                        drag.start(
                            DragPayload(
                                DragSource.Placed(item.id),
                                spanX = currentItem.spanX, spanY = currentItem.spanY,
                                grab = pressAt - bounds.current().topLeft,
                                preview = preview,
                            ),
                            at,
                        )
                    } else if (dragging) {
                        drag.moveTo(at)
                    }
                }
                view.onLongPressEnd = { cancelled ->
                    if (dragging) {
                        if (cancelled) drag.cancel() else drag.end()
                    }
                    dragging = false
                }
                onDispose {
                    view.onLongPress = null
                    view.onLongPressMove = null
                    view.onLongPressEnd = null
                }
            }
            SideEffect { view.inStack = inStack }
            // TalkBack can't long-press through the widget's own views, so the menu is an action on it.
            DisposableEffect(view) {
                ViewCompat.replaceAccessibilityAction(view, AccessibilityActionCompat.ACTION_LONG_CLICK, "Show menu") { _, _ ->
                    menuOpen = true
                    currentOnLongPress()
                    true
                }
                onDispose { ViewCompat.removeAccessibilityAction(view, AccessibilityActionCompat.ACTION_LONG_CLICK.id) }
            }
            AndroidView(
                factory = {
                    (view.parent as? android.view.ViewGroup)?.removeView(view)
                    roundCorners(view, widgetCornerRadiusPx(context))
                    view
                },
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        with(density) { view.setSizeDp(size.width.toDp().value, size.height.toDp().value) }
                    },
            )
        }
        val label = remember(item.provider) { widgetLabel(context, item) }
        WidgetMenu(label, menuOpen, menuActions) { menuOpen = false }
    }
}

/**
 * A restored or imported widget that Android hasn't let Kirie bind yet: a quiet card in the
 * widget's place and size. Tap to add it
 * (Android asks once whether Kirie may create widgets); hold to move or remove it.
 */
@Composable
fun PendingWidgetCell(
    item: HomeItem.Widget,
    drag: DragController,
    draggable: Boolean,
    menuActions: List<IconMenuAction>,
    onSetUp: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val colors = KirieTheme.colors
    val beingDragged = drag.isDragging(DragSource.Placed(item.id))
    val preview = rememberGraphicsLayer()
    val label = remember(item.provider) { pendingWidgetLabel(context, item.provider) }
    Box(
        Modifier
            .fillMaxSize()
            .padding(4.dp)
            .alpha(if (beingDragged) 0.3f else 1f)
            .dragPreview(preview, beingDragged),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(KirieShapes.Card)
                .background(colors.card)
                .clickable(onClickLabel = "Add $label", onClick = onSetUp)
                .liveBounds(bounds)
                .longPressDrag(
                    drag = drag,
                    bounds = { bounds.current() },
                    payload = { grab ->
                        if (draggable) DragPayload(DragSource.Placed(item.id), spanX = item.spanX, spanY = item.spanY, grab = grab, preview = preview) else null
                    },
                    onLongPress = { menuOpen = true },
                    onDragStarted = { menuOpen = false },
                )
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.ink, textAlign = TextAlign.Center),
                )
                Text(
                    "Tap to add",
                    maxLines = 1,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = colors.accent, textAlign = TextAlign.Center),
                )
            }
        }
        ItemMenu(label, menuOpen, menuActions) { menuOpen = false }
    }
}

/** The widget's name, or its app's name, for a placeholder. */
private fun pendingWidgetLabel(context: Context, provider: String): String {
    val component = KirieWidgetHost.componentOf(provider) ?: return "Widget"
    val pm = context.packageManager
    val info = try {
        KirieWidgetHost.get(context).manager.installedProviders.firstOrNull { it.provider == component }
    } catch (e: Exception) {
        null
    }
    info?.loadLabel(pm)?.takeIf { it.isNotBlank() }?.let { return it }
    return try {
        pm.getApplicationLabel(pm.getApplicationInfo(component.packageName, 0)).toString()
    } catch (e: Exception) {
        "Widget"
    }
}

private fun widgetLabel(context: Context, item: HomeItem.Widget): String =
    KirieWidgetHost.get(context).infoFor(item.appWidgetId)?.loadLabel(context.packageManager) ?: "Widget"

/**
 * The corner radius widgets are cut to: Android 12+'s own widget radius (what Pixel uses, so
 * widgets look the same as on the stock launcher), 16 dp before that.
 */
private fun widgetCornerRadiusPx(context: Context): Float {
    val res = context.resources
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        try {
            return res.getDimension(android.R.dimen.system_app_widget_background_radius)
        } catch (e: android.content.res.Resources.NotFoundException) {
            // Some skins drop the resource: fall through to the default.
        }
    }
    return 16f * res.displayMetrics.density
}

/**
 * Clips an app widget to rounded corners, so older widgets with square backgrounds match
 * Kirie's rounded cards and the newer widgets around them.
 */
private fun roundCorners(view: android.view.View, radius: Float) {
    view.outlineProvider = object : android.view.ViewOutlineProvider() {
        override fun getOutline(v: android.view.View, outline: android.graphics.Outline) {
            outline.setRoundRect(0, 0, v.width, v.height, radius)
        }
    }
    view.clipToOutline = true
}
