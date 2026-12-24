package dev.kirie.launcher.ui.home

import dev.kirie.launcher.ui.common.dragPreview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.FolderPreviewStyle
import dev.kirie.launcher.data.FolderFill
import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.NotificationDot
import dev.kirie.launcher.ui.common.KirieDropdown
import dev.kirie.launcher.ui.common.MenuActionRows
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.ui.common.longPressDrag
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.widgets.KirieWidgetHost
import kotlinx.coroutines.delay
import java.util.Date

private val TextShadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 4f)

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
    KirieDropdown(open && actions.isNotEmpty(), onDismiss, modal) {
        Text(
            text = title,
            maxLines = 1,
            style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = dev.kirie.launcher.ui.theme.KirieTheme.colors.ink),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
        )
        MenuActionRows(actions, onDismiss)
    }
}

/**
 * A folder on the home screen or dock: a frosted paper square holding small previews of its
 * first four apps. Tap to open, long-press for the menu, long-press and move to drag.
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
    val first = apps.firstOrNull()
    val style = LocalIconStyle.current
    val unread = if (style.dots == DotStyle.OFF) 0 else apps.sumOf { style.notifications[NotificationStore.keyForApp(it.key)]?.count ?: 0 }

    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressScale = dev.kirie.launcher.ui.common.pressScaleOf(press, active = !beingDragged)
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
                    payload = { if (draggable) DragPayload(DragSource.Placed(folder.id), icon = first?.icon) else null },
                    onLongPress = { menuOpen = true },
                    onDragStarted = { menuOpen = false },
                )
                .alpha(if (beingDragged) 0.3f else 1f)
                .semantics { contentDescription = "Folder ${folder.displayName()}, ${apps.size} apps" }
                .padding(vertical = 4.dp),
        ) {
            Box(Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value }) {
                FolderPreview(apps, iconSize, onWallpaper)
                if (unread > 0) NotificationDot(unread, style.dots, iconSize, Modifier.align(Alignment.TopEnd))
            }
            if (showLabel) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = folder.displayName(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = if (onWallpaper) style.labelColor else MaterialTheme.colorScheme.onSurface,
                    style = TextStyle(fontSize = labelSize, fontFamily = style.labelFont, shadow = if (onWallpaper && style.labelShadow) TextShadow else null),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                )
            }
        }
        ItemMenu(folder.displayName(), menuOpen, menuActions) { menuOpen = false }
    }
}

/**
 * A closed folder: its first apps on a plate, in the folder look chosen in settings (a 2 × 2
 * grid, a fanned stack, or the first app large with a count), cut to the icon shape.
 */
@Composable
fun FolderPreview(apps: List<AppInfo>, iconSize: Dp, onWallpaper: Boolean) {
    val style = LocalIconStyle.current
    val accent = dev.kirie.launcher.ui.theme.KirieTheme.colors.accent
    val shape = folderShape(style.folderShape, iconSize)
    val (fill, edge) = when (style.folderFill) {
        FolderFill.FROSTED -> if (onWallpaper) Color.White.copy(alpha = 0.24f) to Color.White.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.outlineVariant
        FolderFill.PAPER -> Color(0xFFF3EBDD).copy(alpha = 0.94f) to Color(0xFFE2D6C2)
        FolderFill.ACCENT -> accent.copy(alpha = 0.88f) to accent
        FolderFill.INK -> Color(0xFF1E1B19).copy(alpha = 0.82f) to Color.White.copy(alpha = 0.12f)
        FolderFill.CLEAR -> Color.Transparent to Color.Transparent
    }
    Box(
        Modifier
            .size(iconSize)
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (style.folderPreview) {
            FolderPreviewStyle.GRID -> {
                val mini = iconSize * 0.36f
                Column(verticalArrangement = Arrangement.spacedBy(iconSize * 0.06f)) {
                    apps.take(4).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(iconSize * 0.06f)) {
                            row.forEach { app -> Image(app.icon, contentDescription = null, modifier = Modifier.size(mini)) }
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
                        Image(
                            app.icon,
                            contentDescription = null,
                            modifier = Modifier
                                .offset(x = step * (2 - n), y = step * n)
                                .graphicsLayer { rotationZ = (n - 1) * -8f; alpha = if (n == 0) 1f else 0.92f }
                                .size(mini),
                        )
                    }
                }
            }
            FolderPreviewStyle.BIG -> {
                apps.firstOrNull()?.let { Image(it.icon, contentDescription = null, modifier = Modifier.size(iconSize * 0.62f)) }
                if (apps.size > 1) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(iconSize * 0.07f)
                            .clip(CircleShape)
                            .background(accent)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text("+${apps.size - 1}", maxLines = 1, style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Color.White))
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
}

/**
 * Kirie's own clock widget: the time in Shippori Mincho, the date, and the next alarm,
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
    val shadow = if (darkText) null else TextShadow
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            // Wake on the next minute boundary.
            delay(60_000 - now % 60_000 + 50)
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val beingDragged = drag.isDragging(DragSource.Placed(item.id))
    val preview = rememberGraphicsLayer()
    val time = DateFormat.getTimeFormat(context).format(Date(now)).replace(Regex("\\s?[AaPp]\\.?[Mm]\\.?$"), "")
    val date = DateFormat.format("EEEE, d MMMM", now).toString()
    val alarm = remember(now) { nextAlarm(context) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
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
                .alpha(if (beingDragged) 0.3f else 1f)
                .dragPreview(preview, beingDragged),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val boxHeight = maxHeight
            // Size the time to the widget: about half its height, but never wider than it.
            val timeSize = with(density) {
                minOf(maxHeight * 0.46f, maxWidth / (time.length * 0.62f)).toSp()
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    time,
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = timeSize,
                        lineHeight = timeSize, color = ink, shadow = shadow,
                    ),
                )
                if (boxHeight > 90.dp) {
                    Text(
                        date,
                        maxLines = 1,
                        style = TextStyle(fontFamily = Gothic, fontSize = 15.sp, letterSpacing = 0.6.sp, color = ink, shadow = shadow),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (alarm != null && boxHeight > 120.dp) {
                    Text(
                        "Alarm · $alarm",
                        maxLines = 1,
                        style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, color = ink.copy(alpha = 0.85f), shadow = shadow),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        WidgetMenu("Clock", menuOpen, menuActions) { menuOpen = false }
    }
}

private fun nextAlarm(context: Context): String? {
    val next = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
    val pattern = if (DateFormat.is24HourFormat(context)) "EEE HH:mm" else "EEE h:mm a"
    return DateFormat.format(pattern, next.triggerTime).toString()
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
            .dragPreview(preview, beingDragged),
        contentAlignment = Alignment.Center,
    ) {
        if (view == null) {
            // The app that provided this widget is gone or the widget broke: offer removal.
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable { menuOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                Text("Widget unavailable · tap to remove", color = Color.White, style = TextStyle(fontSize = 12.sp), textAlign = TextAlign.Center)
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
 * widget's place and size, with the widget's preview where the app has one. Tap to add it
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
    var bounds by remember { mutableStateOf(Rect.Zero) }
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
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.28f))
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .clickable(onClickLabel = "Add $label", onClick = onSetUp)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .longPressDrag(
                    drag = drag,
                    bounds = { bounds },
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
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.sp, textAlign = TextAlign.Center),
                )
                Text(
                    "Tap to add",
                    color = Color.White.copy(alpha = 0.75f),
                    style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, textAlign = TextAlign.Center),
                    modifier = Modifier.padding(top = 2.dp),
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
