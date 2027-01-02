package dev.kirie.launcher.ui

import dev.kirie.launcher.ui.legal.AccessConsentActivity
import dev.kirie.launcher.ui.home.rememberHeadphones
import dev.kirie.launcher.ui.home.HeadphoneBar
import dev.kirie.launcher.ui.widgets.PopupWidget
import dev.kirie.launcher.data.isWidget
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.home.SortFolderDialog
import dev.kirie.launcher.data.isUltimate
import dev.kirie.launcher.ui.settings.UltimateSheet
import dev.kirie.launcher.ui.voice.rememberVoiceSearch
import dev.kirie.launcher.ui.voice.takesBarMic
import dev.kirie.launcher.voice.SoundAlike
import dev.kirie.launcher.voice.VoicePackManager
import dev.kirie.launcher.voice.VoiceSettings
import dev.kirie.launcher.billing.ultimateOwned
import dev.kirie.launcher.billing.Ultimate
import android.os.SystemClock
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import dev.kirie.launcher.ui.common.ElasticOverscrollFactory
import android.net.Uri
import dev.kirie.launcher.data.BackupFile
import dev.kirie.launcher.data.BackupProblem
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
import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import dev.kirie.launcher.data.LayoutCodec
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.IconLook
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.FREE_ICON_LOOKS
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.ReadyPage
import dev.kirie.launcher.data.ReadyPages
import dev.kirie.launcher.data.SmartSuggest
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.data.TodoList
import dev.kirie.launcher.data.WidgetStore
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
import dev.kirie.launcher.ui.drawer.AppDrawer
import dev.kirie.launcher.ui.home.AppSuggestions
import dev.kirie.launcher.ui.home.BackupProblemDialog
import dev.kirie.launcher.ui.home.LocalAppSuggestions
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
import dev.kirie.launcher.ui.home.WelcomeSheet
import dev.kirie.launcher.ui.home.WelcomeTour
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
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme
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
/** Marks a widget being bound as the pop-up of the app whose key follows. */
private const val POPUP_TARGET = "popup:"

/** Settings › Drawer › Search, where the voice languages are downloaded. */
private const val DRAWER_TAB = 1
private const val SEARCH_TOPIC = "drawer-search"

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
    val owns = ultimateOwned()
    val items: List<HomeItem> = remember(layout, appsByKey, owns) {
        layout.items.map {
            // Ultimate's widgets inside a stack are left out too; a stack with none left isn't drawn.
            if (!owns && it is HomeItem.Stack) it.copy(widgets = it.widgets.filterNot { w -> w is HomeItem.Builtin && w.kind.isUltimate }) else it
        }.filter {
            when (it) {
                is HomeItem.App -> it.appKey in appsByKey
                // At start-up the layout arrives before the apps: no empty plates until then.
                is HomeItem.Folder -> appsByKey.isNotEmpty()
                is HomeItem.Builtin -> owns || !it.kind.isUltimate
                is HomeItem.Stack -> it.widgets.isNotEmpty()
                else -> true
            }
        }.map { if (!owns && it is HomeItem.Folder && it.big) it.copy(big = false) else it }
    }

    val drag = remember { DragController() }
    // What Kirie Ultimate adds is only offered once it is bought, from the screen this opens.
    val ultimate = ultimateOwned()
    var ultimateSheet by rememberSaveable { mutableStateOf(false) }
    // The folder choosing which kind of app to fill itself with.
    var sortFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    // Long-press on the home screen: pages zoom out to cards (add, remove, pick the home page).
    var editMode by rememberSaveable { mutableStateOf(false) }
    // Settings opens where it was left; the Themes sheet's "More" opens Theme instead.
    val settingsPlace = remember { SettingsPlace(context) }
    var widgetsOpen by rememberSaveable { mutableStateOf(false) }
    // The widget or stack the picker is choosing for ("Add to stack"); null adds to a page.
    var stackOntoId by rememberSaveable { mutableStateOf<String?>(null) }
    // The app (its key) whose pop-up widget is being chosen, and the one whose pop-up is up.
    var popupFor by rememberSaveable { mutableStateOf<String?>(null) }
    var popupShown by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(widgetsOpen) { if (!widgetsOpen) stackOntoId = null }
    // The Themes sheet over the home screen, and the look from before it opened (for Undo).
    var lookOpen by rememberSaveable { mutableStateOf(false) }
    var lookTab by rememberSaveable { mutableStateOf(LookTab.THEMES) }
    var previewTheme by remember { mutableStateOf<ThemePreset?>(null) }
    val activePreview = previewTheme.takeIf { lookOpen && !drawerOpen && !editMode && !settingsOpen }
    val previewApps = remember(activePreview, items, appsByKey) {
        if (activePreview == null) emptyList() else items.flatMap { item ->
            when (item) {
                is HomeItem.App -> listOf(item.appKey)
                is HomeItem.Folder -> item.appKeys.take(4)
                else -> emptyList()
            }
        }.distinct().mapNotNull(appsByKey::get)
    }
    val look = remember(settings, activePreview) { activePreview?.apply(settings) ?: settings }
    val previewWallpaper by produceState<ImageBitmap?>(null, activePreview) {
        value = activePreview?.let { preset ->
            withContext(Dispatchers.Default) { preset.wallpaper.draw(480, 960).asImageBitmap() }
        }
    }
    val previewIcons by produceState(emptyMap<String, ImageBitmap>(), activePreview, previewApps, look) {
        value = if (activePreview == null || previewApps.isEmpty()) emptyMap()
        else previewApps.map { it.key }.zip(vm.lookTools.icons(previewApps, look, activePreview.wallpaper, 192)).toMap()
    }
    val homeApps = remember(activePreview, previewIcons, appsByKey) {
        if (activePreview == null || previewIcons.isEmpty()) appsByKey else appsByKey.mapValues { (key, app) ->
            previewIcons[key]?.let { app.copy(icon = it, homeIcon = it) } ?: app
        }
    }
    LaunchedEffect(lookOpen) {
        if (!lookOpen) {
            vm.lookBeforeThemes = null
            previewTheme = null
        }
    }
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
    var showWelcome by rememberSaveable { mutableStateOf(WelcomeTour.shouldShow(context)) }
    val finishWelcome = {
        if (showWelcome) {
            WelcomeTour.markSeen(context)
            showWelcome = false
        }
    }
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
    // Passed on unread: only the icons and menus that look inside redraw when it changes.
    val notifications = NotificationStore.byApp.collectAsStateWithLifecycle()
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
        if (usedPages >= LayoutCodec.MAX_PAGES) return LayoutCodec.MAX_PAGES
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
        val opened = SystemActions.launch(context, app, bounds.takeIf { it != Rect.Zero }?.toAndroidRect(), rootView)
        if (opened) vm.recordLaunch(app)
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

    // Kirie's own voice search (Ultimate): what is heard goes into the drawer's search as it comes.
    val voice = rememberVoiceSearch(
        ultimate = ultimate,
        expect = {
            apps.filter { it.key !in settings.hiddenApps }.sortedByDescending { launchCounts[it.key] ?: 0 }.map { it.label }
        },
        onBegin = {
            query = ""
            drawerForSearch = false
            drawerOpen = true
        },
        onText = { query = it },
        onDone = { spoken ->
            val name = spoken.openApp
            val app = if (name != null && VoiceSettings.get(context).value.openApps) {
                SoundAlike.bestMatch(name, apps.filter { it.key !in settings.hiddenApps }) { it.label }
            } else {
                null
            }
            if (app != null) {
                query = ""
                openApp(app, Rect.Zero)
                drawerOpen = false
            } else {
                query = spoken.text
            }
        },
        onNeedsSetup = {
            val updated = VoicePackManager.get(context).state.value.outdatedLanguages.isNotEmpty()
            val why = if (updated) "Offline voice has a new version. Download it to keep using it" else "Download a language for offline voice first"
            Toast.makeText(context, why, Toast.LENGTH_LONG).show()
            settingsPlace.tab = DRAWER_TAB
            settingsPlace.saveTopic(DRAWER_TAB, SEARCH_TOPIC)
            settingsOpen = true
        },
        onNeedsUltimate = { ultimateSheet = true },
    )
    // The mic goes off with the drawer.
    LaunchedEffect(drawerOpen) { if (!drawerOpen) voice.cancel() }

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
                    // Already agreed to and switched on, yet not running: asking again would not help.
                    val stopped = AccessConsentActivity.agreed(context, AccessConsentActivity.Access.ACCESSIBILITY) &&
                        NotchGestureService.isEnabled(context)
                    if (stopped) {
                        Toast.makeText(context, "Kirie gestures stopped. Turn it off and on again in Accessibility settings", Toast.LENGTH_LONG).show()
                        SystemActions.showAccessibilitySettings(context)
                    } else {
                        Toast.makeText(context, "Turn on Kirie gestures in Accessibility settings first", Toast.LENGTH_LONG).show()
                        SystemActions.openAccessibilitySettings(context)
                    }
                }
            }
            GestureAction.WIDGETS -> widgetsOpen = true
            GestureAction.KIRIE_SETTINGS -> settingsOpen = true
            GestureAction.TORCH -> dev.kirie.launcher.system.Torch.toggle(context)
            GestureAction.NEXT_WALLPAPER -> if (Ultimate.get(context).owned) {
                val rotation = dev.kirie.launcher.wallpaper.RotationStore(context).config()
                if (rotation.hasSource) {
                    dev.kirie.launcher.wallpaper.WallpaperRotation.changeNow(context)
                    Toast.makeText(context, "Changing wallpaper…", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Pick a folder or link under Look › Wallpaper first", Toast.LENGTH_LONG).show()
                }
            }
            GestureAction.VOICE_SEARCH -> if (ultimate) voice.start()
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
        Gesture.EDGE_LEFT -> if (ultimate) settings.edgeLeftAction else GestureAction.NONE
        Gesture.EDGE_RIGHT -> if (ultimate) settings.edgeRightAction else GestureAction.NONE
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
        widgetBinder.onReady = { id, info, target, destination ->
            if (target != null && target.startsWith(POPUP_TARGET)) {
                val key = target.removePrefix(POPUP_TARGET)
                vm.setPopup(key, KirieWidgetHost.providerName(info), id)
                hint = "Swipe up on the icon to open it"
            } else if (target != null && layout.appWidgets.any { it.id == target && it.isPending }) {
                vm.fillWidget(target, id)
            } else if (target != null) {
                vm.stackAppWidget(target, id, KirieWidgetHost.providerName(info), ::reportStacked)
            } else {
                val (cw, ch) = cellSize()
                val (sx, sy) = defaultSpan(info, cw, ch, settings.gridColumns, settings.gridRows)
                vm.addWidget(id, KirieWidgetHost.providerName(info), sx, sy, destination ?: widgetPage(), ::followTo)
            }
        }
    }

    val callbacks = remember(settings.lockLayout, settings.mindfulApps, overrides, appsByKey, pinnedShortcuts, ultimate) {
        HomeCallbacks(
            swipeUpOn = { item ->
                if (ultimate && item is HomeItem.App && overrides[item.appKey]?.popup != null) {
                    return@HomeCallbacks { popupShown = item.appKey }
                }
                val app = when (item) {
                    is HomeItem.App -> overrides[item.appKey]?.swipeUp?.let { appsByKey[it] }
                    is HomeItem.Folder -> if (item.swipeOpens) item.appKeys.firstNotNullOfOrNull { appsByKey[it] } else null
                    else -> null
                }
                app?.let { { openApp(it, Rect.Zero) } }
            },
            swipeDownOn = { item ->
                val app = if (ultimate && item is HomeItem.App) overrides[item.appKey]?.swipeDown?.let { appsByKey[it] } else null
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
                        val first = buildList {
                            if (!locked) add(IconMenuAction(if (item.slot is Slot.Dock) "Remove from dock" else "Remove from home") { vm.remove(item) })
                            if (ultimate && !locked) {
                                if (overrides[app.key]?.popup == null) add(IconMenuAction("Pop-up widget") { popupFor = app.key; widgetsOpen = true })
                                else add(IconMenuAction("Remove pop-up") { vm.setPopup(app.key, null, -1) })
                            }
                        }
                        appMenu(app, first)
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
                        if (!locked && item.auto < 0) add(IconMenuAction("Add apps") { addToFolderId = item.id })
                        if (ultimate && !locked) {
                            if (item.slot is Slot.Home) add(IconMenuAction(if (item.big) "Make small" else "Make big") {
                                vm.setFolderBig(item.id, !item.big) { done ->
                                    if (!done) Toast.makeText(context, "Not enough free space there", Toast.LENGTH_SHORT).show()
                                }
                            })
                            add(IconMenuAction(if (item.auto < 0) "Sort itself" else "Stop sorting itself") {
                                if (item.auto < 0) sortFolderId = item.id else vm.setFolderSorting(item.id, -1)
                            })
                        }
                        // Without Ultimate a sorting folder can still be made an ordinary one, so apps can be added again.
                        if (!ultimate && !locked && item.auto >= 0) add(IconMenuAction("Stop sorting itself") { vm.setFolderSorting(item.id, -1) })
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
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fitted = rememberFitted(remember(look, ultimate) { if (ultimate) look else look.withoutUltimate() })
    val dropZones = remember { DropZones() }
    val dropHint: (DragPayload, Slot) -> DropPlan = remember(items, settings.gridColumns, settings.gridRows) {
        { payload, slot -> dropHintFor(HomeLayout(items), payload, slot, settings.gridColumns, settings.gridRows, appsByKey.keys) }
    }
    val aim: (DragPayload, Slot, Offset) -> Slot = remember(items, fitted, gridBounds, rtl) {
        { payload, slot, at -> onNudgedIcon(slot, at, payload, items, fitted, gridBounds, rtl) }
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
                val target = dropTarget(payload, at, fitted, pageMap.real(pagerState.currentPage), gridBounds, dockBounds, rtl)
                    ?.let { aim(payload, it, at) }
                    ?.let { dropHint(payload, it).at ?: it }
                if (target is Slot.Home && target.page >= usedPages) pendingDropPage = target.page
                // A firm click when something lands; a "no" buzz when it's let go where it can't go.
                haptics.performHapticFeedback(
                    if (target != null) androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm
                    else androidx.compose.ui.hapticfeedback.HapticFeedbackType.Reject,
                )
                if (target != null) {
                    val from = (payload.source as? DragSource.Placed)?.let { layout.hostOf(it.itemId) }
                    val spot = slotRect(target, fitted, gridBounds, dockBounds, rtl, payload.spanX, payload.spanY)
                    // With "place anywhere" an icon stays where the finger left it inside its cell.
                    val nudge = if (fitted.freeIcons && target is Slot.Home && from?.isWidget != true && dropHint(payload, target).hint == DropHint.PLACE && !spot.isEmpty) {
                        val name = if (settings.showHomeLabels) with(density) { 2.dp.toPx() + (settings.labelSize.sp.sp).toPx() * 0.6f } else 0f
                        ((at.x - spot.center.x) / spot.width).coerceIn(-0.5f, 0.5f) to ((at.y - spot.center.y + name) / spot.height).coerceIn(-0.5f, 0.5f)
                    } else null
                    // A widget's or folder's picture belongs to its page, so off that page there is nothing to glide.
                    val staysOnPage = target is Slot.Home && (from?.slot as? Slot.Home)?.page == target.page
                    if (payload.preview == null || staysOnPage) {
                        val plan = dropHint(payload, target)
                        drag.land(
                            Landing(
                                payload = payload,
                                slot = target,
                                to = if (nudge == null) spot else spot.translate(nudge.first * spot.width, nudge.second * spot.height),
                                joins = plan.hint == DropHint.FOLDER,
                            ),
                        )
                    }
                    vm.drop(payload, target, ::followTo, nudge) { result ->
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
            } else if (popupShown != null || sortFolderId != null || ultimateSheet) {
                popupShown = null
                sortFolderId = null
                ultimateSheet = false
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
    BackHandler(enabled = widgetsOpen && !settingsOpen) { widgetsOpen = false; popupFor = null }
    BackHandler(enabled = lookOpen && !settingsOpen) {
        if (previewTheme != null) previewTheme = null else lookOpen = false
    }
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

    // Choose status icon contrast independently of the user's icon label colour.
    val currentWallpaperIsLight = dev.kirie.launcher.system.rememberWallpaperWantsDarkText(true)
    val lightWallpaper = (activePreview?.wallpaper?.light ?: currentWallpaperIsLight) &&
        settings.wallpaperDim < INK_LABEL_MAX_DIM
    val wallpaperStatusIcons = lightWallpaper &&
        !settingsOpen && !widgetsOpen && (!drawerOpen || settings.drawerBackground == DrawerBackground.CLEAR)
    // Dark status/nav bar icons over Kirie's light paper.
    val darkDrawer = settings.drawerBackground == DrawerBackground.INK || settings.drawerBackground == DrawerBackground.CLEAR
    // Settings covers the others and is always light.
    val lightSurfaceShown = settingsOpen || ((drawerOpen && !darkDrawer) || widgetsOpen) && !isSystemInDarkTheme()
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightSurfaceShown || wallpaperStatusIcons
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
    val darkLabels = lightWallpaper && look.labelColor == LabelColor.AUTO
    LaunchedEffect(currentWallpaperIsLight, settings.wallpaperDim) {
        vm.onWallpaperTone(currentWallpaperIsLight && settings.wallpaperDim < INK_LABEL_MAX_DIM)
    }
    // Ultimate's icon styles and shapes are only drawn while it is owned.
    val shownIconShape = if (ultimate || look.iconShape.ordinal < IconShape.HEXAGON.ordinal) look.iconShape else IconShape.SYSTEM
    val shownIconLook = if (ultimate || look.iconLook in FREE_ICON_LOOKS) look.iconLook else IconLook.COLOUR
    val iconStyle = remember(look.labelColor, look.notificationDots, Brand, look.folderPreview, look.folderFill, shownIconShape, shownIconLook, darkLabels, lightWallpaper) {
        IconStyle(
            labelFont = Brand,
            labelColor = when {
                look.labelColor != LabelColor.AUTO -> Color(look.labelColor.argb)
                darkLabels -> Color(LabelColor.INK.argb)
                else -> Color(LabelColor.WHITE.argb)
            },
            // A dark shadow under dark text only smudges it.
            labelShadow = !(look.labelColor == LabelColor.AUTO && darkLabels),
            darkLabels = look.labelColor == LabelColor.AUTO && darkLabels,
            lightWallpaper = lightWallpaper,
            iconLook = shownIconLook,
            dots = look.notificationDots,
            notifications = notifications,
            folderPreview = look.folderPreview,
            folderFill = look.folderFill,
            folderShape = shownIconShape,
        )
    }
    val menuExtras = remember(settings.lockLayout) {
        object : AppMenuExtras {
            override fun notificationFor(app: AppInfo) = notifications.value[NotificationStore.keyForApp(app.key)]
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
            current = free,
        )
    }
    val motion = settings.animationSpeed.factor
    // As this screen can show them: what the home screen, the folders and the drawer are drawn with.
    val screenDensity = LocalDensity.current
    val elastic = remember(screenDensity) { ElasticOverscrollFactory(screenDensity) }
    KirieTheme(look.accent) {
      CompositionLocalProvider(LocalIconStyle provides iconStyle, LocalAppMenuExtras provides menuExtras, LocalAppsByPackage provides appsByPackage, LocalAppSuggestions provides suggestions, LocalOverscrollFactory provides elastic, LocalLookTools provides vm.lookTools) {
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
                if (activePreview != null) {
                    Box(Modifier.fillMaxSize().background(Color(activePreview.wallpaper.accent))) {
                        previewWallpaper?.let { image ->
                            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                }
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
                        appsByKey = homeApps,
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
                                HomeBarExtra.VOICE -> if (voice.takesBarMic()) voice.start() else {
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
            KirieSettingsTheme {
                importPreview?.let { preview ->
                    val previewSettings = remember(preview, settings) { vm.importPreviewSettings(preview) }
                    val previewLayout = remember(preview, previewSettings, apps) { vm.importPreviewLayout(preview, previewSettings) }
                    ImportPreviewDialog(
                        preview = preview,
                        layout = previewLayout,
                        settings = previewSettings,
                        appsByKey = appsByKey,
                        work = importWork,
                        onConfirm = {
                            importWork = Work.WORKING
                            val began = SystemClock.uptimeMillis()
                            vm.applyImport(preview) { result ->
                                if (result.isFailure) {
                                    importPreview = null
                                    importWork = Work.IDLE
                                    backupProblem = "Couldn't restore the backup" to result.exceptionOrNull()!!
                                    return@applyImport
                                }
                                scope.launch {
                                    delay(began + WORK_SHOWS_MILLIS - SystemClock.uptimeMillis())
                                    finishWelcome()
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
                            dev.kirie.launcher.data.MostUsedApps.showAccessSettings(context)
                        },
                        onDismiss = { askUsageAccess = false },
                    )
                }
            }

            if (defaultHome.show && !showWelcome && importPreview == null && !drawerOpen && !settingsOpen && !widgetsOpen && !drag.isDragging) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    DefaultHomeCard(onSet = defaultHome.onSet, onLater = defaultHome.onLater)
                }
            }

            if (showWelcome && importPreview == null && backupProblem == null && !drawerOpen && !settingsOpen && !widgetsOpen) {
                BackHandler(onBack = finishWelcome)
                WelcomeSheet(onStartFresh = finishWelcome, onImport = pickImport)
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
                    onQueryChange = {
                        query = it
                        // Typing takes over from listening.
                        if (voice.listening) voice.cancel()
                    },
                    settings = fitted,
                    launchCounts = launchCounts,
                    lastUsed = lastUsed,
                    hourlyUse = hourlyUse,
                    history = searchHistory,
                    searchShortcuts = { q -> vm.shortcuts.search(q, settings.hiddenApps.mapNotNull { key -> key.substringAfterLast('#').toLongOrNull()?.let { key.substringBefore('/') to it } }.toSet()) },
                    onOpenShortcut = { menuExtras.openShortcut(it); drawerOpen = false },
                    onSearchUsed = vm::recordSearch,
                    onClearHistory = vm::clearSearchHistory,
                    focusSearch = drawerOpen && !voice.listening && (drawerForSearch || settings.autoOpenKeyboard && settings.searchBarPosition != SearchBarPosition.HIDDEN),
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
                    voice = voice,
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
                    onTab = {
                        lookTab = it
                        previewTheme = null
                    },
                    ultimate = ultimate,
                    preview = activePreview,
                    onPreview = { previewTheme = it },
                    onUpgrade = {
                        previewTheme = null
                        lookOpen = false
                        ultimateSheet = true
                    },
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
                val forPopup = remember { popupFor }
                WidgetPicker(
                    spanFor = { info ->
                        val (cw, ch) = cellSize()
                        defaultSpan(info, cw, ch, settings.gridColumns, settings.gridRows)
                    },
                    onPick = { info ->
                        val onto = forPopup?.let { POPUP_TARGET + it } ?: stackOntoId
                        popupFor = null
                        widgetsOpen = false
                        editMode = false
                        widgetBinder.add(info, target = onto, page = if (onto == null) widgetPage() else null)
                    },
                    onPickBuiltin = { kind ->
                        val onto = stackOntoId
                        widgetsOpen = false
                        editMode = false
                        if (onto != null) vm.stackBuiltin(onto, kind, ::reportStacked) else vm.addBuiltin(kind, widgetPage(), ::followTo)
                    },
                    forStack = forStack,
                    forPopup = forPopup != null,
                    toNewPage = widgetToNewPage,
                    onToNewPage = { widgetToNewPage = it },
                    onClose = { widgetsOpen = false; popupFor = null },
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
                        saveScreen = vm::saveScreen,
                        removeSavedScreen = vm::removeSavedScreen,
                        useScreen = { screen ->
                            vm.useScreen(screen)
                            settingsOpen = false
                        },
                        ultimate = ultimate,
                        openUltimate = { ultimateSheet = true },
                    ),
                )
            }

            // Kirie Ultimate: music apps over the dock while headphones are on.
            if (fitted.headphoneMusic) {
                val headphones = rememberHeadphones()
                var dismissed by remember { mutableStateOf(false) }
                LaunchedEffect(headphones) { if (!headphones) dismissed = false }
                var choosing by remember { mutableStateOf(false) }
                val music = remember(apps, settings.headphoneApps, settings.hiddenApps) {
                    val shown = apps.filter { it.key !in settings.hiddenApps }
                    shown.filter { it.key in settings.headphoneApps }
                        .ifEmpty { shown.filter { it.category == android.content.pm.ApplicationInfo.CATEGORY_AUDIO } }
                        .take(4)
                }
                val atHome = drawer.progress == 0f && !settingsOpen && !widgetsOpen && !editMode && !lookOpen && !pagesOpen && openFolderId == null
                if (headphones && !dismissed && atHome) {
                    HeadphoneBar(
                        music, { app, from -> openApp(app, from) }, { choosing = true }, { dismissed = true },
                        Modifier.layout { measurable, constraints ->
                            val bar = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                val floor = if (dockBounds.isEmpty) constraints.maxHeight - 120.dp.roundToPx() else dockBounds.top.toInt()
                                bar.place((constraints.maxWidth - bar.width) / 2, floor - bar.height - 8.dp.roundToPx())
                            }
                        },
                    )
                }
                if (choosing) {
                    AppSwitchDialog(
                        title = "Music with headphones",
                        apps = apps.filter { it.key !in settings.hiddenApps },
                        chosen = settings.headphoneApps,
                        onText = "Shown",
                        offText = "Not shown",
                        onToggle = { app, on -> vm.updateSettings { it.copy(headphoneApps = if (on) it.headphoneApps + app.key else it.headphoneApps - app.key) } },
                        onDismiss = { choosing = false },
                    )
                }
            }

            popupShown?.let { key ->
                val own = overrides[key]
                val provider = own?.popup
                if (provider == null || !ultimate) popupShown = null
                else PopupWidget(own.popupId, { popupShown = null }) {
                    // Restored from another phone: Android has to hand this widget out again.
                    popupShown = null
                    val profiles = apps.map { it.user }.distinct().ifEmpty { listOf(android.os.Process.myUserHandle()) }
                    val info = KirieWidgetHost.get(context).providerInfo(provider, profiles)
                    if (info == null) Toast.makeText(context, "This widget's app isn't installed", Toast.LENGTH_SHORT).show()
                    else widgetBinder.add(info, target = POPUP_TARGET + key)
                }
            }
            if (ultimateSheet) UltimateSheet { ultimateSheet = false }
            sortFolderId?.let { id ->
                SortFolderDialog({ kind -> vm.setFolderSorting(id, kind); sortFolderId = null }, { sortFolderId = null })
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
                        apps = if (settings.privateLock) apps.filter { it.key !in settings.hiddenApps } else apps,
                        styled = settings.iconLook != IconLook.COLOUR,
                        ultimate = ultimate,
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
                val widget = vm.widgetAdded
                val replaced = vm.replacedScreen != null
                // Just above the page dots: clear of the dock and the search bar.
                val pillBottom = with(density) {
                    if (gridBounds.isEmpty) 96.dp else (windowHeight - gridBounds.bottom).coerceAtLeast(0f).toDp() + 4.dp
                }
                UndoPill(
                    message = if (drawerOpen || settingsOpen) null
                    else removed?.let { removedMessage(it) { key -> appsByKey[key]?.label } } ?: widget?.let { "Widget added to page ${it.page + 1}" } ?: added?.let { "${it.page.title} page added" } ?: if (replaced) "Home screen replaced" else hint,
                    bottom = pillBottom,
                    onUndo = when {
                        removed != null -> ({ vm.undoRemove(::followTo) })
                        widget != null -> vm::undoAddedWidget
                        added != null -> vm::undoReadyPage
                        replaced -> vm::undoUseScreen
                        else -> null
                    },
                )
            }

            // Placed in window coordinates, which count from the left in every language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize()) {
                    DragOverlay(drag, fitted, pagerState, pageMap, gridBounds, dockBounds, rtl, dropZones, dropHint, aim, ::overOpenFolder)
                }
            }
        }
      }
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
