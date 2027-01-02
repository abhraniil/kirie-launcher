package dev.kirie.launcher

import dev.kirie.launcher.data.backupText
import dev.kirie.launcher.data.LayoutCodec
import dev.kirie.launcher.data.SavedScreens
import dev.kirie.launcher.billing.Ultimate
import dev.kirie.launcher.data.SortingFolders
import dev.kirie.launcher.data.nudged
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppOverride
import dev.kirie.launcher.data.AppRepository
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.Backup
import dev.kirie.launcher.data.BackupFile
import dev.kirie.launcher.data.FolderNames
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieBackupAgent
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.LayoutRepository
import dev.kirie.launcher.data.MostUsedApps
import dev.kirie.launcher.data.NoteStore
import dev.kirie.launcher.data.OverridesRepository
import dev.kirie.launcher.data.ReadyApp
import dev.kirie.launcher.data.ReadyPage
import dev.kirie.launcher.data.ReadyPages
import dev.kirie.launcher.data.SettingsRepository
import dev.kirie.launcher.data.ShortcutRepository
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.UsageRepository
import dev.kirie.launcher.data.WidgetPhotos
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.data.WidgetTone
import dev.kirie.launcher.data.WorldClock
import dev.kirie.launcher.data.importer.AppMatcher
import dev.kirie.launcher.data.importer.ForeignLayouts
import dev.kirie.launcher.data.importer.ImportResult
import dev.kirie.launcher.data.importer.LayoutFile
import dev.kirie.launcher.data.isWidget
import dev.kirie.launcher.icons.IconDress
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.system.WallpaperSetter
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.LookTools
import dev.kirie.launcher.ui.common.Work
import dev.kirie.launcher.ui.theme.accentColor
import dev.kirie.launcher.wallpaper.RotationStore
import dev.kirie.launcher.wallpaper.ThemeWallpaper
import dev.kirie.launcher.wallpaper.WallpaperRotation
import dev.kirie.launcher.data.AutoBackup
import dev.kirie.launcher.widgets.KirieWidgetHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val overridesRepository = OverridesRepository(application)
    /** What icon styles take their colours from, besides the settings. [accent] is the wallpaper's. */
    private data class Surroundings(val dark: Boolean, val accent: Int, val lightWallpaper: Boolean = false)

    private val surroundings = MutableStateFlow(
        isNight(application).let { Surroundings(it, accentColor(application, Accent.WALLPAPER, it).toArgb()) },
    )
    /** Whether Kirie Ultimate is owned: what it adds to icons is only drawn then. */
    private val ultimateOwned = Ultimate.get(application).state.map { it.owned }.distinctUntilChanged()

    /** The settings icons are drawn with: without Ultimate's packs, shapes and styles unless it is owned. */
    private val iconSettings = combine(settingsRepository.settings, ultimateOwned) { s, owned -> if (owned) s else s.withoutUltimate() }

    private val appRepository = AppRepository(
        application,
        viewModelScope,
        iconConfig = combine(iconSettings, surroundings) { s, around -> iconConfigOf(s, around) },
        // A single app's icon from a pack (the Icon tab in Edit app) is Ultimate too.
        overrides = combine(overridesRepository.overrides, ultimateOwned) { o, owned ->
            if (owned) o else o.mapValues { (_, v) -> if (v.iconDrawable == null) v else v.copy(iconPack = null, iconDrawable = null) }
        },
    )
    val shortcuts = ShortcutRepository(application).also {
        it.style = { settings.value.let { s -> if (Ultimate.get(application).owned) s else s.withoutUltimate() }.iconShape to iconDress.value }
    }
    private val layoutRepository = LayoutRepository(application)
    private val usageRepository = UsageRepository(application)
    private val widgetHost = KirieWidgetHost.get(application)
    private val homeReplacement = Mutex()

    val apps: StateFlow<List<AppInfo>> = appRepository.apps

    /** The icon style in use with its colours, for shortcuts, which are drawn apart from the apps. */
    val iconDress: StateFlow<IconDress> = combine(iconSettings, surroundings) { s, around -> iconConfigOf(s, around).dress }
        .stateIn(viewModelScope, SharingStarted.Eagerly, IconDress())

    private fun iconConfigOf(s: LauncherSettings, around: Surroundings, wallpaperAccent: Int = around.accent): AppRepository.IconConfig {
        val accent = when {
            s.accent == Accent.WALLPAPER -> wallpaperAccent
            around.dark -> s.accent.dark.toInt()
            else -> s.accent.light.toInt()
        }
        return AppRepository.IconConfig(s.iconPack, s.iconShape, IconDress.of(s.iconLook, accent, around.dark, around.lightWallpaper))
    }

    /** Pictures of looks with the person's own apps, and the wallpapers that belong to them. */
    val lookTools: LookTools = object : LookTools {
        override suspend fun icons(apps: List<AppInfo>, look: LauncherSettings, wallpaper: ThemeWallpaper?, sizePx: Int) = withContext(Dispatchers.Default) {
            val around = surroundings.value.let { if (wallpaper == null) it else it.copy(lightWallpaper = wallpaper.light) }
            appRepository.iconsWith(iconConfigOf(look, around, wallpaper?.accent ?: around.accent), apps, sizePx)
        }

        override val wallpaperWork = MutableStateFlow<Pair<ThemeWallpaper, Work>?>(null)

        // In the view model's scope: a new wallpaper can restart the screen that asked for it.
        override fun setWallpaper(wallpaper: ThemeWallpaper) {
            if (wallpaperWork.value?.second == Work.WORKING) return
            wallpaperWork.value = wallpaper to Work.WORKING
            viewModelScope.launch {
                val app = getApplication<Application>()
                val done = withContext(Dispatchers.IO) {
                    runCatching {
                        // Or the changing photos would soon take its place.
                        val rotation = RotationStore(app)
                        if (rotation.config().enabled) {
                            rotation.saveConfig(rotation.config().copy(enabled = false))
                            WallpaperRotation.reschedule(app)
                        }
                        val screen = WallpaperSetter.screenSize(app)
                        val picture = wallpaper.draw(screen.x, screen.y)
                        WallpaperSetter.apply(app, WallpaperSetter.render(picture, screen.x, screen.y, WallpaperSetter.Framing(), WallpaperSetter.systemZoom()), home = true, lock = false)
                    }.onFailure { Log.w("KirieThemes", "Can't set the wallpaper", it) }.isSuccess
                }
                if (done) {
                    wallpaperWork.value = wallpaper to Work.DONE
                    delay(WALLPAPER_DONE_MILLIS)
                } else {
                    Toast.makeText(app, "Couldn't set the wallpaper", Toast.LENGTH_SHORT).show()
                }
                wallpaperWork.value = null
            }
        }
    }

    /** Per-app renames and icon choices. */
    val overrides: StateFlow<Map<String, AppOverride>> = overridesRepository.overrides
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val settings: StateFlow<LauncherSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val layout: StateFlow<HomeLayout> = layoutRepository.layout
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeLayout())

    /** App key → times opened from Kirie, for the drawer's "Most used" order. */
    val launchCounts: StateFlow<Map<String, Int>> = usageRepository.launchCounts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val lastUsed: StateFlow<Map<String, Long>> = usageRepository.lastUsed
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val hourlyUse: StateFlow<Map<String, List<Int>>> = usageRepository.hourlyUse
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val searchHistory: StateFlow<List<String>> = usageRepository.searchHistory
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun recordSearch(query: String) {
        viewModelScope.launch { usageRepository.recordSearch(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { usageRepository.clearSearchHistory() }
    }

    fun setHidden(app: AppInfo, hidden: Boolean) = updateSettings {
        it.copy(hiddenApps = if (hidden) it.hiddenApps + app.key else it.hiddenApps - app.key)
    }

    fun setPinned(app: AppInfo, pinned: Boolean) = updateSettings {
        it.copy(pinnedApps = if (pinned) (it.pinnedApps - app.key) + app.key else it.pinnedApps - app.key)
    }

    private val _homePressed = MutableSharedFlow<Boolean>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    /** Emits when the Home button is pressed; `true` if Kirie was already in front. */
    val homePressed: SharedFlow<Boolean> = _homePressed.asSharedFlow()

    private val liveKeys: Set<String> get() = apps.value.mapTo(HashSet()) { it.key }

    init {
        // Android's own backup brings these switches to a new phone but not their queued work.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { AutoBackup.ensureScheduled(application) }.onFailure { Log.w("Kirie", "Couldn't queue the weekly backup", it) }
            runCatching { WallpaperRotation.reschedule(application) }.onFailure { Log.w("Kirie", "Couldn't queue wallpaper rotation", it) }
        }
        // A process death between restore writes leaves the plan beside the old home layout.
        viewModelScope.launch {
            homeReplacement.withLock { reportHomeFailure("Couldn't finish restoring the backup") { resumeRestore() } }
        }
        // First run: put the default phone, messages, browser and camera apps in the dock.
        viewModelScope.launch {
            appRepository.loaded.first { it }
            val defaults = defaultDockApps()
            layoutRepository.update { current ->
                if (current.initialized) current
                else current.copy(
                    items = current.items + defaults.mapIndexed { i, app -> HomeItem.App(app.key, Slot.Dock(i)) },
                    initialized = true,
                )
            }
        }
        // Restored or imported widgets that Android now lets Kirie bind without asking.
        viewModelScope.launch {
            appRepository.loaded.first { it }
            releaseRestoredWidgets()
            bindPendingNow()
        }
        // Drop icons of uninstalled apps.
        viewModelScope.launch {
            appRepository.removedPackages.collect { removed ->
                layoutRepository.update { LayoutOps.removePackage(it, removed.packageName, removed.userSerial) }
                usageRepository.forgetPackage(removed.packageName, removed.userSerial)
            }
        }
        // Sorting folders (Ultimate) take in what was installed since.
        viewModelScope.launch {
            combine(appRepository.apps, appRepository.loaded, Ultimate.get(getApplication()).state) { _, loaded, ultimate -> loaded && ultimate.owned }
                .collect { ready -> if (ready) layoutRepository.update { SortingFolders.sort(it, sortable()) } }
        }
        // Keep every icon visible when the grid or dock gets smaller.
        viewModelScope.launch {
            combine(
                // Read straight from storage, not the StateFlow, whose placeholder default
                // would otherwise "shrink" a custom grid for a moment at start-up.
                settingsRepository.settings.map { Triple(it.gridColumns, it.gridRows, it.dockSlots) }.distinctUntilChanged(),
                appRepository.loaded,
            ) { dims, loaded -> dims to loaded }
                .collect { (_, loaded) ->
                    if (!loaded) return@collect
                    homeReplacement.withLock {
                        if (layoutRepository.pendingRestore() != null) return@withLock
                        // The settings may have changed while a restore held the lock.
                        val s = settingsRepository.settings.first()
                        layoutRepository.update { LayoutOps.fitToGrid(it, s.gridColumns, s.gridRows, s.dockSlots, liveKeys) }
                    }
                }
        }
    }

    private val _openSettings = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Emits when Kirie was opened from its "Kirie Settings" app icon. */
    val openSettings: SharedFlow<Unit> = _openSettings.asSharedFlow()

    fun requestSettings() {
        _openSettings.tryEmit(Unit)
    }

    /** Called once settings are showing, so a later screen rotation doesn't reopen them. */
    fun settingsShown() {
        _openSettings.resetReplayCache()
    }

    fun onHomePressed(alreadyInFront: Boolean) {
        dev.kirie.launcher.ui.common.HomePresses.report()
        _homePressed.tryEmit(alreadyInFront)
    }

    /**
     * Handles a drop of whatever is being dragged onto [to]. [onPlaced] gets the home page a new
     * icon went to, which is a later one when the page it was dropped on is full.
     */
    fun drop(
        payload: DragPayload,
        to: Slot,
        onPlaced: (Int) -> Unit = {},
        /** Where in its cell the icon was let go, or null to put it in the middle. */
        nudge: Pair<Float, Float>? = null,
        onResult: (DropResult) -> Unit = {},
    ) {
        viewModelScope.launch {
            var result = DropResult.DONE
            var page: Int? = null
            layoutRepository.update { layout ->
                val next = nameNewFolders(layout, dropInto(layout, payload, to))
                val moved = (payload.source as? DragSource.Placed)?.let { layout.hostOf(it.itemId) }
                page = next.items.firstOrNull { layout.byId(it.id) == null }?.homePage
                result = when {
                    // From the drawer or a folder: only a taken dock spot refuses it.
                    moved == null -> if (next === layout && to is Slot.Dock) DropResult.NO_ROOM else DropResult.DONE
                    // Let go where it already was.
                    LayoutOps.clampToGrid(to, moved, settings.value.gridColumns, settings.value.gridRows) == moved.slot -> DropResult.DONE
                    next === layout -> DropResult.NO_ROOM
                    // Its item is gone: it joined the widget it was dropped on.
                    moved.isWidget && next.byId(moved.id) == null -> DropResult.STACKED
                    else -> DropResult.DONE
                }
                if (nudge == null) next else {
                    val id = (payload.source as? DragSource.Placed)?.itemId
                        ?: next.items.firstOrNull { layout.byId(it.id) == null }?.id
                    val item = id?.let(next::byId)
                    // Only where it was let go: something that joined a folder or found no room stays put.
                    if (item == null || item.slot != to) next else LayoutOps.replace(next, item, item.nudged(nudge.first, nudge.second))
                }
            }
            page?.let(onPlaced)
            onResult(result)
        }
    }

    private fun dropInto(layout: HomeLayout, payload: DragPayload, to: Slot): HomeLayout {
        val s = settings.value
        return when (val source = payload.source) {
            DragSource.Drawer, is DragSource.InDrawerFolder -> {
                val key = payload.appKey ?: return layout
                LayoutOps.add(layout, HomeItem.App(key, to), to, s.gridColumns, s.gridRows, liveKeys)
            }
            is DragSource.Placed -> LayoutOps.move(layout, source.itemId, to, s.gridColumns, s.gridRows, liveKeys)
            is DragSource.InFolder -> {
                val key = payload.appKey ?: return layout
                // Dropped back on its own folder: nothing to do (a two-app folder would lose its name).
                if (layout.byId(source.folderId)?.slot == to) return layout
                val out = LayoutOps.removeFromFolder(layout, source.folderId, key)
                // Refused (a taken dock spot): the app stays in its folder rather than vanish.
                LayoutOps.add(out, HomeItem.App(key, to), to, s.gridColumns, s.gridRows, liveKeys).takeIf { it !== out } ?: layout
            }
        }
    }

    /** Names folders that this drop just made, when their apps share a kind or maker (see [FolderNames]). */
    private fun nameNewFolders(before: HomeLayout, after: HomeLayout): HomeLayout {
        if (after === before) return after
        val old = before.items.mapTo(HashSet()) { it.id }
        val byKey = apps.value.associateBy { it.key }
        return after.copy(items = after.items.map { item ->
            if (item !is HomeItem.Folder || item.name.isNotEmpty() || item.id in old) return@map item
            val name = FolderNames.suggest(item.appKeys.mapNotNull { byKey[it] }.map { it.packageName to it.category })
            if (name != null) item.copy(name = name) else item
        })
    }

    fun addToHome(app: AppInfo) = editLayout {
        val s = settings.value
        val slot = LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys) ?: return@editLayout it
        LayoutOps.add(it, HomeItem.App(app.key, slot), slot, s.gridColumns, s.gridRows, liveKeys)
    }

    /** Places a newly bound Android widget on [page], in the first free block of its size. */
    fun addWidget(appWidgetId: Int, provider: String, spanX: Int, spanY: Int, page: Int, onPlaced: (Int) -> Unit = {}) {
        val s = settings.value
        val sx = spanX.coerceIn(1, s.gridColumns)
        val sy = spanY.coerceIn(1, s.gridRows)
        place(HomeItem.Widget(appWidgetId, provider, Slot.Home(page, 0, 0), sx, sy), page, onPlaced)
    }

    /** Puts a new [item] in the first free block of its size from [page] on, and reports the page it got. */
    data class AddedWidget(val id: String, val page: Int)
    var widgetAdded by mutableStateOf<AddedWidget?>(null)
        private set
    private var widgetAddedTimer: Job? = null

    fun undoAddedWidget() {
        val id = widgetAdded?.id ?: return
        widgetAddedTimer?.cancel()
        widgetAdded = null
        viewModelScope.launch {
            homeReplacement.withLock {
                reportHomeFailure("Couldn't remove the widget") {
                    var removed: HomeItem? = null
                    layoutRepository.update { current ->
                        val item = current.byId(id) ?: return@update current
                        removed = item
                        LayoutOps.remove(current, item)
                    }
                    releaseUnused(listOfNotNull(removed))
                }
            }
        }
    }

    private fun place(item: HomeItem, page: Int, onPlaced: (Int) -> Unit) {
        viewModelScope.launch {
            var placed: Int? = null
            val result = homeResult {
                layoutRepository.update { layout ->
                    val s = settings.value
                    val slot = LayoutOps.firstFreeHomeSlot(layout, s.gridColumns, s.gridRows, liveKeys, page, item.spanX, item.spanY)
                        ?: return@update layout
                    LayoutOps.add(layout, item.moveTo(slot), slot, s.gridColumns, s.gridRows, liveKeys)
                        .also { placed = it.hostOf(item.id)?.homePage }
                }
            }
            val destination = placed
            if (result.isSuccess && destination != null) {
                widgetAdded = AddedWidget(item.id, destination)
                widgetAddedTimer?.cancel()
                widgetAddedTimer = viewModelScope.launch { delay(UNDO_MILLIS); widgetAdded = null }
                onPlaced(destination)
            } else {
                if (item is HomeItem.Widget) widgetHost.deleteId(item.appWidgetId)
                Toast.makeText(getApplication(), if (result.isSuccess) "There is no room for this widget" else "Couldn't add the widget", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Adds a newly bound Android widget to the widget or stack [ontoId], in its place and size.
     * [onResult] says whether it fitted; if not (the stack is full or gone) the widget is released.
     */
    fun stackAppWidget(ontoId: String, appWidgetId: Int, provider: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = stackNow(ontoId, HomeItem.Widget(appWidgetId, provider, Slot.Home(0, 0, 0), 1, 1))
            if (!ok) widgetHost.deleteId(appWidgetId)
            onResult(ok)
        }
    }

    /** Adds one of Kirie's own widgets to the widget or stack [ontoId]. */
    fun stackBuiltin(ontoId: String, kind: KirieWidget, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(stackNow(ontoId, HomeItem.Builtin(kind, Slot.Home(0, 0, 0), 1, 1))) }
    }

    private suspend fun stackNow(ontoId: String, widget: HomeItem): Boolean {
        var ok = false
        layoutRepository.update { layout ->
            val next = LayoutOps.stack(layout, ontoId, widget)
            ok = next != null
            next ?: layout
        }
        return ok
    }

    /** Moves one widget out of its stack to a free spot of its own. */
    fun takeOutOfStack(widget: HomeItem, onPlaced: (Int) -> Unit = {}) = editLayout(widget.id, onPlaced) {
        val s = settings.value
        LayoutOps.unstack(it, widget.id, s.gridColumns, s.gridRows, liveKeys)
    }

    /** Whether a stack turns to its next widget by itself. */
    fun setStackRotates(stack: HomeItem.Stack, rotates: Boolean) = editLayout { layout ->
        (layout.byId(stack.id) as? HomeItem.Stack)?.let { LayoutOps.replace(layout, it, it.copy(rotates = rotates)) } ?: layout
    }

    /** Places one of Kirie's own widgets on [page]. */
    fun addBuiltin(kind: KirieWidget, page: Int, onPlaced: (Int) -> Unit = {}) {
        val s = settings.value
        val sx = if (kind.spanX == 0) s.gridColumns else kind.spanX.coerceAtMost(s.gridColumns)
        val sy = kind.spanY.coerceAtMost(s.gridRows)
        place(HomeItem.Builtin(kind, Slot.Home(page, 0, 0), sx, sy), page, onPlaced)
    }

    fun recordLaunch(app: AppInfo) {
        viewModelScope.launch { usageRepository.recordLaunch(app.key) }
    }

    /**
     * The item removed last, while its Undo is still offered. A removed widget keeps its
     * widget id (and a shortcut stays pinned) until the offer ends, so Undo can bring it back.
     */
    private val _undoable = MutableStateFlow<HomeItem?>(null)
    val undoable: StateFlow<HomeItem?> = _undoable
    private var undoTimer: Job? = null
    /** For a widget removed from a stack: another widget of that stack, so Undo can put it back in. */
    private var undoStackMate: String? = null

    fun remove(item: HomeItem) {
        finishRemoval()
        readyAdded = null
        val stack = layout.value.hostOf(item.id)?.takeIf { it.id != item.id } as? HomeItem.Stack
        undoStackMate = stack?.widgets?.firstOrNull { it.id != item.id }?.id
        editLayout { if (stack != null) LayoutOps.takeFromStack(it, item.id) else LayoutOps.remove(it, item) }
        _undoable.value = item
        undoTimer = viewModelScope.launch {
            delay(UNDO_MILLIS)
            finishRemoval()
        }
    }

    /** Puts the item removed last back where it was (or the nearest free spot). */
    fun undoRemove(onPlaced: (Int) -> Unit = {}) {
        undoTimer?.cancel()
        val item = _undoable.value ?: return
        _undoable.value = null
        val s = settings.value
        val mate = undoStackMate
        editLayout(item.id, onPlaced) {
            mate?.let { id -> LayoutOps.stack(it, id, item) }
                ?: LayoutOps.restore(it, item, s.gridColumns, s.gridRows, liveKeys)
        }
    }

    /** Ends the Undo offer: the removal becomes final. */
    fun finishRemoval() {
        val item = takeUndo() ?: return
        viewModelScope.launch {
            homeReplacement.withLock { releaseUnused(listOf(item)) }
        }
    }

    private fun takeUndo(): HomeItem? {
        undoTimer?.cancel()
        return _undoable.value.also { _undoable.value = null }
    }

    /** A saved screen shares the widget's identity and its local data with the active screen. */
    private suspend fun releaseUnused(removed: List<HomeItem>) = withContext(Dispatchers.IO) {
        if (removed.isEmpty()) return@withContext
        val app = getApplication<Application>()
        val current = layoutRepository.current()
        val saved = try {
            SavedScreens.read(app).map { LayoutCodec.fromJson(org.json.JSONObject(it.layout)) }
        } catch (e: Exception) {
            Log.w(TAG, "Kept widget data because saved screens couldn't be read", e)
            return@withContext
        }
        // The screen that Undo can still bring back holds on to its things too.
        val retained = saved + current + listOfNotNull(replacedScreen)
        val builtinIds = retained.flatMap { screen ->
            screen.items.flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }
        }.filterIsInstance<HomeItem.Builtin>().mapTo(HashSet()) { it.id }
        val androidIds = retained.flatMap { it.appWidgets }.mapTo(HashSet()) { it.appWidgetId }
        overridesRepository.overrides.first().values.filter { it.popupId >= 0 }.forEach { androidIds += it.popupId }
        removed.flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }.forEach { item ->
            when (item) {
                is HomeItem.Widget -> if (!item.isPending && item.appWidgetId !in androidIds) release(item)
                is HomeItem.Builtin -> if (item.id !in builtinIds) release(item)
                is HomeItem.Shortcut -> if (retained.none { screen ->
                    screen.items.filterIsInstance<HomeItem.Shortcut>().any {
                        it.packageName == item.packageName && it.shortcutId == item.shortcutId && it.userSerial == item.userSerial
                    }
                }) {
                    shortcuts.userForSerial(item.userSerial)?.let { shortcuts.unpin(item.packageName, item.shortcutId, it) }
                }
                else -> Unit
            }
        }
    }

    /** Frees what a removed widget (or each one in a removed stack) held: its Android widget id, its note, its cities. */
    private fun release(item: HomeItem) {
        when (item) {
            is HomeItem.Stack -> item.widgets.forEach(::release)
            is HomeItem.Widget -> widgetHost.deleteId(item.appWidgetId)
            is HomeItem.Builtin -> when (item.kind) {
                KirieWidget.NOTE -> NoteStore.remove(getApplication(), listOf(item.id))
                KirieWidget.WORLD_CLOCK -> WorldClock.remove(getApplication(), item.id)
                KirieWidget.PHOTO -> {
                    WidgetStore.remove(getApplication(), item.id)
                    WidgetPhotos.remove(getApplication(), item.id)
                }
                else -> WidgetStore.remove(getApplication(), item.id)
            }
            else -> Unit
        }
    }

    /** Takes an app out of a folder and puts it back on the home screen, near the folder. */
    fun removeFromFolder(folderId: String, appKey: String, onPlaced: (Int) -> Unit = {}) {
        val app = HomeItem.App(appKey, Slot.Home(0, 0, 0))
        editLayout(app.id, onPlaced) { layout -> takeOutOfFolder(layout, folderId, app) }
    }

    private fun takeOutOfFolder(layout: HomeLayout, folderId: String, app: HomeItem.App): HomeLayout {
        val s = settings.value
        val page = (layout.byId(folderId)?.slot as? Slot.Home)?.page ?: 0
        val out = LayoutOps.removeFromFolder(layout, folderId, app.appKey)
        // A folder left with this one app has already turned into its icon.
        if (out.items.any { it is HomeItem.App && it.appKey == app.appKey && it.id == folderId }) return out
        val slot = LayoutOps.firstFreeHomeSlot(out, s.gridColumns, s.gridRows, liveKeys, page) ?: return layout
        return LayoutOps.add(out, app.moveTo(slot), slot, s.gridColumns, s.gridRows, liveKeys)
    }

    /** Puts an app in a folder or takes it out again, leaving the rest of the home screen alone. */
    fun setInFolder(folderId: String, appKey: String, inside: Boolean) = editLayout {
        if (inside) LayoutOps.addToFolder(it, folderId, appKey) else LayoutOps.removeFromFolder(it, folderId, appKey)
    }

    fun renameFolder(folderId: String, name: String) = editLayout { LayoutOps.renameFolder(it, folderId, name) }

    /** Gives an app in a folder the place of another one there. The first ones show on the closed folder. */
    fun moveInFolder(folderId: String, appKey: String, toKey: String) = editLayout { LayoutOps.moveInFolder(it, folderId, appKey, toKey) }

    fun setFolderSwipe(folderId: String, opens: Boolean) = editLayout { LayoutOps.setFolderSwipe(it, folderId, opens) }

    fun setFolderBig(folderId: String, big: Boolean, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            var done = true
            layoutRepository.update { layout ->
                val s = settings.value
                LayoutOps.setFolderBig(layout, folderId, big, s.gridColumns, s.gridRows, liveKeys).also { done = it !== layout }
            }
            onResult(done)
        }
    }

    /** Sets what kind of app a folder fills itself with, or -1 to stop. */
    fun setFolderSorting(folderId: String, kind: Int) = editLayout { layout ->
        val folder = layout.byId(folderId) as? HomeItem.Folder ?: return@editLayout layout
        val named = folder.name.ifBlank { if (kind >= 0) SortingFolders.name(kind) else "" }
        SortingFolders.sort(LayoutOps.replace(layout, folder, folder.copy(auto = kind, name = named, seen = emptyList())), sortable())
    }

    private fun sortable() = apps.value.filter { it.key !in settings.value.hiddenApps }.map { SortingFolders.App(it.key, it.label, it.category) }

    fun setWidgetTone(id: String, tone: WidgetTone) = editLayout { layout -> layout.mapBuiltin(id) { it.copy(tone = tone) } }

    /** Moves and resizes a widget from its on-screen handles; [onResult] says whether it fit. */
    fun resizeTo(itemId: String, x: Int, y: Int, spanX: Int, spanY: Int, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val s = settings.value
            var ok = false
            layoutRepository.update {
                val next = LayoutOps.resizeTo(it, itemId, x, y, spanX, spanY, s.gridColumns, s.gridRows, liveKeys)
                ok = next !== it
                next
            }
            onResult(ok)
        }
    }

    /** Resizes a widget; returns false (through [onResult]) when the new size doesn't fit. */
    fun resize(itemId: String, spanX: Int, spanY: Int, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val s = settings.value
            var ok = false
            layoutRepository.update {
                val next = LayoutOps.resize(it, itemId, spanX, spanY, s.gridColumns, s.gridRows, liveKeys)
                ok = next !== it
                next
            }
            onResult(ok)
        }
    }

    /** Empties the home screen and dock (apps stay installed and in the drawer). */
    fun resetLayout(onDone: () -> Unit) {
        viewModelScope.launch {
            homeReplacement.withLock {
                reportHomeFailure("Couldn't reset the home screen") {
                    resumeRestore()
                    val old = layoutRepository.replace(LayoutOps::clear)
                    widgetAdded = null
                    reportHomeFailure("Couldn't finish releasing removed widgets") {
                        releaseUnused(old.items + takeReplacedScreen()?.items.orEmpty() + listOfNotNull(takeUndo()))
                    }
                    onDone()
                }
            }
        }
    }

    /** Puts the current layout aside. Saved screens share widget data by widget ID. */
    fun saveScreen(onDone: () -> Unit) {
        viewModelScope.launch {
            homeReplacement.withLock {
                reportHomeFailure("Couldn't save this home screen") {
                    val home = layoutRepository.current()
                    if (withContext(Dispatchers.IO) { SavedScreens.add(getApplication(), home) }) onDone()
                    else Toast.makeText(getApplication(), "You can keep ${SavedScreens.MOST} home screens. Delete one to save another.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun removeSavedScreen(id: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            homeReplacement.withLock {
                reportHomeFailure("Couldn't remove the saved screen") {
                    val removed = withContext(Dispatchers.IO) {
                        val app = getApplication<Application>()
                        val old = SavedScreens.read(app).firstOrNull { it.id == id }
                        SavedScreens.remove(app, id)
                        old?.let { LayoutCodec.decode(it.layout).items }.orEmpty()
                    }
                    releaseUnused(removed)
                    onDone()
                }
            }
        }
    }

    /** The home screen a saved one replaced, while Undo is still offered. */
    var replacedScreen by mutableStateOf<HomeLayout?>(null)
        private set
    private var replacedScreenTimer: Job? = null

    /**
     * Puts a saved home screen back. The widgets on the screen it replaces keep their ids until
     * the Undo offer ends, and after that too when that screen was saved; one Android no longer
     * knows waits for a tap.
     */
    fun useScreen(screen: SavedScreens.Screen) {
        finishRemoval()
        viewModelScope.launch {
            val saved = LayoutCodec.decode(screen.layout)
                .mapAppWidgets { if (widgetHost.infoFor(it.appWidgetId) == null) it.copy(appWidgetId = -1) else it }
            homeReplacement.withLock {
                reportHomeFailure("Couldn't use this home screen") {
                    resumeRestore()
                    // The grid or dock may have got smaller since it was saved: fit it, as any grid change does.
                    val s = settingsRepository.settings.first()
                    val old = layoutRepository.replace({ LayoutOps.fitToGrid(saved, s.gridColumns, s.gridRows, s.dockSlots, liveKeys) })
                    // Only one replacement can be undone: an earlier one becomes final now.
                    val earlier = takeReplacedScreen()
                    widgetAdded = null
                    readyTimer?.cancel()
                    readyAdded = null
                    replacedScreen = old
                    replacedScreenTimer = viewModelScope.launch {
                        delay(UNDO_MILLIS)
                        finishScreenReplacement()
                    }
                    releaseUnused(earlier?.items.orEmpty())
                }
            }
        }
    }

    /** Brings back the home screen that a saved one replaced. */
    fun undoUseScreen() {
        viewModelScope.launch {
            homeReplacement.withLock {
                val old = takeReplacedScreen() ?: return@withLock
                reportHomeFailure("Couldn't bring back your home screen") {
                    val shown = layoutRepository.replace({ old })
                    widgetAdded = null
                    // After the swap, so a removal still on offer can't take what the old screen uses.
                    releaseUnused(shown.items + listOfNotNull(takeUndo()))
                }
            }
        }
    }

    /** Ends the Undo offer: the replaced screen lets go of what nothing else holds. */
    private fun finishScreenReplacement() {
        // Launched apart, as taking the screen cancels the timer this may be called from.
        val old = takeReplacedScreen() ?: return
        viewModelScope.launch {
            homeReplacement.withLock { releaseUnused(old.items) }
        }
    }

    private fun takeReplacedScreen(): HomeLayout? {
        replacedScreenTimer?.cancel()
        return replacedScreen.also { replacedScreen = null }
    }

    /**
     * Writes settings, home layout and app edits to [uri], a file the person picked, or to
     * Downloads as [name] when there is none or it can't be written.
     */
    fun exportBackup(uri: Uri?, name: String, onDone: (Result<BackupFile.Saved>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // From storage: Android may have closed Kirie behind the file picker, and
                    // right after a restart the values kept in memory are still the empty ones.
                    BackupFile.save(getApplication(), uri, name, backupText(getApplication()))
                }.onFailure { Log.w(TAG, "Backup failed", it) }
            }
            onDone(result)
        }
    }

    /**
     * Reads a file picked for import: a Kirie backup, or another launcher's backup (Nova,
     * Lawnchair, other Launcher3-based launchers, Android's layout XML). Nothing changes yet;
     * [onResult] gets a preview to confirm, or what is wrong with the file.
     */
    fun readImport(uri: Uri, onResult: (Result<ImportPreview>) -> Unit) {
        viewModelScope.launch {
            val preview = withContext(Dispatchers.IO) { runCatching {
                val file = LayoutFile.read(getApplication(), uri)
                // Android may have closed Kirie behind the file picker. Until the apps are listed
                // again, every app in the backup would count as not installed.
                appRepository.loaded.first { it }
                when (file) {
                    is LayoutFile.Kirie -> ImportPreview.KirieBackup(file.contents)
                    is LayoutFile.Other -> {
                        val profiles = apps.value.map { it.user }.distinct().ifEmpty { listOf(Process.myUserHandle()) }
                        val installedWidgets = widgetHost.providers(profiles).mapTo(HashSet()) { KirieWidgetHost.providerName(it) }
                        val s = settingsRepository.settings.first()
                        ImportPreview.FromLauncher(
                            ForeignLayouts.convert(
                                file.layout,
                                matcher(),
                                widgetInstalled = { provider ->
                                    provider in installedWidgets ||
                                        KirieWidgetHost.componentOf(provider)?.flattenToString() in installedWidgets
                                },
                                fallbackColumns = s.gridColumns,
                                fallbackRows = s.gridRows,
                                fallbackDock = s.dockSlots,
                            ),
                        )
                    }
                }
            }.onFailure { Log.w(TAG, "Import failed", it) } }
            onResult(preview)
        }
    }

    fun importPreviewSettings(preview: ImportPreview): LauncherSettings = when (preview) {
        is ImportPreview.KirieBackup -> settingsRepository.previewImport(preview.contents.settings)
        is ImportPreview.FromLauncher -> with(preview.result) {
            settings.value.copy(gridColumns = columns, gridRows = rows, dockSlots = this.dockSlots)
        }
    }

    private fun matchBackupLayout(layout: HomeLayout): HomeLayout {
        val m = matcher()
        return layout.copy(items = layout.items.map { item ->
            when (item) {
                is HomeItem.App -> m.matchKey(item.appKey)?.let { item.copy(appKey = it) } ?: item
                is HomeItem.Folder -> item.copy(appKeys = item.appKeys.map { m.matchKey(it) ?: it }.distinct())
                else -> item
            }
        })
    }

    fun importPreviewLayout(preview: ImportPreview, settings: LauncherSettings): HomeLayout {
        val layout = when (preview) {
            is ImportPreview.KirieBackup -> matchBackupLayout(preview.contents.layout)
            is ImportPreview.FromLauncher -> preview.result.layout
        }
        return fitImportLayout(layout, settings)
    }

    private fun fitImportLayout(layout: HomeLayout, settings: LauncherSettings): HomeLayout {
        val retainedApps = layout.items.filterIsInstance<HomeItem.App>().mapTo(HashSet()) { it.appKey }
        return LayoutOps.fitToGrid(layout, settings.gridColumns, settings.gridRows, settings.dockSlots, retainedApps)
    }

    private fun matcher() = AppMatcher(apps.value.map { it.key }, appRepository.serialOf(Process.myUserHandle()))

    /** Replaces the layout using a durable plan, so an interrupted restore can resume. */
    fun applyImport(preview: ImportPreview, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = homeReplacement.withLock {
                homeResult {
                    resumeRestore()
                    val contents = when (preview) {
                        is ImportPreview.KirieBackup -> {
                            val original = preview.contents
                            original.copy(
                                layout = matchBackupLayout(original.layout),
                                overrides = original.overrides.mapValues { (_, override) -> override.copy(popupId = -1) },
                            )
                        }
                        is ImportPreview.FromLauncher -> {
                            val r = preview.result
                            Backup.Contents(
                                settingsRepository.exportForImportedGrid(r.columns, r.rows, r.dockSlots, r.iconPack?.takeIf(::isInstalled)),
                                r.layout,
                                overridesRepository.overrides.first(),
                            )
                        }
                    }
                    val s = settingsRepository.previewImport(contents.settings)
                    val fitted = fitImportLayout(contents.layout, s)
                    val fits = fitted.items.all { item ->
                        when (val slot = item.slot) {
                            is Slot.Home -> slot.x in 0..(s.gridColumns - item.spanX) && slot.y in 0..(s.gridRows - item.spanY)
                            is Slot.Dock -> slot.index % dev.kirie.launcher.data.SECOND_DOCK in 0 until s.dockSlots
                        }
                    }
                    if (!fits) throw dev.kirie.launcher.data.BackupProblem("The backup doesn't fit in the available home pages.")
                    val plan = Backup.build(contents.settings, fitted, contents.overrides, contents.notes, contents.clocks, contents.widgets).toString()
                    checkNotNull(Backup.parse(plan))
                    layoutRepository.stageRestore(plan)
                    resumeRestore()
                }
            }
            onDone(result)
        }
    }

    private suspend fun resumeRestore() {
        val plan = layoutRepository.pendingRestore() ?: return
        val contents = checkNotNull(Backup.parse(plan))
        appRepository.loaded.first { it }
        val previousOverrides = overridesRepository.overrides.first()
        settingsRepository.importJson(contents.settings)
        overridesRepository.replaceAll(contents.overrides)
        withContext(Dispatchers.IO) {
            val app = getApplication<Application>()
            val builtins = contents.layout.items.flatMap { if (it is HomeItem.Stack) it.widgets else listOf(it) }
                .filterIsInstance<HomeItem.Builtin>()
            val notes = builtins.filter { it.kind == KirieWidget.NOTE }.mapTo(HashSet()) { it.id }
            val clocks = builtins.filter { it.kind == KirieWidget.WORLD_CLOCK }.mapTo(HashSet()) { it.id }
            val widgets = builtins.mapTo(HashSet()) { it.id } - notes - clocks
            NoteStore.import(app, contents.notes.filterKeys(notes::contains), notes)
            WorldClock.import(app, contents.clocks.filterKeys(clocks::contains), clocks)
            WidgetStore.import(app, contents.widgets.filterKeys(widgets::contains), widgets)
        }
        val old = layoutRepository.replace({ contents.layout }, completesRestore = true)
        widgetAdded = null
        // No platform handle or photo is released before the layout commit.
        val replacedPopups = previousOverrides.values.mapNotNull { oldOverride ->
            oldOverride.popup?.takeIf { oldOverride.popupId >= 0 }?.let { provider ->
                HomeItem.Widget(oldOverride.popupId, provider, Slot.Home(0, 0, 0), 1, 1)
            }
        }
        reportHomeFailure("Couldn't finish setting up restored widgets") {
            releaseUnused(old.items + replacedPopups + takeReplacedScreen()?.items.orEmpty() + listOfNotNull(takeUndo()))
            pinImportedShortcuts()
            bindPendingNow()
        }
    }

    private suspend fun homeResult(action: suspend () -> Unit): Result<Unit> =
        try {
            action()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Home screen change failed", e)
            Result.failure(e)
        }

    private suspend fun reportHomeFailure(message: String, action: suspend () -> Unit) {
        homeResult(action).onFailure { Toast.makeText(getApplication(), message, Toast.LENGTH_LONG).show() }
    }

    private fun isInstalled(pkg: String): Boolean = try {
        getApplication<Application>().packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Pins shortcuts that came in with an import, so their icons and actions work. */
    private suspend fun pinImportedShortcuts() = withContext(Dispatchers.IO) {
        layoutRepository.current().items.filterIsInstance<HomeItem.Shortcut>().forEach { item ->
            shortcuts.userForSerial(item.userSerial)?.let { shortcuts.pin(item.packageName, item.shortcutId, it) }
        }
    }

    /** After Android restored Kirie from a backup: widgets with the old install's ids become "tap to add". */
    private suspend fun releaseRestoredWidgets() {
        val marker = KirieBackupAgent.marker(getApplication())
        if (!marker.exists()) return
        layoutRepository.update { layout ->
            layout.mapAppWidgets {
                // On a new phone Android hands out its own ids, so an old id can now belong to another
                // app's widget: it is only kept while it is still the same widget.
                val provider = widgetHost.infoFor(it.appWidgetId)?.provider?.flattenToString()
                if (it.isPending || provider == it.provider) it
                else it.copy(appWidgetId = HomeItem.Widget.PENDING)
            }
        }
        marker.delete()
    }

    /**
     * Binds every "tap to add" widget that Android lets Kirie bind without asking (the person
     * ticked "Always allow" before, and the widget needs no setup screen). The rest wait for a tap.
     */

    private suspend fun bindPendingNow() {
        val pending = layoutRepository.current().appWidgets.filter { it.isPending }
        if (pending.isEmpty()) return
        val profiles = apps.value.map { it.user }.distinct().ifEmpty { listOf(Process.myUserHandle()) }
        val bound = withContext(Dispatchers.IO) {
            pending.mapNotNull { item ->
                val info = widgetHost.providerInfo(item.provider, profiles) ?: return@mapNotNull null
                widgetHost.bindQuietly(info)?.let { item.id to it }
            }
        }
        bound.forEach { (itemId, widgetId) -> fill(itemId, widgetId) }
    }

    /**
     * Gives a "tap to add" widget the widget id the person just bound, then binds the other
     * placeholders too if "Always allow" was ticked on the way.
     */
    fun fillWidget(itemId: String, appWidgetId: Int) {
        viewModelScope.launch {
            fill(itemId, appWidgetId)
            bindPendingNow()
        }
    }

    private suspend fun fill(itemId: String, appWidgetId: Int) {
        var used = false
        layoutRepository.update { layout ->
            if (layout.appWidgets.none { it.id == itemId && it.isPending }) layout
            else {
                used = true
                layout.mapAppWidgets { if (it.id == itemId) it.copy(appWidgetId = appWidgetId) else it }
            }
        }
        if (!used) widgetHost.deleteId(appWidgetId)
    }

    /** True when Kirie may read which apps were used most (Android's "Usage access"). */
    fun hasUsageAccess(): Boolean = MostUsedApps.hasAccess(getApplication())

    /**
     * Fills free spots with the apps used most over the last four weeks: empty dock slots first,
     * then the first home page. Nothing already placed moves. [onDone] gets how many were added.
     */
    fun fillWithMostUsed(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val ranked = withContext(Dispatchers.IO) { MostUsedApps.ranked(getApplication()) }
            val s = settings.value
            val me = Process.myUserHandle()
            val counts = launchCounts.value
            val candidates = apps.value
                .filter { it.user == me && it.packageName != getApplication<Application>().packageName && it.key !in s.hiddenApps }
                .sortedWith(compareByDescending<AppInfo> { ranked[it.packageName] ?: 0L }.thenByDescending { counts[it.key] ?: 0 })
                .filter { (ranked[it.packageName] ?: 0L) > 0 || (counts[it.key] ?: 0) > 0 }
            var added = 0
            layoutRepository.update { layout ->
                val placed = layout.items.flatMapTo(HashSet()) { item ->
                    when (item) {
                        is HomeItem.App -> listOf(item.appKey)
                        is HomeItem.Folder -> item.appKeys
                        else -> emptyList()
                    }
                }
                val queue = ArrayDeque(candidates.filter { it.key !in placed })
                var out = layout
                for (i in 0 until s.dockSlots) {
                    if (queue.isEmpty()) break
                    if (LayoutOps.isFree(out, Slot.Dock(i), liveKeys)) {
                        out = out.copy(items = out.items + HomeItem.App(queue.removeFirst().key, Slot.Dock(i)))
                        added++
                    }
                }
                val homeLimit = s.gridColumns * MOST_USED_ROWS
                var onHome = 0
                for (y in 0 until s.gridRows) for (x in 0 until s.gridColumns) {
                    if (queue.isEmpty() || onHome >= homeLimit) break
                    val slot = Slot.Home(0, x, y)
                    if (LayoutOps.isFree(out, slot, liveKeys)) {
                        out = out.copy(items = out.items + HomeItem.App(queue.removeFirst().key, slot))
                        onHome++
                        added++
                    }
                }
                out
            }
            onDone(added)
        }
    }

    /** How many times [app] was opened from Kirie today (for the mindful pause). */
    suspend fun opensToday(app: AppInfo): Int = usageRepository.opensToday(app.key)

    /** Call when the system may have switched between light and dark or taken new colours from the wallpaper. */
    fun onColoursChanged(context: Context, night: Boolean) {
        surroundings.update { it.copy(dark = night, accent = accentColor(context, Accent.WALLPAPER, night).toArgb()) }
    }

    /** Whether the wallpaper is light, so symbols on glass icons turn dark. */
    fun onWallpaperTone(light: Boolean) {
        surroundings.update { it.copy(lightWallpaper = light) }
    }

    /** Saves an app's new name and/or icon; null clears both. */
    fun setOverride(app: AppInfo, override: AppOverride?) {
        viewModelScope.launch {
            val old = overridesRepository.overrides.first()[app.key]
            overridesRepository.set(app.key, override)
            if (old != null && old.popupId != override?.popupId) widgetHost.deleteId(old.popupId)
        }
    }

    /** Gives an app a pop-up widget (Ultimate), or takes it away with a null [provider]. */
    fun setPopup(appKey: String, provider: String?, appWidgetId: Int) {
        viewModelScope.launch {
            val old = overridesRepository.overrides.first()[appKey] ?: AppOverride()
            overridesRepository.set(appKey, old.copy(popup = provider, popupId = if (provider == null) -1 else appWidgetId))
            if (old.popupId != appWidgetId) widgetHost.deleteId(old.popupId)
        }
    }

    /** Loads an icon pack for the icon picker. Call off the main thread. */
    fun iconPack(packageName: String): IconPack? = appRepository.iconPack(packageName)

    /** Pins [shortcut] with Android and puts it on the first free home cell. */
    fun pinShortcut(shortcut: AppShortcut) {
        viewModelScope.launch(Dispatchers.IO) {
            shortcuts.pin(shortcut.packageName, shortcut.id, shortcut.user)
            val serial = shortcuts.serialOf(shortcut.user)
            layoutRepository.update {
                val s = settings.value
                val slot = LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys) ?: return@update it
                LayoutOps.add(it, HomeItem.Shortcut(shortcut.packageName, shortcut.id, serial, shortcut.label, slot), slot, s.gridColumns, s.gridRows, liveKeys)
            }
        }
    }

    fun openShortcut(item: HomeItem.Shortcut): Boolean {
        val user = shortcuts.userForSerial(item.userSerial) ?: return false
        return shortcuts.start(item.packageName, item.shortcutId, user)
    }

    /** Looks up the pinned shortcuts on the home screen (label and icon), by item id. */
    fun loadPinnedShortcuts(items: List<HomeItem.Shortcut>): Map<String, AppShortcut> =
        items.groupBy { it.packageName to it.userSerial }.flatMap { (key, group) ->
            val user = shortcuts.userForSerial(key.second) ?: return@flatMap emptyList()
            val found = shortcuts.pinned(key.first, group.map { it.shortcutId }, user).associateBy { it.id }
            group.mapNotNull { item -> found[item.shortcutId]?.let { item.id to it } }
        }.toMap()

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    /** Adds an empty home page at the end; it is saved, so it survives a restart. */
    fun addPage() = editLayout { LayoutOps.addPage(it) }

    /** What the ready-made pages may use: every app but Kirie and the hidden ones. */
    fun readyApps(apps: List<AppInfo>, hidden: Set<String>, counts: Map<String, Int>): List<ReadyApp> {
        val own = getApplication<Application>().packageName
        return apps.filter { it.packageName != own && it.key !in hidden }
            .map { ReadyApp(it.key, it.packageName, it.category, it.isWork, counts[it.key] ?: 0) }
    }

    /** The ready-made page added last, while its Undo is still offered. */
    class ReadyAdded(val page: ReadyPage, val ids: Set<String>)

    var readyAdded by mutableStateOf<ReadyAdded?>(null)
        private set
    private var readyTimer: Job? = null

    /**
     * Adds [ready] as a new last page. Office gets Outlook's own calendar widget when Outlook is there, as
     * its events are often in no other calendar. [onAdded] gets the page's number, and that widget if
     * Android first wants to ask about it; the number is null when there can't be more pages.
     */
    fun addReadyPage(ready: ReadyPage, onAdded: (page: Int?, toBind: HomeItem.Widget?) -> Unit) {
        viewModelScope.launch {
            finishRemoval()
            val s = settings.value
            val usable = readyApps(apps.value, s.hiddenApps, launchCounts.value)
            val calendar = if (ready == ReadyPage.OFFICE) withContext(Dispatchers.IO) { outlookCalendar(usable) } else null
            val items = ReadyPages.build(ready, usable, s.gridColumns, s.gridRows, calendar)
            withContext(Dispatchers.IO) { WidgetStore.import(getApplication(), ReadyPages.contents(ready, items)) }
            var page: Int? = null
            layoutRepository.update { layout ->
                ReadyPages.add(layout, items).also { page = if (it === layout) null else it.pages - 1 }
            }
            if (page == null) {
                items.forEach(::release)
                return@launch onAdded(null, null)
            }
            if (calendar != null) bindPendingNow()
            val ids = items.mapTo(HashSet()) { it.id }
            readyAdded = ReadyAdded(ready, ids)
            readyTimer?.cancel()
            readyTimer = viewModelScope.launch {
                delay(READY_UNDO_MILLIS)
                readyAdded = null
            }
            onAdded(page, layoutRepository.current().appWidgets.firstOrNull { it.id in ids && it.isPending })
        }
    }

    /** Takes the ready-made page added last away again. */
    fun undoReadyPage() {
        val ids = readyAdded?.ids ?: return
        readyTimer?.cancel()
        readyAdded = null
        viewModelScope.launch {
            var gone = emptyList<HomeItem>()
            layoutRepository.update { layout ->
                gone = layout.items.filter { it.id in ids }
                ReadyPages.takeBack(layout, ids)
            }
            gone.forEach(::release)
        }
    }

    /** Outlook's calendar widget, by the name of its class: its label is in the phone's language. */
    private fun outlookCalendar(usable: List<ReadyApp>): String? {
        if (usable.none { it.packageName == ReadyPages.OUTLOOK }) return null
        return widgetHost.providers(apps.value.map { it.user }.distinct())
            .filter { it.provider.packageName == ReadyPages.OUTLOOK }
            .firstOrNull { info -> listOf("agenda", "calendar").any { info.provider.className.contains(it, ignoreCase = true) } }
            ?.let(KirieWidgetHost::providerName)
    }

    /** The look from before the Themes sheet opened, for its Undo. Kept here to outlive a wallpaper change. */
    var lookBeforeThemes by mutableStateOf<LauncherSettings?>(null)

    /** Deletes an empty home page: every later page moves one to the left. */
    fun removePage(page: Int) = editLayout { LayoutOps.removePage(it, page) }

    /** The page whose icons were just lined up, and the home screen before and after it. */
    class Tidied(val page: Int, val before: List<HomeItem>, val after: List<HomeItem>)

    var tidied by mutableStateOf<Tidied?>(null)
        private set

    /** Lines up the icons of [page]. Once more puts them back, as long as nothing else has changed. */
    fun tidyPage(page: Int) = editLayout { layout ->
        val last = tidied
        if (last != null && last.page == page && last.after == layout.items) {
            tidied = null
            layout.copy(items = last.before)
        } else {
            val s = settings.value
            LayoutOps.tidyPage(layout, page, s.gridColumns, s.gridRows, liveKeys).also {
                if (it !== layout) tidied = Tidied(page, layout.items, it.items)
            }
        }
    }

    /** Swaps two home pages (edit mode's move arrows); the home page marker follows its page. */
    fun swapPages(a: Int, b: Int) {
        editLayout { LayoutOps.swapPages(it, a, b) }
        updateSettings { s ->
            when (s.homePage) {
                a -> s.copy(homePage = b)
                b -> s.copy(homePage = a)
                else -> s
            }
        }
    }

    private fun editLayout(transform: (HomeLayout) -> HomeLayout) {
        viewModelScope.launch { layoutRepository.update(transform) }
    }

    /** As above, then tells [onPlaced] which home page item [id] is on now (nothing for the dock). */
    private fun editLayout(id: String, onPlaced: (Int) -> Unit, transform: (HomeLayout) -> HomeLayout) {
        viewModelScope.launch {
            var page: Int? = null
            layoutRepository.update { layout -> transform(layout).also { page = it.hostOf(id)?.homePage } }
            page?.let(onPlaced)
        }
    }

    private val HomeItem.homePage: Int? get() = (slot as? Slot.Home)?.page

    private fun defaultDockApps(): List<AppInfo> {
        val pm = getApplication<Application>().packageManager
        val me = Process.myUserHandle()
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val all = apps.value
        return intents.mapNotNull { intent ->
            val pkg = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            // "android" means a chooser (no default chosen yet): fall back to nothing.
            if (pkg == null || pkg == "android") null
            else all.firstOrNull { it.packageName == pkg && it.user == me }
        }.distinctBy { it.key }.take(settings.value.dockSlots)
    }

    private fun isNight(app: Application): Boolean =
        (app.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    override fun onCleared() {
        appRepository.close()
    }

    private companion object {
        const val TAG = "KirieViewModel"
        const val UNDO_MILLIS = 5_000L
        /** Longer: there is a whole page to look over first. */
        const val READY_UNDO_MILLIS = 8_000L

        /** How long "Wallpaper set" shows. */
        const val WALLPAPER_DONE_MILLIS = 4_000L
        /** Rows of the first home page that "Fill with my most-used apps" may use. */
        const val MOST_USED_ROWS = 3
    }
}

/** How dropping a widget went. */
enum class DropResult { DONE, NO_ROOM, STACKED }

/** A file read for import, shown to the person before anything changes. */
sealed interface ImportPreview {
    data class KirieBackup(val contents: Backup.Contents) : ImportPreview
    data class FromLauncher(val result: ImportResult) : ImportPreview
}
