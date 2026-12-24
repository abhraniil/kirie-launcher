package dev.kirie.launcher.ui

import dev.kirie.launcher.ui.settings.AppSwitchDialog
import dev.kirie.launcher.ui.home.displayName
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import android.app.Activity
import android.os.Build
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.launch
import dev.kirie.launcher.ui.common.MindfulPause
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.LauncherViewModel
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.ui.home.ThemesPanel
import dev.kirie.launcher.ui.home.WeatherPlaceDialog
import dev.kirie.launcher.ui.home.openWeather
import dev.kirie.launcher.weather.WeatherRepository
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.Mincho
import dev.kirie.launcher.gesture.NotchGestureService
import android.accessibilityservice.AccessibilityService
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerAnimation
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.ui.common.AppMenuExtras
import dev.kirie.launcher.ui.common.EditAppDialog
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.LocalAppMenuExtras
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.DropResult
import dev.kirie.launcher.ui.common.LocalIconStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.drawer.AppDrawer
import dev.kirie.launcher.ui.home.DropAction
import dev.kirie.launcher.ui.home.DropTargetBar
import dev.kirie.launcher.ui.home.DropZones
import dev.kirie.launcher.ui.home.FolderPopup
import dev.kirie.launcher.ui.home.dropActionsFor
import dev.kirie.launcher.ui.home.HomeCallbacks
import dev.kirie.launcher.ui.home.HomeScreen
import dev.kirie.launcher.ui.home.UndoPill
import dev.kirie.launcher.ui.home.removedMessage
import dev.kirie.launcher.ui.settings.SettingsActions
import dev.kirie.launcher.ui.settings.SettingsScreen
import dev.kirie.launcher.ui.home.ResizeState
import dev.kirie.launcher.ui.common.DefaultHomeCard
import dev.kirie.launcher.ImportPreview
import dev.kirie.launcher.ui.home.ImportPreviewDialog
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import dev.kirie.launcher.ui.widgets.WidgetPicker
import dev.kirie.launcher.ui.widgets.defaultSpan
import dev.kirie.launcher.widgets.KirieWidgetHost
import dev.kirie.launcher.ui.home.HomeMenuAction
import dev.kirie.launcher.ui.home.LoopWindow
import dev.kirie.launcher.ui.home.PageMap
import androidx.compose.runtime.snapshots.Snapshot
import dev.kirie.launcher.ui.settings.GlyphColour
import dev.kirie.launcher.ui.home.HomeEdit
import dev.kirie.launcher.ui.home.EditColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import dev.kirie.launcher.ui.home.EditBar
import dev.kirie.launcher.ui.settings.GlyphSystem
import dev.kirie.launcher.ui.settings.GlyphWallpaper
import dev.kirie.launcher.ui.settings.GlyphWidget
import dev.kirie.launcher.widgets.WidgetBinder
import androidx.compose.foundation.layout.padding
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Top of the UI: home screen, app drawer, open folder, widget picker and settings stacked in
 * one window, plus the floating item while something is being dragged.
 */
/** The card offering to make Kirie the default home app. */
class DefaultHomePrompt(val show: Boolean, val onSet: () -> Unit, val onLater: () -> Unit)

@Composable
fun LauncherRoot(vm: LauncherViewModel, widgetBinder: WidgetBinder, defaultHome: DefaultHomePrompt = DefaultHomePrompt(false, {}, {})) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val undoable by vm.undoable.collectAsStateWithLifecycle()
    val launchCounts by vm.launchCounts.collectAsStateWithLifecycle()
    val lastUsed by vm.lastUsed.collectAsStateWithLifecycle()
    val hourlyUse by vm.hourlyUse.collectAsStateWithLifecycle()
    val searchHistory by vm.searchHistory.collectAsStateWithLifecycle()

    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val appsByPackage = remember(apps) { apps.asReversed().associateBy { it.packageName } }
    // Only app icons whose app is installed are drawn; folders, widgets and shortcuts always are.
    val items: List<HomeItem> = remember(layout, appsByKey) {
        layout.items.filter { it !is HomeItem.App || it.appKey in appsByKey }
    }

    val drag = remember { DragController() }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    // Long-press on the home screen: pages zoom out to cards (add, remove, pick the home page).
    var editMode by rememberSaveable { mutableStateOf(false) }
    // Which settings tab to open on (the edit bar's "Look" opens Extras).
    var settingsTab by rememberSaveable { mutableIntStateOf(0) }
    var widgetsOpen by rememberSaveable { mutableStateOf(false) }
    // The widget or stack the picker is choosing for ("Add to stack"); null adds to a page.
    var stackOntoId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(widgetsOpen) { if (!widgetsOpen) stackOntoId = null }
    // The Themes sheet over the home screen, and the look from before it opened (for Undo).
    var themesOpen by rememberSaveable { mutableStateOf(false) }
    var lookBeforeThemes by remember { mutableStateOf<LauncherSettings?>(null) }
    LaunchedEffect(themesOpen) { if (!themesOpen) lookBeforeThemes = null }
    // The search bar's weather button before a place is chosen.
    var weatherPlaceOpen by remember { mutableStateOf(false) }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    // Where the open folder's icon is, so the folder grows out of it and shrinks back into it.
    var folderOrigin by remember { mutableStateOf<Offset?>(null) }
    var renamingFolder by remember { mutableStateOf(false) }
    // The folder whose "Add apps" list is showing.
    var addToFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var resizeItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var editAppKey by rememberSaveable { mutableStateOf<String?>(null) }
    // The app waiting behind a mindful pause, and how often it was opened today.
    var mindfulKey by rememberSaveable { mutableStateOf<String?>(null) }
    var mindfulOpens by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri) { ok ->
            Toast.makeText(context, if (ok) "Backup saved" else "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }
    // Import: read the picked file, show what's in it, replace the home screen only on OK.
    var importPreview by remember { mutableStateOf<ImportPreview?>(null) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.readImport(uri) { preview ->
            if (preview == null) {
                Toast.makeText(context, "Kirie can't read that file. Pick a backup from Kirie, Nova or Lawnchair.", Toast.LENGTH_LONG).show()
            }
            importPreview = preview
        }
    }
    val pickImport = { restoreLauncher.launch(arrayOf("*/*")) }
    // "Add my most-used apps": needs Usage access, which the person turns on in system settings.
    var askUsageAccess by remember { mutableStateOf(false) }
    var waitingForUsage by rememberSaveable { mutableStateOf(false) }
    val fillMostUsed = {
        vm.fillWithMostUsed { added ->
            Toast.makeText(
                context,
                if (added > 0) "Added $added of your most-used apps" else "No free spots, or no app use to go on yet",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val startMostUsed = { if (vm.hasUsageAccess()) fillMostUsed() else askUsageAccess = true }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && waitingForUsage) {
                waitingForUsage = false
                if (vm.hasUsageAccess()) fillMostUsed()
                else Toast.makeText(context, "Usage access is still off for Kirie", Toast.LENGTH_SHORT).show()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notifications by NotificationStore.byApp.collectAsStateWithLifecycle()
    val overrides by vm.overrides.collectAsStateWithLifecycle()
    // Labels and icons of shortcuts pinned on the home screen, reloaded when they change.
    val pinnedShortcuts by produceState(emptyMap<String, AppShortcut>(), layout.items.filterIsInstance<HomeItem.Shortcut>(), settings.iconShape) {
        val pinned = layout.items.filterIsInstance<HomeItem.Shortcut>()
        value = if (pinned.isEmpty()) emptyMap() else withContext(Dispatchers.IO) { vm.loadPinnedShortcuts(pinned) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    // True when the drawer was opened from the home search bar, so the keyboard comes up.
    var drawerForSearch by rememberSaveable { mutableStateOf(false) }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    // The home bar's mic: a spoken query goes to the Google app when the bar opens Google,
    // otherwise to the chosen engine. (The Google app refuses voice-search intents from other
    // apps, so Kirie asks for speech itself and hands Google the text.)
    val voiceSearch = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrBlank()) {
            val google = settings.homeBarTap == HomeBarTap.GOOGLE_APP && SystemActions.googleSearchFor(context, spoken)
            if (!google) SystemActions.webSearch(context, spoken, settings.webEngine)
        }
    }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Pages up to the last item, and at least the pages added in edit mode (saved with the layout).
    val usedPages = maxOf((items.mapNotNull { (it.slot as? Slot.Home)?.page }.maxOrNull() ?: 0) + 1, layout.pages)
    // A drop on the extra page is saved a moment after the drag ends; keep that page until the
    // saved layout shows it, or the pager would jump back a page.
    var pendingDropPage by remember { mutableStateOf(-1) }
    LaunchedEffect(usedPages) {
        if (pendingDropPage != -1 && usedPages > pendingDropPage) pendingDropPage = -1
    }
    LaunchedEffect(pendingDropPage) {
        // If the drop was refused, nothing lands there: give up after a moment.
        if (pendingDropPage != -1) {
            delay(1500)
            pendingDropPage = -1
        }
    }
    // A new page picked for a widget in the picker: shown until the widget lands on it.
    var addedPage by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(usedPages) {
        if (addedPage != -1 && usedPages > addedPage) addedPage = -1
    }
    // While dragging, offer one extra empty page on the right.
    val pageCount = maxOf(usedPages + if (drag.isDragging) 1 else 0, pendingDropPage + 1, addedPage + 1)
    var pendingPagerJump by remember { mutableIntStateOf(-1) }
    // With "Loop pages" on, the pager runs endlessly and PageMap turns its index into a real
    // page. Looping starts and stops only between drags, so a dragged item's page is never
    // rebuilt under the finger.
    // Saved with the pager's index: a wallpaper change recreates the activity, and that index
    // means nothing without the map it was made with (home landed on the last page).
    val pageMapHolder = rememberSaveable(stateSaver = PageMap.Saver) { mutableStateOf(PageMap(pageCount, false, 0)) }
    val pagerState = rememberPagerState { pageMapHolder.value.pagerCount }
    val pageMap = run {
        val prev = Snapshot.withoutReadObservation { pageMapHolder.value }
        // Edit mode shows plain pages plus a "+" page, so looping pauses while it is open.
        val loop = if (drag.isDragging) prev.loop else settings.loopPages && pageCount >= 2 && !editMode
        if (prev.count == pageCount && prev.loop == loop) {
            if (prev.plusPage == editMode) return@run prev
            val next = prev.copy(plusPage = editMode)
            Snapshot.withoutReadObservation { pageMapHolder.value = next }
            return@run next
        }
        val index = Snapshot.withoutReadObservation { pagerState.currentPage }
        val current = prev.real(index).coerceAtMost(pageCount - 1)
        val next = when {
            // Still looping, more or fewer pages: keep the page on screen where it is.
            loop && prev.loop -> PageMap(pageCount, true, index - current)
            // Loop switched on: jump to the middle of the long run, showing the same page.
            loop -> PageMap(pageCount, true, 0).also { pendingPagerJump = PageMap.middle(pageCount) + current }
            // Loop switched off: back to plain indices.
            else -> PageMap(pageCount, false, 0, plusPage = editMode).also { if (prev.loop) pendingPagerJump = current }
        }
        Snapshot.withoutReadObservation { pageMapHolder.value = next }
        next
    }
    LaunchedEffect(pageMap) {
        val jump = pendingPagerJump
        if (jump >= 0) {
            pagerState.scrollToPage(jump)
            // Cleared only once done, so showPage() waits for it rather than being cancelled by it.
            pendingPagerJump = -1
        }
    }
    val loopWindow = remember { LoopWindow(pagerState.currentPage) }
    LaunchedEffect(pagerState, drag.isDragging) {
        if (drag.isDragging) return@LaunchedEffect
        snapshotFlow {
            val settled = pagerState.settledPage
            val current = pagerState.currentPage
            settled to (current < settled || (current == settled && pagerState.currentPageOffsetFraction < 0f))
        }.collect { (settled, left) ->
            loopWindow.anchor = settled
            loopWindow.leftSide = left
        }
    }

    /** Scrolls to real page [page] as soon as the pager has it (a new page appears a frame later). */
    fun showPage(page: Int) {
        scope.launch {
            withTimeoutOrNull(1500) {
                snapshotFlow { pageMapHolder.value.count > page && pendingPagerJump == -1 }.first { it }
            } ?: return@launch
            // Let the pager measure its new page count first.
            withFrameNanos { }
            val map = pageMapHolder.value
            pagerState.animateScrollToPage(map.indexFor(page, pagerState.currentPage))
        }
    }

    fun addPage() {
        // Saved with the layout, so the empty page is still there after a restart.
        vm.addPage()
        showPage(usedPages)
    }

    // Where a new widget goes: the page being shown, or (if chosen in the picker) a new page.
    var widgetToNewPage by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(widgetsOpen) { if (widgetsOpen) widgetToNewPage = false }
    fun widgetPage(): Int {
        if (!widgetToNewPage) return pageMap.real(pagerState.currentPage).coerceAtMost(pageCount - 1)
        val page = usedPages
        addedPage = maxOf(addedPage, page)
        showPage(page)
        return page
    }

    val openFolder = openFolderId?.let { id -> layout.byId(id) as? HomeItem.Folder }
    // The folder closes itself if it disappears (emptied or removed).
    LaunchedEffect(openFolderId, openFolder) { if (openFolderId != null && openFolder == null && !drag.isDragging) openFolderId = null }

    val rootView = androidx.compose.ui.platform.LocalView.current
    fun launchNow(app: AppInfo, bounds: Rect) {
        SystemActions.launch(context, app, bounds.takeIf { it != Rect.Zero }?.toAndroidRect(), rootView, settings.openAnimation)
        vm.recordLaunch(app)
    }

    fun openApp(app: AppInfo, bounds: Rect) {
        if (app.key in settings.mindfulApps) {
            scope.launch {
                mindfulOpens = vm.opensToday(app)
                mindfulKey = app.key
            }
        } else {
            launchNow(app, bounds)
        }
    }

    fun runGesture(gesture: Gesture, action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> drawerOpen = true
            GestureAction.SEARCH -> {
                drawerForSearch = true
                drawerOpen = true
            }
            GestureAction.NOTIFICATIONS -> SystemActions.expandNotifications(context)
            GestureAction.QUICK_SETTINGS -> SystemActions.expandQuickSettings(context)
            GestureAction.LOCK_SCREEN, GestureAction.RECENTS, GestureAction.SCREENSHOT, GestureAction.POWER_MENU -> {
                val global = when (action) {
                    GestureAction.LOCK_SCREEN -> AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
                    GestureAction.RECENTS -> AccessibilityService.GLOBAL_ACTION_RECENTS
                    GestureAction.POWER_MENU -> AccessibilityService.GLOBAL_ACTION_POWER_DIALOG
                    else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT
                    } else {
                        Toast.makeText(context, "Screenshots need Android 9 or newer", Toast.LENGTH_SHORT).show()
                        return
                    }
                }
                if (!NotchGestureService.perform(global)) {
                    Toast.makeText(context, "Turn on Kirie gestures in Accessibility settings first", Toast.LENGTH_LONG).show()
                    SystemActions.openAccessibilitySettings(context)
                }
            }
            GestureAction.WIDGETS -> widgetsOpen = true
            GestureAction.KIRIE_SETTINGS -> settingsOpen = true
            GestureAction.TORCH -> dev.kirie.launcher.system.Torch.toggle(context)
            GestureAction.NEXT_WALLPAPER -> {
                val rotation = dev.kirie.launcher.wallpaper.RotationStore(context).config()
                if (rotation.hasSource) {
                    dev.kirie.launcher.wallpaper.WallpaperRotation.changeNow(context)
                    Toast.makeText(context, "Changing wallpaper…", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Pick a folder or link in Extras › Wallpaper rotation first", Toast.LENGTH_LONG).show()
                }
            }
            GestureAction.OPEN_APP -> {
                val app = settings.gestureApps[gesture]?.let { appsByKey[it] }
                if (app != null) openApp(app, Rect.Zero)
                else Toast.makeText(context, "Choose an app for this gesture in Kirie settings", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun actionFor(gesture: Gesture): GestureAction = when (gesture) {
        Gesture.SWIPE_UP -> settings.swipeUpAction
        Gesture.SWIPE_DOWN -> settings.swipeDownAction
        Gesture.DOUBLE_TAP -> settings.doubleTapAction
        Gesture.PINCH_IN -> settings.pinchInAction
        Gesture.PINCH_OUT -> settings.pinchOutAction
        Gesture.TWO_FINGER_UP -> settings.twoFingerUpAction
        Gesture.TWO_FINGER_DOWN -> settings.twoFingerDownAction
        Gesture.HOME_BUTTON -> settings.homeButtonAction
    }

    // Follow the torch's state from the start, so the first gesture already knows if it is on.
    val torchGesture = Gesture.entries.any { actionFor(it) == GestureAction.TORCH }
    LaunchedEffect(torchGesture) { if (torchGesture) dev.kirie.launcher.system.Torch.prepare(context) }

    fun appMenu(app: AppInfo, first: List<IconMenuAction>): List<IconMenuAction> = buildList {
        addAll(first)
        add(IconMenuAction("Edit") { editAppKey = app.key })
        add(IconMenuAction("App info") { SystemActions.openAppInfo(context, app) })
        if (!app.isSystemApp) add(IconMenuAction("Uninstall") { SystemActions.uninstall(context, app) })
    }

    val cellSize: () -> Pair<Float, Float> = {
        (gridBounds.width / settings.gridColumns) to (gridBounds.height / settings.gridRows)
    }

    fun reportStacked(ok: Boolean) {
        Toast.makeText(
            context,
            if (ok) "Stacked. Swipe up or down on it to flip through." else "That stack is full or gone",
            Toast.LENGTH_SHORT,
        ).show()
    }

    SideEffect {
        widgetBinder.onReady = { id, info, target ->
            if (target != null && layout.appWidgets.any { it.id == target && it.isPending }) {
                vm.fillWidget(target, id)
            } else if (target != null) {
                vm.stackAppWidget(target, id, KirieWidgetHost.providerName(info), ::reportStacked)
            } else {
                val (cw, ch) = cellSize()
                val (sx, sy) = defaultSpan(info, cw, ch, settings.gridColumns, settings.gridRows)
                vm.addWidget(id, KirieWidgetHost.providerName(info), sx, sy, widgetPage())
            }
        }
    }

    val callbacks = remember(settings.lockLayout, appsByKey, pinnedShortcuts) {
        HomeCallbacks(
            openApp = ::openApp,
            shortcutFor = { pinnedShortcuts[it.id] },
            openShortcut = { item ->
                if (!vm.openShortcut(item)) Toast.makeText(context, "This shortcut is no longer available", Toast.LENGTH_SHORT).show()
            },
            openFolder = { folder, icon ->
                folderOrigin = icon.takeIf { it != Rect.Zero }?.center
                renamingFolder = false
                openFolderId = folder.id
            },
            openClock = { SystemActions.openClock(context) },
            startResize = { resizeItemId = it.id },
            setUpWidget = { item ->
                val profiles = apps.map { it.user }.distinct().ifEmpty { listOf(android.os.Process.myUserHandle()) }
                val info = KirieWidgetHost.get(context).providerInfo(item.provider, profiles)
                if (info == null) Toast.makeText(context, "This widget's app isn't installed", Toast.LENGTH_SHORT).show()
                else widgetBinder.add(info, target = item.id)
            },
            menuFor = { item, stack ->
                val locked = settings.lockLayout
                when (item) {
                    is HomeItem.App -> appsByKey[item.appKey]?.let { app ->
                        appMenu(app, if (locked) emptyList() else listOf(IconMenuAction(if (item.slot is Slot.Dock) "Remove from dock" else "Remove from home") { vm.remove(item) }))
                    }.orEmpty()
                    is HomeItem.Folder -> buildList {
                        add(IconMenuAction("Open") {
                            folderOrigin = null
                            renamingFolder = false
                            openFolderId = item.id
                        })
                        add(IconMenuAction("Rename") {
                            folderOrigin = null
                            renamingFolder = true
                            openFolderId = item.id
                        })
                        if (!locked) add(IconMenuAction("Add apps") { addToFolderId = item.id })
                        if (!locked) add(IconMenuAction("Remove folder") { vm.remove(item) })
                    }
                    is HomeItem.Widget, is HomeItem.Builtin -> if (locked) emptyList() else buildList {
                        val pending = item is HomeItem.Widget && item.isPending
                        if (!pending && (stack == null || stack.widgets.size < HomeItem.Stack.MAX)) {
                            add(IconMenuAction(if (stack == null) "Stack a widget here" else "Add to stack") {
                                resizeItemId = null
                                stackOntoId = (stack ?: item).id
                                widgetsOpen = true
                            })
                        }
                        if (stack != null) {
                            add(IconMenuAction(if (stack.rotates) "Stop turning by itself" else "Turn by itself") {
                                resizeItemId = null
                                vm.setStackRotates(stack, !stack.rotates)
                            })
                            add(IconMenuAction("Take out of stack") { resizeItemId = null; vm.takeOutOfStack(item) })
                        }
                        add(IconMenuAction(if (stack == null) "Remove" else "Remove this widget") { resizeItemId = null; vm.remove(item) })
                        if (stack != null) add(IconMenuAction("Remove stack") { resizeItemId = null; vm.remove(stack) })
                    }
                    // A stack's own menu is the menu of the widget it shows.
                    is HomeItem.Stack -> emptyList()
                    is HomeItem.Shortcut -> if (locked) emptyList() else listOf(IconMenuAction("Remove from home") { vm.remove(item) })
                }
            },
        )
    }

    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val dropZones = remember { DropZones() }
    SideEffect {
        drag.onDrop = { payload, at ->
            val action = dropZones.hit(at)
            if (action != null) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                val app = payload.appKey?.let { appsByKey[it] }
                when (action) {
                    DropAction.REMOVE -> (payload.source as? DragSource.Placed)?.let { layout.hostOf(it.itemId) }?.let(vm::remove)
                    DropAction.APP_INFO -> app?.let { SystemActions.openAppInfo(context, it) }
                    DropAction.UNINSTALL -> app?.let { SystemActions.uninstall(context, it) }
                }
            } else {
                val target = dropTarget(payload, at, settings, pageMap.real(pagerState.currentPage), gridBounds, dockBounds, rtl)
                if (target is Slot.Home && target.page >= usedPages) pendingDropPage = target.page
                // A firm click when something lands; a "no" buzz when it's let go where it can't go.
                haptics.performHapticFeedback(
                    if (target != null) androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm
                    else androidx.compose.ui.hapticfeedback.HapticFeedbackType.Reject,
                )
                if (target != null) vm.drop(payload, target) { result ->
                    when (result) {
                        DropResult.NO_ROOM -> Toast.makeText(context, "No room for it there", Toast.LENGTH_SHORT).show()
                        DropResult.STACKED -> reportStacked(true)
                        DropResult.DONE -> Unit
                    }
                }
            }
        }
    }

    // Drag an item to the left/right edge and hold to flip pages.
    LaunchedEffect(drag.isDragging) {
        if (!drag.isDragging) return@LaunchedEffect
        val edge = gridBounds.width * 0.08f
        var heldSince = 0L
        // Flip once after a short hold, then only slowly while the icon stays at the edge,
        // so holding a moment too long doesn't race past the page you wanted.
        var flips = 0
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
            // While looping, only the pages drawn for this drag exist (the window is frozen).
            // Past its end, the next page is drawn at the window's other end: jump there.
            val map = pageMapHolder.value
            val (lo, hi) = map.window(loopWindow.leftSide)
            val next = (pagerState.currentPage + direction).coerceIn(0, pagerState.pageCount - 1)
            val window = (loopWindow.anchor + lo)..(loopWindow.anchor + hi)
            val jump = map.loop && next !in window
            val target = if (!jump) next else window.firstOrNull { map.real(it) == map.real(next) } ?: pagerState.currentPage
            if (direction != 0 && target != pagerState.currentPage) {
                val now = System.currentTimeMillis()
                if (heldSince == 0L) heldSince = now
                if (now - heldSince > (if (flips == 0) 450 else 1200)) {
                    // A tick as the page turns under a held icon, so the flip is felt as well as seen.
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
                    if (jump) pagerState.scrollToPage(target) else pagerState.animateScrollToPage(target)
                    flips++
                    heldSince = 0L
                }
            } else {
                heldSince = 0L
                flips = 0
            }
            delay(50)
        }
    }

    LaunchedEffect(Unit) {
        vm.openSettings.collect {
            drawerOpen = false
            widgetsOpen = false
            openFolderId = null
            settingsOpen = true
            vm.settingsShown()
        }
    }

    val currentHomePage by rememberUpdatedState(settings.homePage.coerceIn(0, (usedPages - 1).coerceAtLeast(0)))
    // Start on the chosen home page, once settings and layout have loaded (they arrive a
    // moment after start-up, so wait for them, but never jump later than a few seconds in).
    var startPageDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(4000)
        startPageDone = true
    }
    LaunchedEffect(settings.homePage, usedPages) {
        val page = settings.homePage
        if (startPageDone || page <= 0) return@LaunchedEffect
        withTimeoutOrNull(1500) { snapshotFlow { pageMapHolder.value.count > page && pendingPagerJump == -1 }.first { it } } ?: return@LaunchedEffect
        withFrameNanos { }
        startPageDone = true
        pagerState.scrollToPage(pageMapHolder.value.indexFor(page, pagerState.currentPage))
    }
    // Home button: close whatever is open, go back to the home page, or run its action there.
    val currentRunGesture by rememberUpdatedState { g: Gesture -> runGesture(g, actionFor(g)) }
    LaunchedEffect(Unit) {
        vm.homePressed.collect { alreadyInFront ->
            if (resizeItemId != null) {
                resizeItemId = null
            } else if (drawerOpen || settingsOpen || widgetsOpen || themesOpen || openFolderId != null) {
                drawerOpen = false
                settingsOpen = false
                widgetsOpen = false
                themesOpen = false
                openFolderId = null
            } else if (editMode) {
                editMode = false
            } else if (alreadyInFront && pageMapHolder.value.real(pagerState.currentPage) != currentHomePage) {
                pagerState.animateScrollToPage(pageMapHolder.value.indexFor(currentHomePage, pagerState.currentPage))
            } else if (alreadyInFront && !drag.isDragging) {
                // Already on the home page with nothing open: the Home button's own action.
                currentRunGesture(Gesture.HOME_BUTTON)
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
    BackHandler(enabled = resizeItemId != null && !settingsOpen) { resizeItemId = null }
    // Picking a widget up to move it closes its resize frame.
    LaunchedEffect(drag.isDragging) { if (drag.isDragging) resizeItemId = null }
    BackHandler(enabled = widgetsOpen && !settingsOpen) { widgetsOpen = false }
    BackHandler(enabled = themesOpen && !settingsOpen) { themesOpen = false }
    BackHandler(enabled = drawerOpen && !settingsOpen && !widgetsOpen) { drawerOpen = false }
    BackHandler(enabled = editMode && !drawerOpen && !settingsOpen && !widgetsOpen) { editMode = false }
    // Anything else opening ends edit mode.
    LaunchedEffect(drawerOpen, settingsOpen, drag.isDragging) {
        if (drawerOpen || settingsOpen || drag.isDragging) editMode = false
    }
    BackHandler(enabled = openFolderId != null && !drawerOpen && !settingsOpen && !widgetsOpen) { openFolderId = null }

    // Dark status/nav bar icons over Kirie's light paper, light icons over the wallpaper.
    val darkDrawer = settings.drawerBackground == DrawerBackground.INK || settings.drawerBackground == DrawerBackground.CLEAR
    val lightSurfaceShown = ((drawerOpen && !darkDrawer) || settingsOpen || widgetsOpen) && !isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightSurfaceShown
            isAppearanceLightNavigationBars = lightSurfaceShown
        }
    }
    // "Hide status bar": hidden on the home screen; a swipe from the top shows it for a moment.
    val hideStatusBar = settings.hideStatusBar && !drawerOpen && !settingsOpen && !widgetsOpen
    LaunchedEffect(hideStatusBar) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hideStatusBar) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
        }
    }

    // Auto label colour: ink on light wallpapers, white on dark ones, following wallpaper changes.
    // A strong dim turns a light wallpaper mid-grey, where shadowed white reads better than ink.
    val darkLabels = dev.kirie.launcher.system.rememberWallpaperWantsDarkText(settings.labelColor == LabelColor.AUTO) &&
        settings.wallpaperDim < INK_LABEL_MAX_DIM
    val iconStyle = remember(settings.labelColor, settings.labelShadow, settings.notificationDots, settings.labelFont, notifications, settings.folderPreview, settings.folderFill, settings.iconShape, darkLabels) {
        IconStyle(
            labelFont = when (settings.labelFont) {
                LabelFont.SYSTEM -> null
                LabelFont.GOTHIC -> Gothic
                LabelFont.MINCHO -> Mincho
            },
            labelColor = when {
                settings.labelColor != LabelColor.AUTO -> Color(settings.labelColor.argb)
                darkLabels -> Color(LabelColor.INK.argb)
                else -> Color(LabelColor.WHITE.argb)
            },
            // A dark shadow under dark text only smudges it.
            labelShadow = settings.labelShadow && !(settings.labelColor == LabelColor.AUTO && darkLabels),
            darkLabels = settings.labelColor == LabelColor.AUTO && darkLabels,
            dots = settings.notificationDots,
            notifications = notifications,
            folderPreview = settings.folderPreview,
            folderFill = settings.folderFill,
            folderShape = settings.iconShape,
        )
    }
    // Read through a State so a new notification doesn't rebuild this object (and every icon with it).
    val currentNotifications by rememberUpdatedState(notifications)
    val menuExtras = remember(settings.lockLayout) {
        object : AppMenuExtras {
            override fun notificationFor(app: AppInfo) = currentNotifications[NotificationStore.keyForApp(app.key)]
            override fun shortcutsFor(app: AppInfo) = vm.shortcuts.forApp(app)
            override fun openShortcut(shortcut: AppShortcut) {
                if (!vm.shortcuts.start(shortcut.packageName, shortcut.id, shortcut.user)) {
                    Toast.makeText(context, "Can't open ${shortcut.label}", Toast.LENGTH_SHORT).show()
                }
            }
            override val pinShortcut: ((AppShortcut) -> Unit)? =
                if (settings.lockLayout) null else { shortcut ->
                    vm.pinShortcut(shortcut)
                    Toast.makeText(context, "Added ${shortcut.label} to home", Toast.LENGTH_SHORT).show()
                }
        }
    }

    // Remembered so the home screen can skip recomposing when nothing it shows has changed:
    // a fresh list or object here would redraw every page and icon, e.g. on each frame of the
    // drawer's or a folder's open animation.
    // addPage and removePage read this frame's state, so the remembered callbacks call the latest ones.
    val currentAddPage by rememberUpdatedState { addPage() }
    val currentShowPage by rememberUpdatedState { page: Int -> showPage(page) }
    val currentUsedPages by rememberUpdatedState(usedPages)
    val homeEdit = remember(context) {
        HomeEdit(
            enter = { editMode = true },
            exit = { page ->
                editMode = false
                if (page >= 0) scope.launch {
                    snapshotFlow { pageMapHolder.value.plusPage }.first { !it }
                    pagerState.animateScrollToPage(pageMapHolder.value.indexFor(page, pagerState.currentPage))
                }
            },
            addPage = { currentAddPage() },
            setHomePage = { page -> vm.updateSettings { it.copy(homePage = page) } },
            removePage = { page ->
                if (page >= currentUsedPages) addedPage = -1
                else vm.removePage(page)
                vm.updateSettings { s -> if (s.homePage > page) s.copy(homePage = s.homePage - 1) else if (s.homePage == page) s.copy(homePage = 0) else s }
            },
            movePage = { from, to ->
                vm.swapPages(from, to)
                currentShowPage(to)
            },
        )
    }
    val editActions = remember(context) {
        listOf(
            HomeMenuAction("Wallpaper", Icons.Rounded.Wallpaper, EditColors.Wallpaper) { editMode = false; SystemActions.pickWallpaper(context) },
            HomeMenuAction("Themes", Icons.Rounded.Palette, EditColors.Look) { editMode = false; themesOpen = true },
            HomeMenuAction("Widgets", Icons.Rounded.Widgets, EditColors.Widgets) { widgetsOpen = true },
            HomeMenuAction("Settings", Icons.Rounded.Settings, EditColors.Settings) { editMode = false; settingsTab = 0; settingsOpen = true },
        )
    }
    val resizing = remember(resizeItemId) {
        ResizeState(
            itemId = resizeItemId,
            resize = { id, x, y, sx, sy, result -> vm.resizeTo(id, x, y, sx, sy, result) },
            dismiss = { resizeItemId = null },
        )
    }

    val motion = settings.animationSpeed.factor
    KirieTheme(settings.accent) {
      CompositionLocalProvider(LocalIconStyle provides iconStyle, LocalAppMenuExtras provides menuExtras, LocalAppsByPackage provides appsByPackage) {
        Box(Modifier.fillMaxSize()) {
            // Material 3 "emphasized" curves: opening decelerates hard into place, closing
            // accelerates away, which reads as quicker than a symmetric ease at the same length.
            val drawerProgress by animateFloatAsState(
                targetValue = if (drawerOpen) 1f else 0f,
                animationSpec = if (drawerOpen) {
                    tween((300 * motion).roundToInt(), easing = EmphasizedDecelerate)
                } else {
                    tween((220 * motion).roundToInt(), easing = EmphasizedAccelerate)
                },
                label = "drawer",
            )
            // The home screen fades out under the open drawer, so a see-through card shows only
            // the (blurred) wallpaper, never icons and widgets behind the apps. It also sinks back
            // a little, so the drawer reads as a layer in front of it rather than a swap.
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val p = drawerProgress
                    alpha = 1f - p
                    val scale = 1f - 0.06f * p
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                // Readability over the wallpaper: an even dim and/or a fade behind the status bar.
                if (settings.wallpaperDim > 0) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.wallpaperDim / 100f)))
                }
                if (settings.topShade) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent))),
                    )
                }
                HomeScreen(
                    items = items,
                    appsByKey = appsByKey,
                    settings = settings,
                    pagerState = pagerState,
                    pageMap = pageMap,
                    loopWindow = loopWindow,
                    drag = drag,
                    // Not while the layout and the apps are still being read, or it flashes at every start.
                    showEmptyHint = layout.initialized && apps.isNotEmpty() && items.none { it.slot is Slot.Home } && !drag.isDragging,
                    callbacks = callbacks,
                    editMode = editMode,
                    homeEdit = homeEdit,
                    homePage = settings.homePage,
                    onGridBounds = { gridBounds = it },
                    onDockBounds = { dockBounds = it },
                    onGesture = { g -> if (!drag.isDragging && !editMode) runGesture(g, actionFor(g)) },
                    onDoubleTap = { if (!drag.isDragging && !editMode) runGesture(Gesture.DOUBLE_TAP, settings.doubleTapAction) },
                    onSearch = {
                        val opened = when (settings.homeBarTap) {
                            HomeBarTap.GOOGLE_APP -> SystemActions.openGoogleSearch(context)
                            HomeBarTap.BROWSER -> SystemActions.openBrowserSearch(context, settings.webEngine)
                            HomeBarTap.KIRIE -> false
                        }
                        // Kirie's own search is also the fallback when the chosen app is missing.
                        if (!opened) {
                            drawerForSearch = true
                            drawerOpen = true
                        }
                    },
                    onBarExtra = { extra ->
                        when (extra) {
                            HomeBarExtra.VOICE -> {
                                val target = when {
                                    settings.homeBarTap == HomeBarTap.GOOGLE_APP -> "Google"
                                    settings.webEngine.url == null -> "the web"
                                    else -> settings.webEngine.label
                                }
                                try {
                                    voiceSearch.launch(
                                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Search $target"),
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, "No voice input on this phone", Toast.LENGTH_SHORT).show()
                                }
                            }
                            HomeBarExtra.LENS -> SystemActions.openLens(context)
                            HomeBarExtra.DATE -> SystemActions.openCalendar(context)
                            HomeBarExtra.PLAY_STORE -> SystemActions.openPlayStore(context)
                            HomeBarExtra.DRAWER -> {
                                drawerForSearch = false
                                drawerOpen = true
                            }
                            HomeBarExtra.WEATHER -> {
                                val weather = WeatherRepository.init(context).state.value
                                if (weather.configured) openWeather(context, weather) else weatherPlaceOpen = true
                            }
                        }
                    },
                    resizing = resizing,
                )
            }

            if (weatherPlaceOpen) WeatherPlaceDialog { weatherPlaceOpen = false }

            importPreview?.let { preview ->
                ImportPreviewDialog(
                    preview = preview,
                    onConfirm = {
                        importPreview = null
                        vm.applyImport(preview) {
                            settingsOpen = false
                            val from = (preview as? ImportPreview.FromLauncher)?.result?.source ?: "your backup"
                            Toast.makeText(context, "Home screen imported from $from", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { importPreview = null },
                )
            }
            if (askUsageAccess) {
                dev.kirie.launcher.ui.settings.ConfirmDialog(
                    title = "Allow usage access?",
                    message = "To find the apps you use most, Kirie needs Usage access. Turn it on for Kirie on the next screen, then come back. Nothing leaves your phone.",
                    confirm = "Open settings",
                    onConfirm = {
                        askUsageAccess = false
                        waitingForUsage = true
                        dev.kirie.launcher.data.MostUsedApps.openAccessSettings(context)
                    },
                    onDismiss = { askUsageAccess = false },
                )
            }

            if (defaultHome.show && !drawerOpen && !settingsOpen && !widgetsOpen && !drag.isDragging) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    DefaultHomeCard(onSet = defaultHome.onSet, onLater = defaultHome.onLater)
                }
            }

            // First start: a three-card tour (apps, editing, settings), shown once.
            var showTour by remember { mutableStateOf(dev.kirie.launcher.ui.home.WelcomeTour.shouldShow(context)) }
            if (showTour && !drawerOpen && !settingsOpen && !widgetsOpen) {
                BackHandler { dev.kirie.launcher.ui.home.WelcomeTour.markSeen(context); showTour = false }
                dev.kirie.launcher.ui.home.WelcomeTourCard(
                    onDone = {
                        dev.kirie.launcher.ui.home.WelcomeTour.markSeen(context)
                        showTour = false
                    },
                    onImport = pickImport,
                    onMostUsed = startMostUsed,
                )
            }

            // An open folder stays composed (invisible) while an app dragged out of it is in flight.
            val draggingFromFolder = drag.payload?.source is DragSource.InFolder
            val folderProgress by animateFloatAsState(
                targetValue = if (openFolderId != null && !draggingFromFolder) 1f else 0f,
                animationSpec = tween((200 * motion).roundToInt()),
                label = "folder",
            )
            // Only "is it showing at all" is read here; the animated value itself is read in the
            // graphics layer below, so the animation redraws without recomposing this screen.
            val folderShowing by remember { derivedStateOf { folderProgress > 0f } }
            val shownFolder = openFolder ?: (drag.payload?.source as? DragSource.InFolder)?.let { src -> layout.byId(src.folderId) as? HomeItem.Folder }
            if (shownFolder != null && (folderShowing || draggingFromFolder)) {
                FolderPopup(
                    folder = shownFolder,
                    apps = shownFolder.appKeys.mapNotNull { appsByKey[it] },
                    settings = settings,
                    drag = drag,
                    onOpenApp = { app, bounds ->
                        openApp(app, bounds)
                        openFolderId = null
                    },
                    menuFor = { app ->
                        appMenu(
                            app,
                            if (settings.lockLayout) emptyList()
                            else listOf(IconMenuAction("Remove from folder") { vm.removeFromFolder(shownFolder.id, app.key) }),
                        )
                    },
                    onRename = { vm.renameFolder(shownFolder.id, it) },
                    onDragStarted = { openFolderId = null },
                    onDismiss = { openFolderId = null },
                    modifier = Modifier.graphicsLayer { alpha = folderProgress },
                    startRenaming = renamingFolder,
                    onAddApps = if (settings.lockLayout) null else ({ addToFolderId = shownFolder.id }),
                    origin = folderOrigin,
                    progress = { folderProgress },
                )
            }
            (addToFolderId?.let { layout.byId(it) } as? HomeItem.Folder)?.let { folder ->
                // The list is fixed when it opens, so an app switched on doesn't vanish from it.
                val candidates = remember(folder.id, apps) {
                    apps.filter { it.key !in folder.appKeys && it.key !in settings.hiddenApps }
                }
                AppSwitchDialog(
                    title = "Add apps",
                    description = "Switch on the apps to put in ${folder.displayName()}.",
                    apps = candidates,
                    chosen = folder.appKeys.toSet(),
                    onText = "In this folder",
                    offText = "Not in this folder",
                    onToggle = { app, inside -> vm.setInFolder(folder.id, app.key, inside) },
                    onDismiss = { addToFolderId = null },
                )
            }

            EditBar(
                visible = editMode,
                actions = editActions,
                motion = motion,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // The drawer stays composed (invisible) while an icon dragged out of it is in flight,
            // otherwise the drag gesture that started inside it would be cancelled.
            // It is also composed ahead of time, hidden, shortly after start-up: building the
            // whole drawer in the first frame of its open animation was the launcher's worst stutter.
            val draggingFromDrawer = drag.payload?.source == DragSource.Drawer
            val drawerShowing by remember { derivedStateOf { drawerProgress > 0f } }
            val drawerAnimation = settings.drawerAnimation
            // Blur the wallpaper behind a see-through drawer, following the open animation.
            // Set straight on the window from a flow, so the root doesn't recompose per frame.
            val blurBehind = settings.drawerBlur && settings.drawerBackground != DrawerBackground.PAPER
            val blurMaxPx = with(LocalDensity.current) { 28.dp.toPx() }
            LaunchedEffect(blurBehind, blurMaxPx) {
                val window = (context as? Activity)?.window ?: return@LaunchedEffect
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
                // Blur-behind blurs everything under Kirie's window: the wallpaper. It is a window
                // attribute, so it steps up in a few stages rather than every frame.
                fun setBlur(radius: Int) {
                    val attrs = window.attributes
                    // The system hangs the blur on the task's dim layer, which isn't drawn while
                    // its alpha is 0, so a faint dim has to come with it or nothing blurs.
                    val flags = android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND or
                        android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    if (radius > 0) window.addFlags(flags) else window.clearFlags(flags)
                    attrs.blurBehindRadius = radius
                    attrs.dimAmount = if (radius > 0) 0.02f else 0f
                    window.attributes = attrs
                }
                if (!blurBehind) {
                    setBlur(0)
                    return@LaunchedEffect
                }
                snapshotFlow { (drawerProgress * 4).roundToInt() }.collect { step -> setBlur((blurMaxPx * step / 4).roundToInt()) }
            }
            var drawerReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                // Let the home screen's first frames go out first.
                delay(400)
                drawerReady = true
            }
            val drawerVisible = drawerOpen || drawerShowing || draggingFromDrawer
            if (drawerReady || drawerVisible) {
                AppDrawer(
                    shown = drawerVisible,
                    apps = apps,
                    query = query,
                    onQueryChange = { query = it },
                    settings = settings,
                    launchCounts = launchCounts,
                    lastUsed = lastUsed,
                    hourlyUse = hourlyUse,
                    history = searchHistory,
                    searchShortcuts = { q -> vm.shortcuts.search(q, settings.hiddenApps.map { it.substringBefore('/') }.toSet()) },
                    onOpenShortcut = { menuExtras.openShortcut(it); drawerOpen = false },
                    onSearchUsed = vm::recordSearch,
                    onClearHistory = vm::clearSearchHistory,
                    focusSearch = drawerOpen && (drawerForSearch || settings.autoOpenKeyboard),
                    webSearch = settings.webSearchFallback || drawerForSearch,
                    drag = drag,
                    onOpenApp = { app, bounds ->
                        openApp(app, bounds)
                        drawerOpen = false
                    },
                    menuFor = { app ->
                        appMenu(
                            app,
                            buildList {
                                if (!settings.lockLayout) add(IconMenuAction("Add to home") {
                                    vm.addToHome(app)
                                    Toast.makeText(context, "Added ${app.label} to home", Toast.LENGTH_SHORT).show()
                                })
                                val isPinned = app.key in settings.pinnedApps
                                add(IconMenuAction(if (isPinned) "Unpin from top" else "Pin to top") { vm.setPinned(app, !isPinned) })
                                if (app.key in settings.hiddenApps) {
                                    // Only reachable from the Private tab.
                                    add(IconMenuAction("Unhide") { vm.setHidden(app, false) })
                                } else {
                                    add(IconMenuAction("Hide") {
                                        vm.setHidden(app, true)
                                        val where = if (settings.privateTab) "It's in the Private tab now." else "Show it again in Settings, Drawer."
                                        Toast.makeText(context, "${app.label} hidden. $where", Toast.LENGTH_LONG).show()
                                    })
                                }
                            },
                        )
                    },
                    onDragStarted = { drawerOpen = false },
                    onClose = { drawerOpen = false },
                    onSettingsChange = vm::updateSettings,
                    modifier = Modifier
                        .placedOnlyIf(drawerVisible)
                        .graphicsLayer {
                            val p = drawerProgress
                            when (drawerAnimation) {
                                DrawerAnimation.RISE -> {
                                    alpha = p
                                    translationY = (1f - p) * size.height * 0.12f
                                }
                                DrawerAnimation.SLIDE -> translationY = (1f - p) * size.height
                                DrawerAnimation.FADE -> alpha = p
                                DrawerAnimation.ZOOM -> {
                                    alpha = p
                                    val scale = 0.86f + 0.14f * p
                                    scaleX = scale
                                    scaleY = scale
                                }
                            }
                        },
                )
            }

            AnimatedVisibility(
                visible = themesOpen && !settingsOpen,
                enter = fadeIn(tween((200 * motion).roundToInt())) + slideInVertically(tween((280 * motion).roundToInt())) { it },
                exit = fadeOut(tween((180 * motion).roundToInt())) + slideOutVertically(tween((240 * motion).roundToInt())) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                ThemesPanel(
                    settings = settings,
                    onApply = { preset ->
                        if (lookBeforeThemes == null) lookBeforeThemes = settings
                        vm.updateSettings { preset.apply(it) }
                    },
                    canUndo = lookBeforeThemes != null,
                    onUndo = {
                        val before = lookBeforeThemes
                        if (before != null) vm.updateSettings { ThemePreset.lookOf(before, it) }
                        lookBeforeThemes = null
                    },
                    onMore = {
                        themesOpen = false
                        settingsTab = 3
                        settingsOpen = true
                        vm.settingsShown()
                    },
                    onClose = { themesOpen = false },
                )
            }

            AnimatedVisibility(
                visible = widgetsOpen,
                enter = fadeIn(tween((220 * motion).roundToInt())) +
                    slideInVertically(tween((280 * motion).roundToInt())) { it / 8 },
                exit = fadeOut(tween((200 * motion).roundToInt())) +
                    slideOutVertically(tween((240 * motion).roundToInt())) { it / 8 },
            ) {
                // Decided when the picker opens, so its title doesn't change while it closes.
                val forStack = remember { stackOntoId != null }
                WidgetPicker(
                    spanFor = { info ->
                        val (cw, ch) = cellSize()
                        defaultSpan(info, cw, ch, settings.gridColumns, settings.gridRows)
                    },
                    onPick = { info ->
                        val onto = stackOntoId
                        widgetsOpen = false
                        editMode = false
                        widgetBinder.add(info, target = onto)
                    },
                    onPickBuiltin = { kind ->
                        val onto = stackOntoId
                        widgetsOpen = false
                        editMode = false
                        if (onto != null) vm.stackBuiltin(onto, kind, ::reportStacked) else vm.addBuiltin(kind, widgetPage())
                    },
                    forStack = forStack,
                    toNewPage = widgetToNewPage,
                    onToNewPage = { widgetToNewPage = it },
                    onClose = { widgetsOpen = false },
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
                    initialTab = settingsTab,
                    settings = settings,
                    apps = apps,
                    onChange = vm::updateSettings,
                    actions = SettingsActions(
                        openWidgets = {
                            settingsOpen = false
                            widgetsOpen = true
                        },
                        resetLayout = vm::resetLayout,
                        clearSearchHistory = vm::clearSearchHistory,
                        backup = {
                            val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                            backupLauncher.launch("kirie-backup-$date.json")
                        },
                        restore = pickImport,
                        fillMostUsed = startMostUsed,
                    ),
                    onClose = { settingsOpen = false },
                )
            }

            mindfulKey?.let { key ->
                val app = appsByKey[key]
                if (app == null) {
                    LaunchedEffect(key) { mindfulKey = null }
                } else {
                    MindfulPause(
                        app = app,
                        opensToday = mindfulOpens,
                        seconds = settings.mindfulSeconds,
                        dailyLimit = settings.mindfulDailyLimit,
                        onOpen = {
                            mindfulKey = null
                            launchNow(app, Rect.Zero)
                        },
                        onCancel = { mindfulKey = null },
                    )
                }
            }

            editAppKey?.let { key ->
                val app = appsByKey[key]
                if (app == null) {
                    LaunchedEffect(key) { editAppKey = null }
                } else {
                    val packs by produceState(emptyList<IconPackInfo>()) {
                        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
                    }
                    EditAppDialog(
                        app = app,
                        current = overrides[key],
                        packs = packs,
                        loadPack = vm::iconPack,
                        onSave = { vm.setOverride(app, it) },
                        onDismiss = { editAppKey = null },
                    )
                }
            }

            drag.payload?.let { payload ->
                val actions = remember(payload, appsByKey, settings.lockLayout) {
                    dropActionsFor(payload, payload.appKey?.let { appsByKey[it] }, settings.lockLayout)
                }
                DropTargetBar(drag, actions, dropZones)
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                val removed = undoable
                // Just above the page dots: clear of the dock and the search bar.
                val windowHeight = LocalWindowInfo.current.containerSize.height
                val pillBottom = with(LocalDensity.current) {
                    if (gridBounds.isEmpty) 96.dp else (windowHeight - gridBounds.bottom).coerceAtLeast(0f).toDp() + 4.dp
                }
                UndoPill(
                    message = if (removed == null || drawerOpen || settingsOpen) null
                    else removedMessage(removed) { key -> appsByKey[key]?.label },
                    bottom = pillBottom,
                    onUndo = vm::undoRemove,
                )
            }

            DragOverlay(drag, settings, pagerState, pageMap, gridBounds, dockBounds, rtl, dropZones)
        }
      }
    }
}

/**
 * Where a drop lands. Icons land in the cell under the finger. Widgets keep the spot where
 * their outline is: their top-left corner, found from where the finger holds them.
 */
private fun dropTarget(
    payload: DragPayload,
    at: Offset,
    settings: LauncherSettings,
    page: Int,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
): Slot? {
    if (payload.icon != null || gridBounds.isEmpty) return slotAt(at, settings, page, gridBounds, dockBounds, rtl)
    val cellW = gridBounds.width / settings.gridColumns
    val cellH = gridBounds.height / settings.gridRows
    // Probe the centre of the widget's top-left cell (top-right in RTL).
    val left = at.x - payload.grab.x
    val probeX = if (rtl) left + payload.spanX * cellW - cellW / 2 else left + cellW / 2
    val probe = Offset(probeX, at.y - payload.grab.y + cellH / 2)
    val clamped = Offset(
        probe.x.coerceIn(gridBounds.left + 1f, gridBounds.right - 1f),
        probe.y.coerceIn(gridBounds.top + 1f, gridBounds.bottom - 1f),
    )
    return if (gridBounds.contains(at)) slotAt(clamped, settings, page, gridBounds, Rect.Zero, rtl) else null
}

/** Highlights where the dragged item will land and draws it under the finger. */
@Composable
private fun DragOverlay(
    drag: DragController,
    settings: LauncherSettings,
    pagerState: PagerState,
    pageMap: PageMap,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
    dropZones: DropZones,
) {
    val payload = drag.payload ?: return
    val density = LocalDensity.current
    // The finger moves every frame but the highlighted cell changes rarely: only recompose then.
    // (The floating icon follows the finger in its offset lambda, without recomposing.)
    val targetRect by remember(payload, settings, pageMap, gridBounds, dockBounds, rtl) {
        derivedStateOf {
            // Over a drop target at the top: no cell is highlighted.
            if (dropZones.hit(drag.position) != null) return@derivedStateOf null
            dropTarget(payload, drag.position, settings, pageMap.real(pagerState.currentPage), gridBounds, dockBounds, rtl)
                ?.let { slotRect(it, settings, gridBounds, dockBounds, rtl, payload.spanX, payload.spanY) }
        }
    }

    // The highlight glides from cell to cell instead of jumping, and appears where it first lands.
    val glide = remember(payload) { androidx.compose.animation.core.Animatable(Rect.Zero, Rect.VectorConverter) }
    LaunchedEffect(targetRect) {
        val t = targetRect ?: return@LaunchedEffect
        if (glide.value == Rect.Zero) glide.snapTo(t)
        else glide.animateTo(t, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 900f))
    }
    if (targetRect != null) {
        val inset = with(density) { 4.dp.toPx() }
        Box(
            Modifier
                .offset { glide.value.deflate(inset).let { IntOffset(it.left.roundToInt(), it.top.roundToInt()) } }
                .layout { measurable, _ ->
                    val r = glide.value.deflate(inset)
                    val w = r.width.roundToInt().coerceAtLeast(0)
                    val h = r.height.roundToInt().coerceAtLeast(0)
                    val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                    layout(w, h) { p.place(0, 0) }
                }
                .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
        )
    }

    // The picked-up icon lifts: it grows from its normal size to 115 % with a little spring.
    val lift = remember(payload) { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(payload) { lift.animateTo(1.15f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 600f)) }

    val icon = payload.icon
    if (icon != null) {
        val size = settings.iconSizeDp.dp
        val sizePx = with(density) { size.toPx() }
        Image(
            bitmap = icon,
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
                    scaleX = lift.value
                    scaleY = lift.value
                    shadowElevation = 12.dp.toPx() * (lift.value - 1f) / 0.15f
                    shape = RoundedCornerShape(30)
                    clip = false
                },
        )
    } else if (payload.preview != null) {
        // A widget: its own picture, held where the finger grabbed it.
        val preview = payload.preview
        val widgetLift = remember(payload) { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(payload) { widgetLift.animateTo(1.04f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 600f)) }
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (drag.position.x - payload.grab.x).roundToInt(),
                        (drag.position.y - payload.grab.y).roundToInt(),
                    )
                }
                .size(
                    with(density) { (gridBounds.width / settings.gridColumns * payload.spanX).toDp() },
                    with(density) { (gridBounds.height / settings.gridRows * payload.spanY).toDp() },
                )
                .graphicsLayer {
                    scaleX = widgetLift.value
                    scaleY = widgetLift.value
                }
                .drawBehind { drawLayer(preview) },
        )
    } else if (!gridBounds.isEmpty) {
        // A widget without a picture: a frosted outline of its size, held where the finger grabbed it.
        val w = gridBounds.width / settings.gridColumns * payload.spanX
        val h = gridBounds.height / settings.gridRows * payload.spanY
        with(density) {
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (drag.position.x - payload.grab.x).roundToInt(),
                            (drag.position.y - payload.grab.y).roundToInt(),
                        )
                    }
                    .size(w.toDp(), h.toDp())
                    .padding(4.dp)
                    .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp)),
            )
        }
    }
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
private fun slotRect(
    slot: Slot,
    settings: LauncherSettings,
    gridBounds: Rect,
    dockBounds: Rect,
    rtl: Boolean,
    spanX: Int = 1,
    spanY: Int = 1,
): Rect =
    when (slot) {
        is Slot.Dock -> {
            val w = dockBounds.width / settings.dockSlots
            val i = if (rtl) settings.dockSlots - 1 - slot.index else slot.index
            Rect(dockBounds.left + i * w, dockBounds.top, dockBounds.left + (i + 1) * w, dockBounds.bottom)
        }
        is Slot.Home -> {
            val w = gridBounds.width / settings.gridColumns
            val h = gridBounds.height / settings.gridRows
            // Widgets are pulled inside the grid when dropped near an edge; show the same.
            val sx = spanX.coerceAtMost(settings.gridColumns)
            val sy = spanY.coerceAtMost(settings.gridRows)
            val cx = slot.x.coerceAtMost(settings.gridColumns - sx)
            val cy = slot.y.coerceAtMost(settings.gridRows - sy)
            val x = if (rtl) settings.gridColumns - cx - sx else cx
            Rect(gridBounds.left + x * w, gridBounds.top + cy * h, gridBounds.left + (x + sx) * w, gridBounds.top + (cy + sy) * h)
        }
    }

/**
 * Measures the content (so it stays composed and laid out, ready to show) but only places it
 * when [placed] is true. Unplaced content draws nothing and gets no touches.
 */
private fun Modifier.placedOnlyIf(placed: Boolean): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        if (placed) placeable.place(0, 0)
    }
}

/** From this wallpaper dim (percent) on, Auto labels stay white even on a light wallpaper. */
private const val INK_LABEL_MAX_DIM = 40

/** Material 3 emphasized decelerate: for things arriving on screen. */
private val EmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Material 3 emphasized accelerate: for things leaving the screen. */
private val EmphasizedAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
