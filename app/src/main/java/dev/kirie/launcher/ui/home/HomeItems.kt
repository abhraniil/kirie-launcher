package dev.kirie.launcher.ui.home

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
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.NotificationDot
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

/** The long-press menu used by folders and widgets (app icons have their own in [AppIcon]). */
@Composable
internal fun ItemMenu(title: String, open: Boolean, actions: List<IconMenuAction>, onDismiss: () -> Unit) {
    // A locked layout can leave a widget with nothing to offer: then no menu at all.
    DropdownMenu(expanded = open && actions.isNotEmpty(), onDismissRequest = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
        actions.forEach { action ->
            DropdownMenuItem(
                text = { Text(action.label) },
                onClick = {
                    onDismiss()
                    action.onClick()
                },
            )
        }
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
    onOpen: () -> Unit,
    menuActions: List<IconMenuAction>,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val bounds = rememberLiveBounds()
    val beingDragged = drag.isDragging(DragSource.Placed(folder.id))
    val first = apps.firstOrNull()
    val style = LocalIconStyle.current
    val unread = if (style.dots == DotStyle.OFF) 0 else apps.sumOf { style.notifications[NotificationStore.keyForApp(it.key)]?.count ?: 0 }

    Box(contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "Open folder", onClick = onOpen)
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
            Box {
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

/** The 2 × 2 preview of a folder's first apps on a frosted square. */
@Composable
fun FolderPreview(apps: List<AppInfo>, iconSize: Dp, onWallpaper: Boolean) {
    val shape = RoundedCornerShape(iconSize * 0.3f)
    val mini = iconSize * 0.36f
    Box(
        Modifier
            .size(iconSize)
            .clip(shape)
            .background(if (onWallpaper) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, if (onWallpaper) Color.White.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(iconSize * 0.06f)) {
            apps.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(iconSize * 0.06f)) {
                    row.forEach { app -> Image(app.icon, contentDescription = null, modifier = Modifier.size(mini)) }
                    if (row.size == 1) Spacer(Modifier.size(mini))
                }
            }
        }
    }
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
                        if (draggable) DragPayload(DragSource.Placed(item.id), spanX = item.spanX, spanY = item.spanY, grab = grab) else null
                    },
                    onLongPress = { menuOpen = true; onLongPress() },
                    onDragStarted = { menuOpen = false },
                )
                .alpha(if (beingDragged) 0.3f else 1f),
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
                        lineHeight = timeSize, color = Color.White, shadow = TextShadow,
                    ),
                )
                if (boxHeight > 90.dp) {
                    Text(
                        date,
                        maxLines = 1,
                        style = TextStyle(fontFamily = Gothic, fontSize = 15.sp, letterSpacing = 0.6.sp, color = Color.White, shadow = TextShadow),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (alarm != null && boxHeight > 120.dp) {
                    Text(
                        "Alarm · $alarm",
                        maxLines = 1,
                        style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.85f), shadow = TextShadow),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        ItemMenu("Clock", menuOpen, menuActions) { menuOpen = false }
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
    val density = LocalDensity.current
    val slop = with(density) { 8.dp.toPx() }
    val view = remember(item.appWidgetId) { host.createView(context, item.appWidgetId) }

    Box(
        Modifier
            .fillMaxSize()
            .padding(4.dp)
            .liveBounds(bounds)
            .alpha(if (beingDragged) 0.3f else 1f),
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
        ItemMenu(label, menuOpen, menuActions) { menuOpen = false }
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
