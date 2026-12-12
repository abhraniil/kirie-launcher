package dev.kirie.launcher

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppRepository
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.HomeLayout
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.LayoutRepository
import dev.kirie.launcher.data.SettingsRepository
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.data.UsageRepository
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

    private val appRepository = AppRepository(application, viewModelScope)
    private val settingsRepository = SettingsRepository(application)
    private val layoutRepository = LayoutRepository(application)
    private val usageRepository = UsageRepository(application)

    val apps: StateFlow<List<AppInfo>> = appRepository.apps

    val settings: StateFlow<LauncherSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    val layout: StateFlow<HomeLayout> = layoutRepository.layout
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeLayout())

    /** App key → times opened from Kirie, for the drawer's "Most used" order. */
    val launchCounts: StateFlow<Map<String, Int>> = usageRepository.launchCounts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _homePressed = MutableSharedFlow<Boolean>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    /** Emits when the Home button is pressed; `true` if Kirie was already in front. */
    val homePressed: SharedFlow<Boolean> = _homePressed.asSharedFlow()

    private val liveKeys: Set<String> get() = apps.value.mapTo(HashSet()) { it.key }

    init {
        // First run: put the default phone, messages, browser and camera apps in the dock.
        viewModelScope.launch {
            appRepository.loaded.first { it }
            val defaults = defaultDockApps()
            layoutRepository.update { current ->
                if (current.initialized) current
                else HomeLayout(
                    items = current.items + defaults.mapIndexed { i, app -> HomeItem(app.key, Slot.Dock(i)) },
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

    fun onHomePressed(alreadyInFront: Boolean) {
        _homePressed.tryEmit(alreadyInFront)
    }

    fun drop(app: AppInfo, from: Slot?, to: Slot) = editLayout {
        val s = settings.value
        LayoutOps.drop(it, app.key, from, to, s.gridColumns, s.gridRows, liveKeys)
    }

    fun addToHome(app: AppInfo) = editLayout {
        val s = settings.value
        LayoutOps.drop(it, app.key, null, LayoutOps.firstFreeHomeSlot(it, s.gridColumns, s.gridRows, liveKeys), s.gridColumns, s.gridRows, liveKeys)
    }

    fun recordLaunch(app: AppInfo) {
        viewModelScope.launch { usageRepository.recordLaunch(app.key) }
    }

    fun remove(item: HomeItem) = editLayout { LayoutOps.remove(it, item) }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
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

    override fun onCleared() {
        appRepository.close()
    }
}
