package dev.kirie.launcher.ui

import android.os.SystemClock
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.util.lerp
import dev.kirie.launcher.ui.common.ElasticOverscrollFactory
import android.net.Uri
import dev.kirie.launcher.data.BackupFile
import dev.kirie.launcher.data.BackupProblem
import dev.kirie.launcher.ui.common.LocalSettingsTheme
import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.DropResult
import dev.kirie.launcher.ImportPreview
import dev.kirie.launcher.LauncherViewModel
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.DrawerAnimation
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.HomeBarExtra
import dev.kirie.launcher.data.HomeBarTap
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.ReadyPage
import dev.kirie.launcher.data.ReadyPages
import dev.kirie.launcher.data.SmartSuggest
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.data.TodoList
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.data.isWidget
import dev.kirie.launcher.data.takesTone
import dev.kirie.launcher.gesture.NotchGestureService
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.AppMenuExtras
import dev.kirie.launcher.ui.common.DefaultHomeCard
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.UnrollShape
import dev.kirie.launcher.ui.common.WORK_SHOWS_MILLIS
import dev.kirie.launcher.ui.common.focusLayer
import dev.kirie.launcher.ui.common.outOfReach
import dev.kirie.launcher.ui.common.placedWhile
import dev.kirie.launcher.ui.common.swapped
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.common.focusRing
import dev.kirie.launcher.ui.common.isDrawer
import dev.kirie.launcher.ui.common.EditAppDialog
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.IconStyle
import dev.kirie.launcher.ui.common.Landing
import dev.kirie.launcher.ui.common.LocalAppMenuExtras
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.common.LocalLookTools
import dev.kirie.launcher.ui.common.MindfulPause
import dev.kirie.launcher.ui.common.homeLabelSize
import dev.kirie.launcher.ui.common.rememberDragTilt
import dev.kirie.launcher.ui.drawer.AppDrawer
import dev.kirie.launcher.ui.home.AppSuggestions
import dev.kirie.launcher.ui.home.BackupProblemDialog
import dev.kirie.launcher.ui.home.LocalAppSuggestions
import dev.kirie.launcher.ui.home.iconForHeight
import dev.kirie.launcher.ui.home.rememberFitted
import dev.kirie.launcher.ui.home.DrawerMotion
import dev.kirie.launcher.ui.home.LocalWidgetsLive
import dev.kirie.launcher.ui.home.DropAction
import dev.kirie.launcher.ui.home.DropTargetBar
import dev.kirie.launcher.ui.home.DropZones
import dev.kirie.launcher.ui.home.EditBar
import dev.kirie.launcher.ui.home.FolderPopup
import dev.kirie.launcher.ui.home.HomeCallbacks
import dev.kirie.launcher.ui.home.HomeEdit
import dev.kirie.launcher.ui.home.HomeMenuAction
import dev.kirie.launcher.ui.home.HomeScreen
import dev.kirie.launcher.ui.home.ImportPreviewDialog
import dev.kirie.launcher.ui.home.LoopWindow
import dev.kirie.launcher.ui.home.PageMap
import dev.kirie.launcher.ui.home.ReadyPagesSheet
import dev.kirie.launcher.ui.home.ReadyPicture
import dev.kirie.launcher.ui.home.ResizeState
import dev.kirie.launcher.ui.home.SwipeUpTarget
import dev.kirie.launcher.ui.home.LookPanel
import dev.kirie.launcher.ui.home.LookTab
import dev.kirie.launcher.ui.home.UndoPill
import dev.kirie.launcher.ui.home.WeatherPlaceDialog
import dev.kirie.launcher.ui.home.WidgetColourDialog
import dev.kirie.launcher.ui.home.catchable
import dev.kirie.launcher.ui.home.displayName
import dev.kirie.launcher.ui.home.dropActionsFor
import dev.kirie.launcher.ui.home.openWeather
import dev.kirie.launcher.ui.home.removedMessage
import dev.kirie.launcher.ui.settings.AppSwitchDialog
import dev.kirie.launcher.ui.settings.AppUsage
import dev.kirie.launcher.ui.settings.SettingsActions
import dev.kirie.launcher.ui.settings.SettingsPlace
import dev.kirie.launcher.ui.settings.SettingsScreen
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.isDark
import dev.kirie.launcher.ui.theme.useFont
import dev.kirie.launcher.ui.widgets.WidgetPicker
import dev.kirie.launcher.ui.widgets.defaultSpan
import dev.kirie.launcher.weather.WeatherRepository
import dev.kirie.launcher.widgets.KirieWidgetHost
import dev.kirie.launcher.widgets.WidgetBinder
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The card offering to make Kirie the default home app. */
class DefaultHomePrompt(val show: Boolean, val onSet: () -> Unit, val onLater: () -> Unit)

/**
 * Top of the UI: home screen, app drawer, open folder, widget picker and settings stacked in
 * one window, plus the floating item while something is being dragged.
 */
@Composable
fun LauncherRoot(vm: LauncherViewModel, widgetBinder: WidgetBinder, defaultHome: DefaultHomePrompt = DefaultHomePrompt(false, {}, {})) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    SideEffect { useFont(settings.font) }
    val apps by vm.apps.collectAsStateWithLifecycle()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val undoable by vm.undoable.collectAsStateWithLifecycle()
    val launchCounts by vm.launchCounts.collectAsStateWithLifecycle()
    val lastUsed by vm.lastUsed.collectAsStateWithLifecycle()
    val hourlyUse by vm.hourlyUse.collectAsStateWithLifecycle()
    val searchHistory by vm.searchHistory.collectAsStateWithLifecycle()

    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    // For the widgets that show apps. Hidden ones stay out of them, as they do of the drawer.
    val appsByPackage = remember(apps, settings.hiddenApps) {
        apps.filter { it.key !in settings.hiddenApps }.asReversed().associateBy { it.packageName }
    }
    // Only app icons whose app is installed are drawn; folders, widgets and shortcuts always are.
    val items: List<HomeItem> = remember(layout, appsByKey) {
        layout.items.filter {
            when (it) {
                is HomeItem.App -> it.appKey in appsByKey
                // At start-up the layout arrives before the apps: no empty plates until then.
                is HomeItem.Folder -> appsByKey.isNotEmpty()
                else -> true
            }
        }
    }

    val drag = remember { DragController() }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    // Long-press on the home screen: pages zoom out to cards (add, remove, pick the home page).
    var editMode by rememberSaveable { mutableStateOf(false) }
    // Settings opens where it was left; the Themes sheet's "More" opens Theme instead.
    val settingsPlace = remember { SettingsPlace(context) }
    var widgetsOpen by rememberSaveable { mutableStateOf(false) }
    // The widget or stack the picker is choosing for ("Add to stack"); null adds to a page.
    var stackOntoId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(widgetsOpen) { if (!widgetsOpen) stackOntoId = null }
    // The Themes sheet over the home screen, and the look from before it opened (for Undo).
    var lookOpen by rememberSaveable { mutableStateOf(false) }
    var lookTab by rememberSaveable { mutableStateOf(LookTab.THEMES) }
    LaunchedEffect(lookOpen) { if (!lookOpen) vm.lookBeforeThemes = null }
    // Whatever opens over home takes the sheet's place.
    LaunchedEffect(drawerOpen, editMode) { if (drawerOpen || editMode) lookOpen = false }
    // The sheet with ready-made pages, opened by edit mode's "+" card, and the one being looked at.
    var pagesOpen by rememberSaveable { mutableStateOf(false) }
    var readyPage by rememberSaveable { mutableStateOf(ReadyPage.OFFICE) }
    LaunchedEffect(editMode) { if (!editMode) pagesOpen = false }
    // The search bar's weather button before a place is chosen.
    var weatherPlaceOpen by remember { mutableStateOf(false) }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    // Where the open folder's icon is, so the folder grows out of it and shrinks back into it.
    var folderOrigin by remember { mutableStateOf<Offset?>(null) }
    var renamingFolder by remember { mutableStateOf(false) }
    // The folder whose "Add apps" list is showing.
    var addToFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    /** The widget whose colour is being chosen. */
    var colourOfId by rememberSaveable { mutableStateOf<String?>(null) }
    var resizeItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var editAppKey by rememberSaveable { mutableStateOf<String?>(null) }
    // The app waiting behind a mindful pause, and how often it was opened today.
    var mindfulKey by rememberSaveable { mutableStateOf<String?>(null) }
    var mindfulOpens by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // What went wrong with a backup, with the reason: shown on a sheet, since a toast is gone too soon.
    var backupProblem by remember { mutableStateOf<Pair<String, Throwable>?>(null) }
    // The backup button shows how far the file is, and where it went.
    var backupWork by remember { mutableStateOf(Work.IDLE) }
    var backupDone by remember { mutableStateOf("Backup saved") }
    val backupName = { "kirie-backup-${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())}.json" }
    val saveBackup = { uri: Uri? ->
        backupWork = Work.WORKING
        val began = SystemClock.uptimeMillis()
        vm.exportBackup(uri, backupName()) { result ->
            scope.launch {
                delay(began + WORK_SHOWS_MILLIS - SystemClock.uptimeMillis())
                result.onSuccess { saved ->
                    backupDone = if (saved == BackupFile.Saved.PICKED) "Backup saved" else "Saved in Downloads"
                    if (settingsOpen) {
                        backupWork = Work.DONE
                        delay(2_200)
                    } else {
                        // Settings was left meanwhile, so the button can't say it.
                        Toast.makeText(context, backupDone, Toast.LENGTH_LONG).show()
                    }
                }.onFailure { backupProblem = "The backup wasn't saved" to it }
                backupWork = Work.IDLE
            }
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupFile.MIME)) { uri ->
        if (uri != null) saveBackup(uri)
    }
    val startBackup = {
        try {
            backupLauncher.launch(backupName())
        } catch (e: ActivityNotFoundException) {
            // No file picker on this phone (it can be turned off): Downloads needs none.
            saveBackup(null)
        }
    }
    // Import: read the picked file, show what's in it, replace the home screen only on OK.
    var importPreview by remember { mutableStateOf<ImportPreview?>(null) }
    var importWork by remember { mutableStateOf(Work.IDLE) }
    val readPicked = { uri: Uri? ->
        if (uri != null) vm.readImport(uri) { result ->
            result.onSuccess { importPreview = it }.onFailure { backupProblem = "This file can't be imported" to it }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { readPicked(it) }
    // The phone's own file manager, for when Android's file picker is missing or turned off.
    val fileManager = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) readPicked(result.data?.data)
    }
    val pickImport = {
        try {
            restoreLauncher.launch(arrayOf("*/*"))
        } catch (e: ActivityNotFoundException) {
            val other = SystemActions.fileManagerIntent(context)
            if (other != null) fileManager.launch(other)
            else backupProblem = "No app to pick a file with" to BackupProblem("Turn on the Files app in your phone's settings, then try again.", e)
        }
    }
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
    val iconDress by vm.iconDress.collectAsStateWithLifecycle()
    // Labels and icons of shortcuts pinned on the home screen, reloaded when they change.
    val pinnedShortcuts by produceState(emptyMap<String, AppShortcut>(), layout.items.filterIsInstance<HomeItem.Shortcut>(), settings.iconShape, iconDress) {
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
            pagerState.animateScrollToPage(map.indexFor(page, pagerState.currentPage), animationSpec = PageTurn)
        }
    }

    /** Follows something that landed on [page] when another page is showing. */
    fun followTo(page: Int) {
        if (page != pageMapHolder.value.real(pagerState.currentPage)) showPage(page)
    }

    /** Binds a "tap to add" widget, with Android's question first if it has one. */
    fun setUpWidget(item: HomeItem.Widget) {
        val profiles = apps.map { it.user }.distinct().ifEmpty { listOf(android.os.Process.myUserHandle()) }
        val info = KirieWidgetHost.get(context).providerInfo(item.provider, profiles)
        if (info == null) Toast.makeText(context, "This widget's app isn't installed", Toast.LENGTH_SHORT).show()
        else widgetBinder.add(info, target = item.id)
    }

    fun addPage() {
        // Saved with the layout, so the empty page is still there after a restart.
        vm.addPage()
        showPage(usedPages)
    }

    // Drawn with this phone's apps and grid. Worked out only while the sheet is open.
    val readyPictures = remember(pagesOpen, apps, settings.gridColumns, settings.gridRows, settings.hiddenApps) {
        if (!pagesOpen) return@remember emptyList()
        val usable = vm.readyApps(apps, settings.hiddenApps, launchCounts)
        ReadyPage.entries.map { ReadyPicture(it, ReadyPages.build(it, usable, settings.gridColumns, settings.gridRows)) }
    }

    fun addReady(ready: ReadyPage) = vm.addReadyPage(ready) { page, toBind ->
        pagesOpen = false
        if (page == null) {
            Toast.makeText(context, "There can't be more pages than this", Toast.LENGTH_SHORT).show()
            return@addReadyPage
        }
        editMode = false
        showPage(page)
        // Android asks once whether Kirie may show another app's widget.
        if (toBind != null) setUpWidget(toBind)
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
        SystemActions.launch(context, app, bounds.takeIf { it != Rect.Zero }?.toAndroidRect(), rootView)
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
                    Toast.makeText(context, "Pick a folder or link in settings, More › Wallpaper, first", Toast.LENGTH_LONG).show()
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

    // A short note above the page dots, gone by itself.
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hint) {
        if (hint != null) {
            delay(3_500)
            hint = null
        }
    }

    fun reportStacked(ok: Boolean) {
        if (ok) hint = "Stacked. Swipe up on it for the next"
        else Toast.makeText(context, "That stack is full or gone", Toast.LENGTH_SHORT).show()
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
                vm.addWidget(id, KirieWidgetHost.providerName(info), sx, sy, widgetPage(), ::followTo)
            }
        }
    }

    val callbacks = remember(settings.lockLayout, settings.mindfulApps, overrides, appsByKey, pinnedShortcuts) {
        HomeCallbacks(
            swipeUpOn = { item ->
                val app = when (item) {
                    is HomeItem.App -> overrides[item.appKey]?.swipeUp?.let { appsByKey[it] }
                    is HomeItem.Folder -> if (item.swipeOpens) item.appKeys.firstNotNullOfOrNull { appsByKey[it] } else null
                    else -> null
                }
                app?.let { { openApp(it, Rect.Zero) } }
            },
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
            setUpWidget = ::setUpWidget,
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
                        add(IconMenuAction(if (item.swipeOpens) "Swipe up: do nothing" else "Swipe up: open first app") { vm.setFolderSwipe(item.id, !item.swipeOpens) })
                        if (!locked) add(IconMenuAction("Remove folder") { vm.remove(item) })
                    }
                    is HomeItem.Widget, is HomeItem.Builtin -> if (locked) emptyList() else buildList {
                        val pending = item is HomeItem.Widget && item.isPending
                        if (item is HomeItem.Builtin && item.kind.takesTone) {
                            add(IconMenuAction("Colour") { resizeItemId = null; colourOfId = item.id })
                        }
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
                            add(IconMenuAction("Take out of stack") { resizeItemId = null; vm.takeOutOfStack(item, ::followTo) })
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
    val dropHint: (DragPayload, Slot) -> DropPlan = remember(items, settings.gridColumns, settings.gridRows) {
        { payload, slot -> dropHintFor(HomeLayout(items), payload, slot, settings.gridColumns, settings.gridRows, appsByKey.keys) }
    }
    // An app that has not left the card of its open folder: it only changes places in there.
    fun overOpenFolder(payload: DragPayload): Boolean = when (val from = payload.source) {
        is DragSource.InFolder -> from.folderId == openFolderId
        is DragSource.InDrawerFolder -> drawerOpen
        else -> false
    }
    SideEffect {
        dropZones.bottom = if (gridBounds.isEmpty) Float.POSITIVE_INFINITY else gridBounds.top + gridBounds.height / settings.gridRows * 0.45f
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
            } else if (overOpenFolder(payload)) {
                // Let go over its open folder: it already has its new place there.
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
            } else {
                val target = dropTarget(payload, at, settings, pageMap.real(pagerState.currentPage), gridBounds, dockBounds, rtl)
                    ?.let { dropHint(payload, it).at ?: it }
                if (target is Slot.Home && target.page >= usedPages) pendingDropPage = target.page
                // A firm click when something lands; a "no" buzz when it's let go where it can't go.
                haptics.performHapticFeedback(
                    if (target != null) androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm
                    else androidx.compose.ui.hapticfeedback.HapticFeedbackType.Reject,
                )
                if (target != null) {
                    val from = (payload.source as? DragSource.Placed)?.let { layout.hostOf(it.itemId) }
                    // A widget's or folder's picture belongs to its page, so off that page there is nothing to glide.
                    val staysOnPage = target is Slot.Home && (from?.slot as? Slot.Home)?.page == target.page
                    if (payload.preview == null || staysOnPage) {
                        val plan = dropHint(payload, target)
                        drag.land(
                            Landing(
                                payload = payload,
                                slot = target,
                                to = slotRect(target, settings, gridBounds, dockBounds, rtl, payload.spanX, payload.spanY),
                                joins = plan.hint == DropHint.FOLDER,
                            ),
                        )
                    }
                    vm.drop(payload, target, ::followTo) { result ->
                        when (result) {
                            DropResult.NO_ROOM -> Toast.makeText(context, "Not enough free space there. Try another page", Toast.LENGTH_SHORT).show()
                            DropResult.STACKED -> reportStacked(true)
                            DropResult.DONE -> Unit
                        }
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
                // Nor under an open folder.
                drag.payload?.let(::overOpenFolder) == true || p.y !in b.top..b.bottom -> 0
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
                    if (jump) pagerState.scrollToPage(target) else pagerState.animateScrollToPage(target, animationSpec = PageTurn)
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
            if (drag.isDragging) {
                // What is being dragged stays where it was, and the page doesn't change under it.
                drag.cancel()
                drawerOpen = false
                openFolderId = null
            } else if (resizeItemId != null) {
                resizeItemId = null
            } else if (pagesOpen) {
                pagesOpen = false
            } else if (drawerOpen || settingsOpen || widgetsOpen || lookOpen || openFolderId != null) {
                drawerOpen = false
                settingsOpen = false
                widgetsOpen = false
                lookOpen = false
                openFolderId = null
            } else if (editMode) {
                editMode = false
            } else if (alreadyInFront && pageMapHolder.value.real(pagerState.currentPage) != currentHomePage) {
                pagerState.animateScrollToPage(pageMapHolder.value.indexFor(currentHomePage, pagerState.currentPage), animationSpec = PageTurn)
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
    BackHandler(enabled = lookOpen && !settingsOpen) { lookOpen = false }
    BackHandler(enabled = drawerOpen && !settingsOpen && !widgetsOpen) { drawerOpen = false }
    BackHandler(enabled = editMode && !drawerOpen && !settingsOpen && !widgetsOpen) { editMode = false }
    BackHandler(enabled = pagesOpen) { pagesOpen = false }
    // Anything else opening ends edit mode.
    LaunchedEffect(drawerOpen, settingsOpen, drag.isDragging) {
        if (drawerOpen || settingsOpen || drag.isDragging) editMode = false
    }
    BackHandler(enabled = openFolderId != null && !drawerOpen && !settingsOpen && !widgetsOpen) { openFolderId = null }
    // Before all of the others: what is being dragged goes back first.
    BackHandler(enabled = drag.isDragging) {
        drag.cancel()
        drawerOpen = false
        openFolderId = null
    }

    // Dark status/nav bar icons over Kirie's light paper, light icons over the wallpaper.
    val darkDrawer = settings.drawerBackground == DrawerBackground.INK || settings.drawerBackground == DrawerBackground.CLEAR
    // Settings covers the others and can have a theme of its own.
    val lightSurfaceShown = if (settingsOpen) !settings.settingsTheme.isDark()
    else ((drawerOpen && !darkDrawer) || widgetsOpen) && !isSystemInDarkTheme()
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
    val lightWallpaper = dev.kirie.launcher.system.rememberWallpaperWantsDarkText(settings.labelColor == LabelColor.AUTO || settings.iconLook.seeThrough) &&
        settings.wallpaperDim < INK_LABEL_MAX_DIM
    val darkLabels = lightWallpaper && settings.labelColor == LabelColor.AUTO
    LaunchedEffect(lightWallpaper) { vm.onWallpaperTone(lightWallpaper) }
    val iconStyle = remember(settings.labelColor, settings.notificationDots, Brand, notifications, settings.folderPreview, settings.folderFill, settings.iconShape, darkLabels) {
        IconStyle(
            labelFont = Brand,
            labelColor = when {
                settings.labelColor != LabelColor.AUTO -> Color(settings.labelColor.argb)
                darkLabels -> Color(LabelColor.INK.argb)
                else -> Color(LabelColor.WHITE.argb)
            },
            // A dark shadow under dark text only smudges it.
            labelShadow = !(settings.labelColor == LabelColor.AUTO && darkLabels),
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
                    Toast.makeText(context, "${shortcut.label} can't be opened. Its app may have removed it", Toast.LENGTH_SHORT).show()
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
    // These read this frame's state, so the remembered callbacks call the latest ones.
    val currentShowPage by rememberUpdatedState { page: Int -> showPage(page) }
    val currentUsedPages by rememberUpdatedState(usedPages)
    val homeEdit = remember(context) {
        HomeEdit(
            enter = { editMode = true },
            exit = { page ->
                editMode = false
                if (page >= 0) scope.launch {
                    snapshotFlow { pageMapHolder.value.plusPage }.first { !it }
                    pagerState.animateScrollToPage(pageMapHolder.value.indexFor(page, pagerState.currentPage), animationSpec = PageTurn)
                }
            },
            addPage = {
                pagesOpen = true
                // The "+" card can be tapped while it only peeks in from the side.
                scope.launch { pagerState.animateScrollToPage(pageMapHolder.value.count, animationSpec = PageTurn) }
            },
            setHomePage = { page -> vm.updateSettings { it.copy(homePage = page) } },
            removePage = { page ->
                // It can look empty and not be: icons of apps that are missing for now keep their place.
                if (vm.layout.value.items.any { (it.slot as? Slot.Home)?.page == page }) {
                    Toast.makeText(context, "This page still holds apps that aren't available right now", Toast.LENGTH_LONG).show()
                    return@HomeEdit
                }
                if (page >= currentUsedPages) addedPage = -1
                else vm.removePage(page)
                vm.updateSettings { s -> if (s.homePage > page) s.copy(homePage = s.homePage - 1) else if (s.homePage == page) s.copy(homePage = 0) else s }
            },
            movePage = { from, to ->
                vm.swapPages(from, to)
                currentShowPage(to)
            },
            tidyPage = vm::tidyPage,
        )
    }
    val editActions = remember(context) {
        listOf(
            HomeMenuAction("Look", Icons.Rounded.Palette) { editMode = false; lookOpen = true },
            HomeMenuAction("Widgets", Icons.Rounded.Widgets) { widgetsOpen = true },
            HomeMenuAction("Settings", Icons.Rounded.Settings) { editMode = false; settingsOpen = true },
        )
    }
    val resizing = remember(resizeItemId) {
        ResizeState(
            itemId = resizeItemId,
            resize = { id, x, y, sx, sy, result -> vm.resizeTo(id, x, y, sx, sy, result) },
            dismiss = { resizeItemId = null },
        )
    }

    // For the Suggested apps widget: what isn't on the home screen already, and isn't hidden.
    val suggestions = remember(apps, layout.items, settings.hiddenApps, launchCounts, lastUsed, hourlyUse) {
        val placed = layout.items.flatMapTo(HashSet()) { item ->
            when (item) {
                is HomeItem.App -> listOf(item.appKey)
                is HomeItem.Folder -> item.appKeys
                else -> emptyList()
            }
        }
        val free = apps.filter { it.key !in placed && it.key !in settings.hiddenApps }
        AppSuggestions(
            version = free.map { it.key },
            pick = { hour, count ->
                val best = SmartSuggest.rank(free, { it.key }, hourlyUse, launchCounts, lastUsed, hour, System.currentTimeMillis(), count)
                // A new phone has no habits yet: the rest is filled up with the other apps.
                (best + free.filter { it !in best }).take(count)
            },
            open = ::openApp,
        )
    }
    val motion = settings.animationSpeed.factor
    // As this screen can show them: what the home screen, the folders and the drawer are drawn with.
    val fitted = rememberFitted(settings)
    val screenDensity = LocalDensity.current
    val elastic = remember(screenDensity) { ElasticOverscrollFactory(screenDensity) }
    KirieTheme(settings.accent) {
      CompositionLocalProvider(LocalIconStyle provides iconStyle, LocalAppMenuExtras provides menuExtras, LocalAppsByPackage provides appsByPackage, LocalAppSuggestions provides suggestions, LocalSettingsTheme provides settings.settingsTheme, LocalOverscrollFactory provides elastic, LocalLookTools provides vm.lookTools) {
        Box(Modifier.fillMaxSize().focusRing()) {
            // The drawer moves with the finger on a swipe up and on a spring otherwise. Nothing here
            // reads its progress while composing, only graphics layers do.
            val drawer = remember { DrawerMotion(drawerOpen, scope) { drawerOpen = it } }
            val windowHeight = LocalWindowInfo.current.containerSize.height
            val density = LocalDensity.current
            val drawerTravel = if (settings.drawerAnimation == DrawerAnimation.SLIDE) 1f else RISE_TRAVEL
            SideEffect {
                drawer.travel = (windowHeight * drawerTravel).coerceAtLeast(1f)
                drawer.fling = with(density) { 250.dp.toPx() }
                drawer.pace = motion
            }
            LaunchedEffect(drawerOpen) { drawer.settle(drawerOpen) }
            val mayPullDrawer by rememberUpdatedState {
                settings.swipeUpAction == GestureAction.OPEN_DRAWER && !drag.isDragging && !editMode && !lookOpen && resizeItemId == null
            }
            val swipeUp = remember(drawer) { SwipeUpTarget(drawer) { mayPullDrawer() } }
            // Where the home search bar is, while the drawer opens out of it and rolls back into it.
            var unrollFrom by remember { mutableStateOf<Rect?>(null) }
            LaunchedEffect(drawer) {
                snapshotFlow { drawerOpen || drawer.progress > 0f }.collect { up -> if (!up) unrollFrom = null }
            }

            // An open folder stays composed (invisible) while an app dragged out of it is in flight.
            val draggingFromFolder = drag.payload?.source is DragSource.InFolder
            // Up until the app leaves the card: over it, it changes places with the others.
            val folderUp = openFolderId != null
            val folderProgress by animateFloatAsState(
                targetValue = if (folderUp) 1f else 0f,
                // Opens with a little life; closing never swings back past shut.
                animationSpec = if (folderUp) paced(0.78f, 420f, motion) else paced(1f, 700f, motion),
                label = "folder",
            )
            val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val homeBlurPx = with(density) { 14.dp.toPx() }

            // The home screen fades out under the open drawer, so a see-through card shows only
            // the (blurred) wallpaper, never icons and widgets behind the apps. It also sinks back
            // a little, so the drawer reads as a layer in front of it rather than a swap. Behind an
            // open folder it goes out of focus (the folder's own dim does the job before Android 12).
            val settingsFocus = remember { FocusRequester() }
            val widgetsFocus = remember { FocusRequester() }
            val drawerFocus = remember { FocusRequester() }
            val folderFocus = remember { FocusRequester() }
            val pagesFocus = remember { FocusRequester() }
            val inFront = when {
                settingsOpen -> settingsFocus
                widgetsOpen -> widgetsFocus
                drawerOpen -> drawerFocus
                pagesOpen -> pagesFocus
                else -> folderFocus
            }
            val homeCovered = settingsOpen || widgetsOpen || drawerOpen || pagesOpen || openFolderId != null
            Box(
                Modifier
                    .fillMaxSize()
                    // TalkBack and a keyboard reach only what is on top, not home behind it.
                    .outOfReach(homeCovered, inFront)
                    .graphicsLayer {
                        val p = drawer.progress
                        // Gone before the drawer is half way, so the two never read as a jumble.
                        alpha = (1f - p * 2f).coerceAtLeast(0f)
                        val scale = 1f - 0.08f * p
                        scaleX = scale
                        scaleY = scale
                        val blur = if (canBlur) homeBlurPx * folderProgress.coerceIn(0f, 1f) else 0f
                        renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                    },
            ) {
                // Readability over the wallpaper: an even dim.
                if (settings.wallpaperDim > 0) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.wallpaperDim / 100f)))
                }
                // Clocks and progress lines rest while a page swipes or something covers home.
                val widgetsLive = remember(pagerState, drawer) {
                    { !pagerState.isScrollInProgress && drawer.progress == 0f && !settingsOpen && !widgetsOpen }
                }
                CompositionLocalProvider(LocalWidgetsLive provides widgetsLive) {
                    HomeScreen(
                        items = items,
                        appsByKey = appsByKey,
                        settings = fitted,
                        pagerState = pagerState,
                        pageMap = pageMap,
                        loopWindow = loopWindow,
                        drag = drag,
                        // Not while the layout and the apps are still being read, or it flashes at every start.
                        showEmptyHint = layout.initialized && apps.isNotEmpty() && items.none { it.slot is Slot.Home } && !drag.isDragging,
                        callbacks = callbacks,
                        editMode = editMode,
                        homeEdit = homeEdit,
                        tidiedPage = vm.tidied?.takeIf { it.after == layout.items }?.page,
                        readyPage = if (pagesOpen) readyPictures.firstOrNull { it.page == readyPage } else null,
                        homePage = settings.homePage,
                        // Not while the drawer moves: home shrinks with it, and its real places don't change.
                        onGridBounds = { if (drawer.progress == 0f) gridBounds = it },
                        onDockBounds = { if (drawer.progress == 0f) dockBounds = it },
                        onGesture = { g -> if (!drag.isDragging && !editMode) runGesture(g, actionFor(g)) },
                        swipeUp = swipeUp,
                        onDoubleTap = { if (!drag.isDragging && !editMode) runGesture(Gesture.DOUBLE_TAP, settings.doubleTapAction) },
                        // One bar, not two: it gives way to the field that comes out of it.
                        barAlpha = { if (unrollFrom == null) 1f else 1f - swapped(drawer.progress) },
                        onSearch = { bar ->
                            val from = bar.takeIf { it != Rect.Zero }?.toAndroidRect()
                            val opened = when (settings.homeBarTap) {
                                HomeBarTap.GOOGLE_APP -> SystemActions.openGoogleSearch(context, from, rootView)
                                HomeBarTap.BROWSER -> SystemActions.openBrowserSearch(context, settings.webEngine, from, rootView)
                                HomeBarTap.KIRIE -> false
                            }
                            // Kirie's own search is also the fallback when the chosen app is missing.
                            if (!opened) {
                                if (drawer.progress == 0f && bar != Rect.Zero) unrollFrom = bar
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
            }

            if (weatherPlaceOpen) WeatherPlaceDialog { weatherPlaceOpen = false }

            // Both are asked from settings, so they look like it.
            KirieSettingsTheme(settings.settingsTheme) {
                importPreview?.let { preview ->
                    ImportPreviewDialog(
                        preview = preview,
                        work = importWork,
                        onConfirm = {
                            importWork = Work.WORKING
                            val began = SystemClock.uptimeMillis()
                            vm.applyImport(preview) {
                                scope.launch {
                                    delay(began + WORK_SHOWS_MILLIS - SystemClock.uptimeMillis())
                                    importWork = Work.DONE
                                    // Long enough to see the tick, then the new home screen says the rest.
                                    delay(700)
                                    importPreview = null
                                    importWork = Work.IDLE
                                    settingsOpen = false
                                }
                            }
                        },
                        // Once it has begun there is nothing left to cancel.
                        onDismiss = { if (importWork == Work.IDLE) importPreview = null },
                    )
                }
                backupProblem?.let { (title, error) -> BackupProblemDialog(title, error) { backupProblem = null } }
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

            // Only "is it showing at all" is read here; the animated value itself is read in the
            // graphics layer below, so the animation redraws without recomposing this screen.
            val folderShowing by remember { derivedStateOf { folderProgress > 0f } }
            // Remembered while it closes, so the card can shrink back into its icon.
            var lastFolderId by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(openFolderId) { openFolderId?.let { lastFolderId = it } }
            val closingFolder = if (folderShowing) lastFolderId?.let { layout.byId(it) as? HomeItem.Folder } else null
            val shownFolder = openFolder ?: (drag.payload?.source as? DragSource.InFolder)?.let { src -> layout.byId(src.folderId) as? HomeItem.Folder } ?: closingFolder
            if (shownFolder != null && (folderShowing || draggingFromFolder)) {
                FolderPopup(
                    folder = shownFolder,
                    apps = shownFolder.appKeys.mapNotNull { appsByKey[it] },
                    settings = fitted,
                    drag = drag,
                    onOpenApp = { app, bounds ->
                        openApp(app, bounds)
                        openFolderId = null
                    },
                    menuFor = { app ->
                        appMenu(
                            app,
                            if (settings.lockLayout) emptyList()
                            else listOf(IconMenuAction("Remove from folder") {
                                vm.removeFromFolder(shownFolder.id, app.key) { page ->
                                    // The folder stays open over the home screen, so say where the icon went.
                                    if (page != pageMapHolder.value.real(pagerState.currentPage)) {
                                        Toast.makeText(context, "${app.label} is on page ${page + 1}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }),
                        )
                    },
                    onRename = { vm.renameFolder(shownFolder.id, it) },
                    onDragStarted = { openFolderId = null },
                    onDismiss = { openFolderId = null },
                    modifier = Modifier.focusLayer(folderFocus).graphicsLayer { alpha = folderProgress.coerceIn(0f, 1f) },
                    startRenaming = renamingFolder,
                    onAddApps = if (settings.lockLayout) null else ({ addToFolderId = shownFolder.id }),
                    origin = folderOrigin,
                    // The card fades where it is while one of its apps is dragged: shrinking would bend
                    // the finger's movement, which is measured inside it.
                    progress = { if (draggingFromFolder) 1f else folderProgress },
                    // Kept while one of its apps is dragged: taking a touch handler away from around
                    // the finger would cancel the drag.
                    interactive = openFolder != null || draggingFromFolder,
                    onReorder = { app, there -> vm.moveInFolder(shownFolder.id, app, there) },
                )
            }
            colourOfId?.let { id ->
                val widget = (layout.hostOf(id).let { if (it is HomeItem.Stack) it.widgets.firstOrNull { w -> w.id == id } else it }) as? HomeItem.Builtin
                if (widget != null) WidgetColourDialog(widget.tone, onPick = { vm.setWidgetTone(id, it) }) { colourOfId = null }
            }
            (addToFolderId?.let { layout.byId(it) } as? HomeItem.Folder)?.let { folder ->
                // The list is fixed when it opens, so an app switched on doesn't vanish from it.
                val candidates = remember(folder.id, apps) {
                    apps.filter { it.key !in folder.appKeys && it.key !in settings.hiddenApps }
                }
                AppSwitchDialog(
                    title = "Add to ${folder.displayName()}",
                    apps = candidates,
                    chosen = folder.appKeys.toSet(),
                    onText = "In this folder",
                    offText = "Not in this folder",
                    onToggle = { app, inside -> vm.setInFolder(folder.id, app.key, inside) },
                    onDismiss = { addToFolderId = null },
                )
            }

            EditBar(
                visible = editMode && !pagesOpen,
                actions = editActions,
                motion = motion,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // The drawer stays composed (invisible) while an icon dragged out of it is in flight,
            // otherwise the drag gesture that started inside it would be cancelled.
            // It is also composed ahead of time, hidden, shortly after start-up: building the
            // whole drawer in the first frame of its open animation was the launcher's worst stutter.
            val draggingFromDrawer = drag.payload?.source.isDrawer
            val drawerAnimation = settings.drawerAnimation
            // It fades out before it arrives: from then on, touches belong to the home screen.
            val drawerSeenFrom = if (drawerAnimation == DrawerAnimation.SLIDE || unrollFrom != null) 0.01f else DRAWER_FADE_FROM
            val drawerShowing by remember(drawerSeenFrom) { derivedStateOf { drawer.progress > drawerSeenFrom } }
            // Blur the wallpaper behind a see-through drawer, an open folder and edit mode's pages,
            // following their animations. Set straight on the window from a flow, so the root
            // doesn't recompose per frame.
            val blurDrawer by rememberUpdatedState(settings.drawerBackground != DrawerBackground.PAPER)
            val editBlur = animateFloatAsState(if (editMode) 0.75f else 0f, KirieMotion.effects(), label = "editBlur")
            val blurMaxPx = with(density) { 28.dp.toPx() }
            LaunchedEffect(blurMaxPx) {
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
                snapshotFlow {
                    val behindDrawer = if (blurDrawer) drawer.progress else 0f
                    (maxOf(behindDrawer, folderProgress, editBlur.value).coerceIn(0f, 1f) * 4).roundToInt()
                }.collect { step -> setBlur((blurMaxPx * step / 4).roundToInt()) }
            }
            var drawerReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                // Let the home screen's first frames go out first.
                delay(400)
                drawerReady = true
            }
            val todoWidget = remember(items) {
                items.flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }
                    .firstOrNull { it is HomeItem.Builtin && it.kind == KirieWidget.TODO }?.id
            }
            val drawerVisible = drawerOpen || drawerShowing || draggingFromDrawer
            if (drawerReady || drawerVisible) {
                AppDrawer(
                    shown = drawerVisible,
                    apps = apps,
                    query = query,
                    onQueryChange = { query = it },
                    settings = fitted,
                    launchCounts = launchCounts,
                    lastUsed = lastUsed,
                    hourlyUse = hourlyUse,
                    history = searchHistory,
                    searchShortcuts = { q -> vm.shortcuts.search(q, settings.hiddenApps.map { it.substringBefore('/') }.toSet()) },
                    onOpenShortcut = { menuExtras.openShortcut(it); drawerOpen = false },
                    onSearchUsed = vm::recordSearch,
                    onClearHistory = vm::clearSearchHistory,
                    focusSearch = drawerOpen && (drawerForSearch || settings.autoOpenKeyboard && settings.searchBarPosition != SearchBarPosition.HIDDEN),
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
                    onAddTodo = todoWidget?.let { id ->
                        { text ->
                            val list = TodoList.decode(WidgetStore.get(context, id))
                            val next = list.add(text)
                            WidgetStore.set(context, id, next.encode())
                            Toast.makeText(context, if (next === list) "Your to-do list is full" else "Added to your to-do list", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSettingsChange = vm::updateSettings,
                    unrollFrom = unrollFrom,
                    openness = { drawer.progress },
                    modifier = Modifier
                        .placedWhile(drawerVisible)
                        .focusLayer(drawerFocus)
                        // Outside the layer below, whose own movement would bend the finger's.
                        .catchable(drawer) { drawer.catchable && !drag.isDragging }
                        .graphicsLayer {
                            val p = drawer.progress
                            val bar = unrollFrom
                            if (bar != null) {
                                alpha = swapped(p)
                                if (p < 1f) {
                                    shape = UnrollShape(bar, p)
                                    clip = true
                                }
                                return@graphicsLayer
                            }
                            // Clear of the home screen, which fades out over the first half.
                            val fade = ((p - DRAWER_FADE_FROM) / 0.5f).coerceIn(0f, 1f)
                            when (drawerAnimation) {
                                DrawerAnimation.RISE -> {
                                    alpha = fade
                                    translationY = (1f - p) * size.height * RISE_TRAVEL
                                }
                                DrawerAnimation.SLIDE -> translationY = (1f - p) * size.height
                                DrawerAnimation.FADE -> alpha = fade
                                DrawerAnimation.ZOOM -> {
                                    alpha = fade
                                    val scale = 0.86f + 0.14f * p
                                    scaleX = scale
                                    scaleY = scale
                                }
                            }
                        },
                )
            }

            AnimatedVisibility(
                visible = lookOpen && !settingsOpen,
                enter = fadeIn(paced(1f, 700f, motion)) + slideInVertically(paced(1f, 420f, motion)) { it },
                exit = fadeOut(paced(1f, 700f, motion)) + slideOutVertically(paced(1f, 700f, motion)) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                LookPanel(
                    settings = settings,
                    apps = apps,
                    tab = lookTab,
                    onTab = { lookTab = it },
                    onChange = { change ->
                        if (vm.lookBeforeThemes == null) vm.lookBeforeThemes = settings
                        vm.updateSettings(change)
                    },
                    canUndo = vm.lookBeforeThemes?.let { ThemePreset.lookOf(it, settings) != settings } == true,
                    onUndo = {
                        val before = vm.lookBeforeThemes
                        if (before != null) vm.updateSettings { ThemePreset.lookOf(before, it) }
                        vm.lookBeforeThemes = null
                    },
                    onClose = { lookOpen = false },
                )
            }

            AnimatedVisibility(
                visible = pagesOpen,
                enter = fadeIn(paced(1f, 700f, motion)) + slideInVertically(paced(1f, 420f, motion)) { it },
                exit = fadeOut(paced(1f, 700f, motion)) + slideOutVertically(paced(1f, 700f, motion)) { it },
                modifier = Modifier.align(Alignment.BottomCenter).focusLayer(pagesFocus),
            ) {
                // Kept as they were while the sheet leaves.
                val pictures = remember { mutableStateOf(readyPictures) }
                if (readyPictures.isNotEmpty()) pictures.value = readyPictures
                ReadyPagesSheet(
                    settings = settings,
                    pictures = pictures.value,
                    appsByKey = appsByKey,
                    selected = readyPage,
                    onSelect = { readyPage = it },
                    onAdd = ::addReady,
                    onEmpty = {
                        pagesOpen = false
                        addPage()
                    },
                    onClose = { pagesOpen = false },
                )
            }

            AnimatedVisibility(
                visible = widgetsOpen,
                enter = fadeIn(paced(1f, 700f, motion)) + slideInVertically(paced(1f, 420f, motion)) { it / 8 },
                exit = fadeOut(paced(1f, 700f, motion)) + slideOutVertically(paced(1f, 700f, motion)) { it / 8 },
                modifier = Modifier.focusLayer(widgetsFocus),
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
                        if (onto != null) vm.stackBuiltin(onto, kind, ::reportStacked) else vm.addBuiltin(kind, widgetPage(), ::followTo)
                    },
                    forStack = forStack,
                    toNewPage = widgetToNewPage,
                    onToNewPage = { widgetToNewPage = it },
                    onClose = { widgetsOpen = false },
                )
            }

            AnimatedVisibility(
                visible = settingsOpen,
                enter = fadeIn(paced(1f, 700f, motion)) + slideInVertically(paced(1f, 420f, motion)) { it / 8 },
                exit = fadeOut(paced(1f, 700f, motion)) + slideOutVertically(paced(1f, 700f, motion)) { it / 8 },
                modifier = Modifier.focusLayer(settingsFocus),
            ) {
                SettingsScreen(
                    place = settingsPlace,
                    settings = settings,
                    apps = apps,
                    usage = remember(launchCounts, lastUsed) { AppUsage(launchCounts, lastUsed) },
                    onChange = vm::updateSettings,
                    actions = SettingsActions(
                        openWidgets = {
                            settingsOpen = false
                            widgetsOpen = true
                        },
                        openLook = { tab ->
                            settingsOpen = false
                            lookTab = tab
                            lookOpen = true
                        },
                        resetLayout = vm::resetLayout,
                        clearSearchHistory = vm::clearSearchHistory,
                        backup = startBackup,
                        backupWork = backupWork,
                        backupDone = backupDone,
                        restore = pickImport,
                        fillMostUsed = startMostUsed,
                    ),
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
                        apps = apps,
                        styled = settings.iconLook != IconLook.COLOUR,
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
                val added = vm.readyAdded
                // Just above the page dots: clear of the dock and the search bar.
                val pillBottom = with(density) {
                    if (gridBounds.isEmpty) 96.dp else (windowHeight - gridBounds.bottom).coerceAtLeast(0f).toDp() + 4.dp
                }
                UndoPill(
                    message = if (drawerOpen || settingsOpen) null
                    else removed?.let { removedMessage(it) { key -> appsByKey[key]?.label } } ?: added?.let { "${it.page.title} page added" } ?: hint,
                    bottom = pillBottom,
                    onUndo = when {
                        removed != null -> ({ vm.undoRemove(::followTo) })
                        added != null -> vm::undoReadyPage
                        else -> null
                    },
                )
            }

            // Placed in window coordinates, which count from the left in every language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize()) {
                    DragOverlay(drag, fitted, pagerState, pageMap, gridBounds, dockBounds, rtl, dropZones, dropHint, ::overOpenFolder)
                }
            }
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
    return if (at.y >= gridBounds.top && at.y < gridBounds.bottom) slotAt(clamped, settings, page, gridBounds, Rect.Zero, rtl) else null
}

/** What letting go at a spot does: put the item there, or add it to the widget or icon that is there. */
private enum class DropHint { PLACE, STACK, FOLDER }

/**
 * A [hint], and for a stack the widget it joins, which can be bigger than the one dragged. [at] is set
 * when the item goes somewhere else than right under the finger.
 */
private data class DropPlan(val hint: DropHint, val onto: HomeItem? = null, val at: Slot? = null)

private fun dropHintFor(layout: HomeLayout, payload: DragPayload, slot: Slot, columns: Int, rows: Int, liveKeys: Set<String>): DropPlan {
    val moved = (payload.source as? DragSource.Placed)?.let { layout.hostOf(it.itemId) }
    if (moved != null && moved.isWidget) {
        val onto = LayoutOps.stackTarget(layout, moved.id, slot, columns, rows, liveKeys)
        // A full stack takes no more, so it doesn't invite any.
        return if (onto != null && LayoutOps.stack(layout, onto.id, moved) != null) DropPlan(DropHint.STACK, onto) else DropPlan(DropHint.PLACE)
    }
    val under = LayoutOps.occupant(layout, slot, liveKeys, ignoreId = moved?.id)
    // An icon can't share a widget's cells: it goes to the free cell nearest to the finger.
    if (payload.icon != null && slot is Slot.Home && under != null && under.isWidget && (moved == null || under.spanX * under.spanY > 1)) {
        return DropPlan(DropHint.PLACE, at = LayoutOps.nearestFreeCell(layout, slot, columns, rows, liveKeys, ignoreId = moved?.id))
    }
    if (payload.appKey == null) return DropPlan(DropHint.PLACE)
    return DropPlan(if (under is HomeItem.App || under is HomeItem.Folder) DropHint.FOLDER else DropHint.PLACE)
}

/** Where the dragged item will land. */
private data class DropSpot(val rect: Rect, val hint: DropHint)

/** Highlights where the dragged item will land and draws it under the finger, then on its way there. */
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
    dropHint: (DragPayload, Slot) -> DropPlan,
    /** An open folder is in front of the home screen, so nothing lands there. */
    overFolder: (DragPayload) -> Boolean,
) {
    val payload = drag.payload
    if (payload != null) {
        // The finger moves every frame but the highlighted cell changes rarely: only recompose then.
        // (The floating icon follows the finger in its offset lambda, without recomposing.)
        val spot by remember(payload, settings, pageMap, gridBounds, dockBounds, rtl, dropHint) {
            derivedStateOf {
                // Over a drop target at the top: no cell is highlighted.
                if (overFolder(payload) || dropZones.hit(drag.position) != null) return@derivedStateOf null
                dropTarget(payload, drag.position, settings, pageMap.real(pagerState.currentPage), gridBounds, dockBounds, rtl)?.let {
                    val plan = dropHint(payload, it)
                    val onto = plan.onto
                    DropSpot(
                        slotRect(onto?.slot ?: plan.at ?: it, settings, gridBounds, dockBounds, rtl, onto?.spanX ?: payload.spanX, onto?.spanY ?: payload.spanY),
                        plan.hint,
                    )
                }
            }
        }
        DropHighlight(payload, spot, gridBounds)
    }
    val carried = payload ?: drag.landing?.payload ?: return
    DraggedItem(carried, drag, settings, gridBounds)
}

/** The spot under the dragged item. It glides from cell to cell, and says "Stack" over a widget that takes it in. */
@Composable
private fun DropHighlight(payload: DragPayload, spot: DropSpot?, gridBounds: Rect) {
    val glide = remember(payload) { Animatable(Rect.Zero, Rect.VectorConverter) }
    LaunchedEffect(spot?.rect) {
        val t = spot?.rect ?: return@LaunchedEffect
        if (glide.value == Rect.Zero) glide.snapTo(t) else glide.animateTo(t, KirieMotion.quick())
    }
    if (spot == null) return
    val colors = KirieTheme.colors
    val stacks = spot.hint == DropHint.STACK
    val fill = animateColorAsState(
        when (spot.hint) {
            DropHint.PLACE -> lerp(Color.White, colors.accent, 0.35f).copy(alpha = 0.32f)
            DropHint.FOLDER -> lerp(Color.White, colors.accent, 0.35f).copy(alpha = 0.55f)
            DropHint.STACK -> colors.accent.copy(alpha = 0.5f)
        },
        KirieMotion.effects(),
        label = "dropSpot",
    )
    val inset = with(LocalDensity.current) { 4.dp.toPx() }
    Box(
        Modifier
            .offset { glide.value.deflate(inset).let { IntOffset(it.left.roundToInt(), it.top.roundToInt()) } }
            .layout { measurable, _ ->
                val r = glide.value.deflate(inset)
                val w = r.width.roundToInt().coerceAtLeast(0)
                val h = r.height.roundToInt().coerceAtLeast(0)
                val p = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { p.place(0, 0) }
            }
            .drawBehind { drawRoundRect(fill.value, cornerRadius = CornerRadius(24.dp.toPx())) },
    )
    if (stacks) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                // Over the dragged widget, which would hide it.
                .zIndex(1f)
                .layout { measurable, _ ->
                    val p = measurable.measure(Constraints())
                    layout(p.width, p.height) {
                        val r = glide.value
                        // Under a widget in the top row, where the drop targets are above it.
                        val y = if (r.top < gridBounds.top + p.height * 1.5f) r.bottom else r.top
                        p.place((r.center.x - p.width / 2).roundToInt(), (y - p.height / 2).roundToInt())
                    }
                }
                .shadow(8.dp, KirieShapes.Pill)
                .background(colors.accent, KirieShapes.Pill)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Icon(Icons.Rounded.Layers, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(20.dp))
            Text(
                "Stack",
                maxLines = 1,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onAccent),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/**
 * The picture of the item being dragged. Picking it up lifts it a little; once let go it glides
 * from the finger to its place (the item itself stays hidden until then, see [Landing]), or
 * shrinks into the icon or folder it was dropped on.
 */
@Composable
private fun DraggedItem(payload: DragPayload, drag: DragController, settings: LauncherSettings, gridBounds: Rect) {
    val density = LocalDensity.current
    val landing = drag.landing
    val asIcon = payload.icon != null
    val lift = remember(payload) { Animatable(1f) }
    LaunchedEffect(payload) { lift.animateTo(if (asIcon) 1.15f else 1.04f, KirieMotion.quick()) }
    val glide = remember(payload) { Animatable(0f) }
    LaunchedEffect(landing) {
        if (landing == null) return@LaunchedEffect
        glide.animateTo(1f, KirieMotion.spatial())
        drag.landed()
    }

    // The wider a widget is, the further its ends would swing.
    val tilt = rememberDragTilt(drag, payload, most = if (asIcon) 14f else 10f / payload.spanX.coerceAtLeast(2))

    // As large as it is on the page.
    val cellIcon = with(density) {
        val label = if (settings.showHomeLabels) homeLabelSize(settings.labelSize.sp.sp).toDp() * 1.3f else 0.dp
        if (gridBounds.isEmpty) settings.iconSizeDp.dp else iconForHeight(settings.iconSizeDp.dp, (gridBounds.height / settings.gridRows).toDp(), label)
    }
    val size = if (asIcon) DpSize(cellIcon, cellIcon) else with(density) {
        DpSize(
            (gridBounds.width / settings.gridColumns * payload.spanX).toDp(),
            (gridBounds.height / settings.gridRows * payload.spanY).toDp(),
        )
    }
    // Held where the finger grabbed it; an icon by its middle.
    val hold = if (asIcon) with(density) { (cellIcon / 2).toPx() }.let { Offset(it, it) } else payload.grab
    // An icon rests a little above the middle of its cell when there is a name under it.
    val labelled = landing != null && (if (landing.slot is Slot.Dock) settings.showDockLabels else settings.showHomeLabels)
    val labelRoom = if (labelled) with(density) { 2.dp.toPx() + homeLabelSize(settings.labelSize.sp.sp).toPx() * 0.6f } else 0f
    val rest = when {
        landing == null -> Offset.Zero
        asIcon -> landing.to.center - hold - Offset(0f, labelRoom)
        else -> landing.to.topLeft
    }
    val moving = Modifier
        .offset {
            val held = drag.position - hold
            val at = if (landing == null) held else lerp(held, rest, glide.value)
            IntOffset(at.x.roundToInt(), at.y.roundToInt())
        }
        .size(size)
        .graphicsLayer {
            val t = glide.value
            val scale = lift.value + ((if (landing?.joins == true) 0.4f else 1f) - lift.value) * t
            scaleX = scale
            scaleY = scale
            rotationZ = tilt.floatValue * (1f - t).coerceIn(0f, 1f)
            // It hangs from the finger, and lands round its own middle.
            if (!asIcon && !this.size.isEmpty()) {
                transformOrigin = TransformOrigin(
                    lerp((payload.grab.x / this.size.width).coerceIn(0f, 1f), 0.5f, t.coerceIn(0f, 1f)),
                    lerp((payload.grab.y / this.size.height).coerceIn(0f, 1f), 0.5f, t.coerceIn(0f, 1f)),
                )
            }
            if (landing?.joins == true) alpha = (1f - t * t).coerceIn(0f, 1f)
            if (asIcon) {
                shadowElevation = 12.dp.toPx() * ((lift.value - 1f) / 0.15f * (1f - t)).coerceIn(0f, 1f)
                shape = RoundedCornerShape(30)
                clip = false
            }
        }
    val preview = payload.preview
    when {
        preview != null -> Box(moving.drawBehind { drawLayer(preview) })
        payload.icon != null -> Image(payload.icon, contentDescription = null, modifier = moving)
        // A widget without a picture: a plain block of its size.
        !gridBounds.isEmpty -> Box(moving.padding(4.dp).background(KirieTheme.colors.sheet.copy(alpha = 0.6f), KirieShapes.Card))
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
    // At the very edge of the screen, where a page turns, it still means the nearest column.
    if (!gridBounds.isEmpty && at.y >= gridBounds.top && at.y < gridBounds.bottom) {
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

/** From this wallpaper dim (percent) on, Auto labels stay white even on a light wallpaper. */
private const val INK_LABEL_MAX_DIM = 40

/** How far the drawer rises as it opens, in screen heights; also how far a finger has to pull it. */
private const val RISE_TRAVEL = 0.4f

/** Until the drawer is this far open, only the home screen shows. */
private const val DRAWER_FADE_FROM = 0.15f

/** Turning to another home page by itself. */
private val PageTurn = spring(dampingRatio = 0.92f, stiffness = 420f, visibilityThreshold = 0.5f)

/** A spring at the chosen animation speed; [pace] above 1 is slower. */
private fun <T> paced(damping: Float, stiffness: Float, pace: Float): FiniteAnimationSpec<T> =
    spring(dampingRatio = damping, stiffness = stiffness / (pace * pace))
