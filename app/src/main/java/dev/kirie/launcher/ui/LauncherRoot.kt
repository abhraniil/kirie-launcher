package dev.kirie.launcher.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.LauncherViewModel
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.drawer.AppDrawer
import dev.kirie.launcher.ui.home.HomeScreen
import dev.kirie.launcher.ui.settings.SettingsScreen
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Top of the UI: home screen, app drawer and settings stacked in one window,
 * plus the floating icon while something is being dragged.
 */
@Composable
fun LauncherRoot(vm: LauncherViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val launchCounts by vm.launchCounts.collectAsStateWithLifecycle()

    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    // Only icons whose app is installed are drawn.
    val itemsBySlot: Map<Slot, Pair<HomeItem, AppInfo>> = remember(layout, appsByKey) {
        layout.items.mapNotNull { item -> appsByKey[item.appKey]?.let { item.slot to (item to it) } }.toMap()
    }

    val drag = remember { DragController() }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // True when the drawer was opened from the home search bar, so the keyboard comes up.
    var drawerForSearch by rememberSaveable { mutableStateOf(false) }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val usedPages = (itemsBySlot.keys.filterIsInstance<Slot.Home>().maxOfOrNull { it.page } ?: 0) + 1
    // While dragging, offer one extra empty page on the right.
    val pageCount = usedPages + if (drag.isDragging) 1 else 0
    val pagerState = rememberPagerState { pageCount }

    fun openApp(app: AppInfo, bounds: Rect) {
        SystemActions.launch(context, app, bounds.takeIf { it != Rect.Zero }?.toAndroidRect())
        vm.recordLaunch(app)
    }

    fun runGesture(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> drawerOpen = true
            GestureAction.NOTIFICATIONS -> SystemActions.expandNotifications(context)
            GestureAction.KIRIE_SETTINGS -> settingsOpen = true
        }
    }

    SideEffect {
        drag.onDrop = { payload, at ->
            val target = slotAt(at, settings, pagerState.currentPage, gridBounds, dockBounds, rtl)
            if (target != null) vm.drop(payload.app, payload.from, target)
        }
    }

    // Drag an icon to the left/right edge and hold to flip pages.
    LaunchedEffect(drag.isDragging) {
        if (!drag.isDragging) return@LaunchedEffect
        val edge = gridBounds.width * 0.08f
        var heldSince = 0L
        while (true) {
            val p = drag.position
            val b = gridBounds
            var direction = when {
                p.y !in b.top..b.bottom -> 0
                p.x < b.left + edge -> -1
                p.x > b.right - edge -> 1
                else -> 0
            }
            if (rtl) direction = -direction
            val target = (pagerState.currentPage + direction).coerceIn(0, pagerState.pageCount - 1)
            if (direction != 0 && target != pagerState.currentPage) {
                val now = System.currentTimeMillis()
                if (heldSince == 0L) heldSince = now
                if (now - heldSince > 450) {
                    pagerState.animateScrollToPage(target)
                    heldSince = 0L
                }
            } else {
                heldSince = 0L
            }
            delay(50)
        }
    }

    // Home button: close whatever is open, or go back to the first page.
    LaunchedEffect(Unit) {
        vm.homePressed.collect { alreadyInFront ->
            if (drawerOpen || settingsOpen) {
                drawerOpen = false
                settingsOpen = false
            } else if (alreadyInFront && pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0)
            }
        }
    }
    LaunchedEffect(drawerOpen) {
        if (!drawerOpen) {
            query = ""
            drawerForSearch = false
        }
    }

    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = drawerOpen && !settingsOpen) { drawerOpen = false }

    // Dark status/nav bar icons over Kirie's light paper, light icons over the wallpaper.
    val lightSurfaceShown = (drawerOpen || settingsOpen) && !isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightSurfaceShown
            isAppearanceLightNavigationBars = lightSurfaceShown
        }
    }

    val motion = settings.animationSpeed.factor
    KirieTheme {
        Box(Modifier.fillMaxSize()) {
            HomeScreen(
                itemsBySlot = itemsBySlot,
                settings = settings,
                pagerState = pagerState,
                drag = drag,
                showEmptyHint = itemsBySlot.keys.none { it is Slot.Home } && !drag.isDragging,
                onOpenApp = ::openApp,
                itemMenu = { item, app ->
                    buildList {
                        if (!settings.lockLayout) add(IconMenuAction("Remove from home") { vm.remove(item) })
                        add(IconMenuAction("App info") { SystemActions.openAppInfo(context, app) })
                        if (!app.isSystemApp) add(IconMenuAction("Uninstall") { SystemActions.uninstall(context, app) })
                    }
                },
                homeMenu = listOf(
                    IconMenuAction("Wallpaper") { SystemActions.pickWallpaper(context) },
                    IconMenuAction("Kirie settings") { settingsOpen = true },
                ),
                onGridBounds = { gridBounds = it },
                onDockBounds = { dockBounds = it },
                onSwipeUp = { if (!drag.isDragging) runGesture(settings.swipeUpAction) },
                onSwipeDown = { if (!drag.isDragging) runGesture(settings.swipeDownAction) },
                onDoubleTap = { if (!drag.isDragging) runGesture(settings.doubleTapAction) },
                onSearch = {
                    drawerForSearch = true
                    drawerOpen = true
                },
            )

            // The drawer stays composed (invisible) while an icon dragged out of it is in flight,
            // otherwise the drag gesture that started inside it would be cancelled.
            val draggingFromDrawer = drag.payload?.let { it.from == null } == true
            val drawerProgress by animateFloatAsState(
                targetValue = if (drawerOpen) 1f else 0f,
                animationSpec = tween((260 * motion).roundToInt()),
                label = "drawer",
            )
            if (drawerOpen || drawerProgress > 0f || draggingFromDrawer) {
                AppDrawer(
                    apps = apps,
                    query = query,
                    onQueryChange = { query = it },
                    settings = settings,
                    launchCounts = launchCounts,
                    focusSearch = drawerOpen && (drawerForSearch || settings.autoOpenKeyboard),
                    drag = drag,
                    onOpenApp = { app, bounds ->
                        openApp(app, bounds)
                        drawerOpen = false
                    },
                    menuFor = { app ->
                        buildList {
                            if (!settings.lockLayout) add(IconMenuAction("Add to home") {
                                vm.addToHome(app)
                                Toast.makeText(context, "Added ${app.label} to home", Toast.LENGTH_SHORT).show()
                            })
                            add(IconMenuAction("App info") { SystemActions.openAppInfo(context, app) })
                            if (!app.isSystemApp) add(IconMenuAction("Uninstall") { SystemActions.uninstall(context, app) })
                        }
                    },
                    onDragStarted = { drawerOpen = false },
                    onClose = { drawerOpen = false },
                    modifier = Modifier.graphicsLayer {
                        alpha = drawerProgress
                        translationY = (1f - drawerProgress) * size.height * 0.12f
                    },
                )
            }

            AnimatedVisibility(
                visible = settingsOpen,
                enter = fadeIn(tween((220 * motion).roundToInt())) +
                    slideInVertically(tween((280 * motion).roundToInt())) { it / 8 },
                exit = fadeOut(tween((200 * motion).roundToInt())) +
                    slideOutVertically(tween((240 * motion).roundToInt())) { it / 8 },
            ) {
                SettingsScreen(
                    settings = settings,
                    onChange = vm::updateSettings,
                    onClose = { settingsOpen = false },
                )
            }

            DragOverlay(drag, settings, pagerState.currentPage, gridBounds, dockBounds, rtl)
        }
    }
}

/** Highlights the cell under the finger and draws the icon being dragged. */
@Composable
private fun DragOverlay(
    drag: DragController,
    settings: LauncherSettings,
    page: Int,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
) {
    val payload = drag.payload ?: return
    val density = LocalDensity.current
    val target = slotAt(drag.position, settings, page, gridBounds, dockBounds, rtl)
    val targetRect = target?.let { slotRect(it, settings, gridBounds, dockBounds, rtl) }

    if (targetRect != null) {
        val inset = with(density) { 4.dp.toPx() }
        val r = targetRect.deflate(inset)
        with(density) {
            Box(
                Modifier
                    .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                    .size(r.width.toDp(), r.height.toDp())
                    .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
            )
        }
    }

    val size = (settings.iconSizeDp * 1.15f).dp
    val sizePx = with(density) { size.toPx() }
    Image(
        bitmap = payload.app.icon,
        contentDescription = null,
        modifier = Modifier
            .offset {
                IntOffset(
                    (drag.position.x - sizePx / 2).roundToInt(),
                    (drag.position.y - sizePx / 2).roundToInt(),
                )
            }
            .size(size)
            .graphicsLayer {
                shadowElevation = 12.dp.toPx()
                shape = RoundedCornerShape(30)
                clip = false
            },
    )
}

/** Which slot is under [at] (window coordinates), or null if it's outside the grid and dock. */
private fun slotAt(
    at: Offset,
    settings: LauncherSettings,
    page: Int,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
): Slot? {
    if (settings.dockSlots > 0 && !dockBounds.isEmpty && dockBounds.contains(at)) {
        var i = ((at.x - dockBounds.left) / (dockBounds.width / settings.dockSlots)).toInt()
            .coerceIn(0, settings.dockSlots - 1)
        if (rtl) i = settings.dockSlots - 1 - i
        return Slot.Dock(i)
    }
    if (!gridBounds.isEmpty && gridBounds.contains(at)) {
        var x = ((at.x - gridBounds.left) / (gridBounds.width / settings.gridColumns)).toInt()
            .coerceIn(0, settings.gridColumns - 1)
        val y = ((at.y - gridBounds.top) / (gridBounds.height / settings.gridRows)).toInt()
            .coerceIn(0, settings.gridRows - 1)
        if (rtl) x = settings.gridColumns - 1 - x
        return Slot.Home(page, x, y)
    }
    return null
}

/** The on-screen rectangle of [slot] on the current page or dock. */
private fun slotRect(slot: Slot, settings: LauncherSettings, gridBounds: Rect, dockBounds: Rect, rtl: Boolean): Rect =
    when (slot) {
        is Slot.Dock -> {
            val w = dockBounds.width / settings.dockSlots
            val i = if (rtl) settings.dockSlots - 1 - slot.index else slot.index
            Rect(dockBounds.left + i * w, dockBounds.top, dockBounds.left + (i + 1) * w, dockBounds.bottom)
        }
        is Slot.Home -> {
            val w = gridBounds.width / settings.gridColumns
            val h = gridBounds.height / settings.gridRows
            val x = if (rtl) settings.gridColumns - 1 - slot.x else slot.x
            Rect(gridBounds.left + x * w, gridBounds.top + slot.y * h, gridBounds.left + (x + 1) * w, gridBounds.top + (slot.y + 1) * h)
        }
    }
