package dev.kirie.launcher

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.util.Log
import dev.kirie.launcher.data.Backup
import kotlinx.coroutines.withContext
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppOverride
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.data.OverridesRepository
import dev.kirie.launcher.data.ShortcutRepository
import dev.kirie.launcher.icons.IconPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import dev.kirie.launcher.data.AppRepository
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.FolderNames
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.LayoutRepository
import dev.kirie.launcher.data.SettingsRepository
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.UsageRepository
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.widgets.KirieWidgetHost
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val overridesRepository = OverridesRepository(application)
    private val darkMode = MutableStateFlow(isNight(application))
    private val appRepository = AppRepository(
        application,
        viewModelScope,
        iconConfig = combine(settingsRepository.settings, darkMode) { s, dark ->
            AppRepository.IconConfig(s.iconPack, s.iconShape, s.themedIcons, dark)
        },
        overrides = overridesRepository.overrides,
    )
    val shortcuts = ShortcutRepository(application)
    private val layoutRepository = LayoutRepository(application)
    private val usageRepository = UsageRepository(application)
    private val widgetHost = KirieWidgetHost.get(application)

    val apps: StateFlow<List<AppInfo>> = appRepository.apps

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
        viewModelScope.launch { settingsRepository.settings.collect { shortcuts.shape = it.iconShape } }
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
        // Drop icons of uninstalled apps.
        viewModelScope.launch {
            appRepository.removedPackages.collect { removed ->
                layoutRepository.update { LayoutOps.removePackage(it, removed.packageName, removed.userSerial) }
                usageRepository.forgetPackage(removed.packageName, removed.userSerial)
            }
        }
        // Keep every icon visible when the grid or dock gets smaller.
        viewModelScope.launch {
            combine(
                // Read straight from storage, not the StateFlow, whose placeholder default
                // would otherwise "shrink" a custom grid for a moment at start-up.
                settingsRepository.settings.map { Triple(it.gridColumns, it.gridRows, it.dockSlots) }.distinctUntilChanged(),
                appRepository.loaded,
            ) { dims, loaded -> dims to loaded }
                .collect { (dims, loaded) ->
                    if (!loaded) return@collect
                    val (cols, rows, dock) = dims
                    layoutRepository.update { LayoutOps.fitToGrid(it, cols, rows, dock, liveKeys) }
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
        _homePressed.tryEmit(alreadyInFront)
    }

    /** Handles a drop of whatever is being dragged onto [to]. */
    fun drop(payload: DragPayload, to: Slot) = editLayout { layout ->
        nameNewFolders(layout, dropInto(layout, payload, to))
    }

    private fun dropInto(layout: HomeLayout, payload: DragPayload, to: Slot): HomeLayout {
        val s = settings.value
        return when (val source = payload.source) {
            DragSource.Drawer -> {
                val key = payload.appKey ?: return layout
                LayoutOps.add(layout, HomeItem.App(key, to), to, s.gridColumns, s.gridRows, liveKeys)
            }
            is DragSource.Placed -> LayoutOps.move(layout, source.itemId, to, s.gridColumns, s.gridRows, liveKeys)
            is DragSource.InFolder -> {
                val key = payload.appKey ?: return layout
                val out = LayoutOps.removeFromFolder(layout, source.folderId, key)
                LayoutOps.add(out, HomeItem.App(key, to), to, s.gridColumns, s.gridRows, liveKeys)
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
        val slot = LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys)
        LayoutOps.add(it, HomeItem.App(app.key, slot), slot, s.gridColumns, s.gridRows, liveKeys)
    }

    /** Places a newly bound Android widget on [page], in the first free block of its size. */
    fun addWidget(appWidgetId: Int, provider: String, spanX: Int, spanY: Int, page: Int) = editLayout {
        val s = settings.value
        val sx = spanX.coerceIn(1, s.gridColumns)
        val sy = spanY.coerceIn(1, s.gridRows)
        val slot = LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys, page, sx, sy)
        LayoutOps.add(it, HomeItem.Widget(appWidgetId, provider, slot, sx, sy), slot, s.gridColumns, s.gridRows, liveKeys)
    }

    /** Places one of Kirie's own widgets on [page]. */
    fun addBuiltin(kind: KirieWidget, page: Int) = editLayout {
        val s = settings.value
        val sx = if (kind.spanX == 0) s.gridColumns else kind.spanX.coerceAtMost(s.gridColumns)
        val sy = kind.spanY.coerceAtMost(s.gridRows)
        val slot = LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys, page, sx, sy)
        LayoutOps.add(it, HomeItem.Builtin(kind, slot, sx, sy), slot, s.gridColumns, s.gridRows, liveKeys)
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

    fun remove(item: HomeItem) {
        finishRemoval()
        editLayout { LayoutOps.remove(it, item) }
        _undoable.value = item
        undoTimer = viewModelScope.launch {
            delay(UNDO_MILLIS)
            finishRemoval()
        }
    }

    /** Puts the item removed last back where it was (or the nearest free spot). */
    fun undoRemove() {
        undoTimer?.cancel()
        val item = _undoable.value ?: return
        _undoable.value = null
        val s = settings.value
        editLayout { LayoutOps.restore(it, item, s.gridColumns, s.gridRows, liveKeys) }
    }

    /** Ends the Undo offer: the removal becomes final. */
    fun finishRemoval() {
        undoTimer?.cancel()
        val item = _undoable.value ?: return
        _undoable.value = null
        if (item is HomeItem.Widget) widgetHost.deleteId(item.appWidgetId)
        if (item is HomeItem.Shortcut) {
            viewModelScope.launch(Dispatchers.IO) {
                shortcuts.userForSerial(item.userSerial)?.let { shortcuts.unpin(item.packageName, item.shortcutId, it) }
            }
        }
    }

    /** Takes an app out of a folder and puts it back on the home screen, near the folder. */
    fun removeFromFolder(folderId: String, appKey: String) = editLayout { layout ->
        val s = settings.value
        val page = (layout.byId(folderId)?.slot as? Slot.Home)?.page ?: 0
        val out = LayoutOps.removeFromFolder(layout, folderId, appKey)
        // A folder left with this one app has already turned into its icon.
        if (out.items.any { it is HomeItem.App && it.appKey == appKey && it.id == folderId }) return@editLayout out
        val slot = LayoutOps.firstFreeHomeSlot(out, s.gridColumns, s.gridRows, liveKeys, page)
        LayoutOps.add(out, HomeItem.App(appKey, slot), slot, s.gridColumns, s.gridRows, liveKeys)
    }

    fun renameFolder(folderId: String, name: String) = editLayout { LayoutOps.renameFolder(it, folderId, name) }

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
    fun resetLayout() {
        finishRemoval()
        viewModelScope.launch {
            layoutRepository.current().items.filterIsInstance<HomeItem.Widget>().forEach { widgetHost.deleteId(it.appWidgetId) }
            layoutRepository.update { LayoutOps.clear(it) }
        }
    }

    /** Writes settings, home layout and app edits to [uri] (a file the person picked). */
    fun exportBackup(uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val json = Backup.build(settingsRepository.exportJson(), layoutRepository.current(), overrides.value)
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                        it.write(json.toString(2).toByteArray())
                    } != null
                } catch (e: Exception) {
                    Log.w(TAG, "Backup failed", e)
                    false
                }
            }
            onDone(ok)
        }
    }

    /**
     * Restores a backup from [uri]. Replaces settings, layout and app edits; widgets on the
     * current home screen are removed (they can't be carried over, see [Backup]).
     */
    fun importBackup(uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val contents = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                        Backup.parse(it.readBytes().decodeToString())
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Restore failed", e)
                    null
                }
            }
            if (contents == null) {
                onDone(false)
                return@launch
            }
            settingsRepository.importJson(contents.settings)
            overridesRepository.replaceAll(contents.overrides)
            finishRemoval()
            layoutRepository.current().items.filterIsInstance<HomeItem.Widget>().forEach { widgetHost.deleteId(it.appWidgetId) }
            val s = settingsRepository.settings.first()
            layoutRepository.update { LayoutOps.fitToGrid(contents.layout, s.gridColumns, s.gridRows, s.dockSlots, liveKeys) }
            onDone(true)
        }
    }

    /** How many times [app] was opened from Kirie today (for the mindful pause). */
    suspend fun opensToday(app: AppInfo): Int = usageRepository.opensToday(app.key)

    /** Call when the system switches between light and dark, so themed icons repaint. */
    fun onNightModeChanged(night: Boolean) {
        darkMode.value = night
    }

    /** Saves an app's new name and/or icon; null clears both. */
    fun setOverride(app: AppInfo, override: AppOverride?) {
        viewModelScope.launch { overridesRepository.set(app.key, override) }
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
                val slot = LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys)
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
        items.also { shortcuts.shape = settings.value.iconShape }.groupBy { it.packageName to it.userSerial }.flatMap { (key, group) ->
            val user = shortcuts.userForSerial(key.second) ?: return@flatMap emptyList()
            val found = shortcuts.pinned(key.first, group.map { it.shortcutId }, user).associateBy { it.id }
            group.mapNotNull { item -> found[item.shortcutId]?.let { item.id to it } }
        }.toMap()

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    /** Adds an empty home page at the end; it is saved, so it survives a restart. */
    fun addPage() = editLayout { LayoutOps.addPage(it) }

    /** Deletes an empty home page: every later page moves one to the left. */
    fun removePage(page: Int) = editLayout { LayoutOps.removePage(it, page) }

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
        // Too late for Undo: free the widget id now rather than leak it.
        (_undoable.value as? HomeItem.Widget)?.let { widgetHost.deleteId(it.appWidgetId) }
        appRepository.close()
    }

    private companion object {
        const val TAG = "KirieViewModel"
        const val UNDO_MILLIS = 5_000L
    }
}
