package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.WebEngine
import dev.kirie.launcher.search.SearchProviders
import dev.kirie.launcher.data.AnimationSpeed
import dev.kirie.launcher.data.DotStyle
import dev.kirie.launcher.data.IconShape
import dev.kirie.launcher.data.LabelColor
import dev.kirie.launcher.data.ShortcutRepository
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.icons.IconRenderer
import dev.kirie.launcher.notifications.NotificationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.DrawerBackground
import dev.kirie.launcher.data.DrawerSort
import dev.kirie.launcher.data.DrawerStyle
import dev.kirie.launcher.data.EdgePadding
import dev.kirie.launcher.data.GestureAction
import dev.kirie.launcher.data.Gesture
import dev.kirie.launcher.data.Accent
import dev.kirie.launcher.data.LabelFont
import dev.kirie.launcher.ui.theme.accentColor
import androidx.compose.foundation.isSystemInDarkTheme
import dev.kirie.launcher.data.LabelSize
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.data.SearchBarPosition
import dev.kirie.launcher.gesture.NotchGestureService
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

private val TAB_GLYPHS = listOf(TabGlyphHome, TabGlyphDrawer, TabGlyphLook, TabGlyphIcons, TabGlyphSearch, TabGlyphGestures, TabGlyphExtras)

private val TABS = listOf("Home screen", "App drawer", "Look & feel", "Icons", "Search", "Gestures", "Extras")

/** Things settings can ask the rest of Kirie to do (open other screens, change the layout). */
class SettingsActions(
    val openWidgets: () -> Unit = {},
    val resetLayout: () -> Unit = {},
    val clearSearchHistory: () -> Unit = {},
    /** Asks where to save a backup file, then writes it. */
    val backup: () -> Unit = {},
    /** Asks for a backup file, then restores it. */
    val restore: () -> Unit = {},
)

private fun shapeName(v: IconShape) = when (v) {
    IconShape.SYSTEM -> "Phone"; IconShape.CIRCLE -> "Circle"; IconShape.SQUIRCLE -> "Squircle"
    IconShape.ROUNDED -> "Rounded"; IconShape.SQUARE -> "Square"; IconShape.TEARDROP -> "Drop"
}

private fun labelColorName(v: LabelColor) = when (v) {
    LabelColor.WHITE -> "White"; LabelColor.WASHI -> "Washi"; LabelColor.INK -> "Ink"; LabelColor.VERMILION -> "Vermilion"
}

private fun dotName(v: DotStyle) = when (v) {
    DotStyle.OFF -> "Off"; DotStyle.DOT -> "Dot"; DotStyle.COUNT -> "Count"
}

@Composable
private fun IconsTab(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    val packs by produceState(emptyList<IconPackInfo>()) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }
    var dotsAllowed by remember { mutableStateOf(NotificationStore.isAccessGranted(context)) }
    var shortcutsAllowed by remember { mutableStateOf(ShortcutRepository(context).hasPermission()) }
    LifecycleResumeEffect(Unit) {
        dotsAllowed = NotificationStore.isAccessGranted(context)
        shortcutsAllowed = ShortcutRepository(context).hasPermission()
        onPauseOrDispose { }
    }

    Section("一", "Style", first = true)
    GlyphPicker(
        options = IconShape.entries,
        selected = s.iconShape,
        name = ::shapeName,
        onSelect = { v -> onChange { it.copy(iconShape = v) } },
    ) { shape, chosen, colors ->
        val path = IconRenderer.path(if (shape == IconShape.SYSTEM) IconShape.SQUIRCLE else shape, size.minDimension).asComposePath()
        if (chosen) drawPath(path, colors.accent)
        else drawPath(path, colors.muted, style = Stroke(1.4.dp.toPx(), pathEffect = if (shape == IconShape.SYSTEM) PathEffect.dashPathEffect(floatArrayOf(4f, 4f)) else null))
    }
    TileGrid(
        {
            val current = packs.firstOrNull { it.packageName == s.iconPack }
            ValueTile("Icon pack", current?.label ?: "None") {
                // Steps None → each installed pack → None.
                val order = listOf("") + packs.map { it.packageName }
                val next = order[(order.indexOf(s.iconPack).coerceAtLeast(0) + 1) % order.size]
                onChange { it.copy(iconPack = next) }
            }
        },
        { CycleTile("Labels", s.labelColor, ::labelColorName) { v -> onChange { it.copy(labelColor = v) } } },
    )
    if (packs.isEmpty()) NoteText("No icon packs installed. Any ADW or Nova icon pack from the Play Store or F-Droid works.")
    val themedSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    SwitchRow(
        "Themed icons",
        if (themedSupported) "Ink on paper, for apps that offer a monochrome icon" else "Needs Android 13 or newer",
        s.themedIcons && themedSupported,
        enabled = themedSupported,
    ) { v -> onChange { it.copy(themedIcons = v) } }
    SwitchRow("Label shadow", "A soft shadow so names read on any wallpaper", s.labelShadow) { v -> onChange { it.copy(labelShadow = v) } }
    NoteText("To rename one app or give it a different icon, long-press it and tap Edit.")

    Section("二", "Notification dots")
    TileGrid({ CycleTile("Dots", s.notificationDots, ::dotName) { v -> onChange { it.copy(notificationDots = v) } } })
    if (s.notificationDots != DotStyle.OFF && !dotsAllowed) {
        LinkRow("Allow notification access", "Kirie needs it to see which apps have notifications") {
            SystemActions.openNotificationAccess(context)
        }
    } else if (dotsAllowed) {
        NoteText("Long-press an app to preview its newest notification.")
    }

    Section("三", "App shortcuts")
    if (shortcutsAllowed) {
        NoteText("Long-press an app for its shortcuts. Tap the pin beside one to put it on the home screen.")
    } else {
        LinkRow("Make Kirie your home app", "Android only shares app shortcuts with the default home app") {
            SystemActions.openDefaultHomeSettings(context)
        }
    }
}

/**
 * Kirie settings: three tabs of compact paper tiles. Each control writes straight
 * to [LauncherSettings] through [onChange].
 */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: SettingsActions = SettingsActions(),
    apps: List<AppInfo> = emptyList(),
) {
    val colors = KirieTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }

    PaperSheet(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 28.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Seal()
                Spacer(Modifier.weight(1f))
                TextAction("Done", onClose)
            }
            Text(
                "KIRIE · 切り絵",
                style = TextStyle(fontFamily = Gothic, fontSize = 12.sp, letterSpacing = 2.6.sp, color = colors.muted),
                modifier = Modifier.padding(top = 22.dp),
            )
            Text(
                "Settings",
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 44.sp, color = colors.ink),
                modifier = Modifier.padding(top = 6.dp),
            )
            TabSwitch(TABS, tab, onSelect = { tab = it }, modifier = Modifier.padding(top = 18.dp), icons = TAB_GLYPHS)

            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "settings-tab",
            ) { shown ->
                Column {
                    when (shown) {
                        0 -> HomeTab(settings, onChange, actions)
                        1 -> DrawerTab(settings, onChange, apps)
                        2 -> LookTab(settings, onChange)
                        3 -> IconsTab(settings, onChange)
                        4 -> SearchTab(settings, onChange, actions)
                        5 -> GesturesTab(settings, onChange, apps)
                        else -> ExtrasTab(settings, onChange, actions, apps)
                    }
                }
            }

            Text(
                "切り絵 · KIRIE",
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 2.sp, color = colors.muted),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp),
            )
        }
    }
}

private typealias Change = ((LauncherSettings) -> LauncherSettings) -> Unit

@Composable
private fun HomeTab(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    Section("一", "Grid", first = true)
    TileGrid(
        {
            StepperTile("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, onValue = { v -> onChange { it.copy(gridColumns = v) } })
        },
        {
            StepperTile("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, onValue = { v -> onChange { it.copy(gridRows = v) } })
        },
        {
            CycleTile("Edge padding", s.edgePadding, ::paddingName) { v -> onChange { it.copy(edgePadding = v) } }
        },
        {
            StepperTile(
                if (s.dockSlots == 0) "Dock hidden" else "Dock icons",
                s.dockSlots, LauncherSettings.DOCK_RANGE,
                onValue = { v -> onChange { it.copy(dockSlots = v) } },
            )
        },
    )
    SwitchRow("Labels on home screen", "App names under each icon", s.showHomeLabels) { v -> onChange { it.copy(showHomeLabels = v) } }
    SwitchRow("Search bar", "A search pill above the dock", s.homeSearchBar) { v -> onChange { it.copy(homeSearchBar = v) } }
    SwitchRow("Lock layout", "Stops icons being moved by accident", s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } }
    SwitchRow("Page dots", "The page indicator above the dock", s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } }

    Section("二", "Dock")
    TileGrid({
        CycleTile("Background", s.dockBackground, ::dockBackgroundName) { v -> onChange { it.copy(dockBackground = v) } }
    })
    SwitchRow("Dock labels", "App names under the dock icons", s.showDockLabels) { v -> onChange { it.copy(showDockLabels = v) } }
    SwitchRow("Dock divider", "A fine line above the dock", s.dockDivider) { v -> onChange { it.copy(dockDivider = v) } }

    Section("三", "Widgets & layout")
    ActionRow("Add a widget", "Android widgets and Kirie's clock", actions.openWidgets)
    var confirmReset by remember { mutableStateOf(false) }
    ActionRow("Reset home screen", "Clears icons, folders and widgets", { confirmReset = true }, danger = true)
    if (confirmReset) {
        ConfirmDialog(
            title = "Reset home screen?",
            message = "Every icon, folder and widget is removed from the home screen and dock. Your apps stay installed and in the drawer.",
            confirm = "Reset",
            onConfirm = {
                confirmReset = false
                actions.resetLayout()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun DrawerTab(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    Section("一", "Layout", first = true)
    TileGrid(
        {
            StepperTile("Columns", s.drawerColumns, LauncherSettings.DRAWER_COLUMNS_RANGE, onValue = { v -> onChange { it.copy(drawerColumns = v) } })
        },
        { CycleTile("Sort", s.drawerSort, ::sortName) { v -> onChange { it.copy(drawerSort = v) } } },
        { CycleTile("Style", s.drawerStyle, ::styleName) { v -> onChange { it.copy(drawerStyle = v) } } },
        { CycleTile("Background", s.drawerBackground, ::drawerBackgroundName) { v -> onChange { it.copy(drawerBackground = v) } } },
    )
    SwitchRow("Category tabs", "Games, Social, Music… and Work, above the apps", s.drawerCategories) { v -> onChange { it.copy(drawerCategories = v) } }
    SwitchRow("A–Z scrubber", "Slide along the letters to jump (A – Z order)", s.drawerScrubber) { v -> onChange { it.copy(drawerScrubber = v) } }

    Section("二", "Apps")
    var editingHidden by remember { mutableStateOf(false) }
    val hiddenCount = apps.count { it.key in s.hiddenApps }
    ActionRow("Hidden apps", if (hiddenCount == 0) "None hidden · long-press an app in the drawer to hide it" else "$hiddenCount hidden from the drawer and search", { editingHidden = true })
    if (s.pinnedApps.isNotEmpty()) {
        ActionRow("Unpin all", "${s.pinnedApps.size} pinned to the top of the drawer", { onChange { it.copy(pinnedApps = emptyList()) } })
    } else {
        NoteText("Long-press an app in the drawer and tap Pin to top to keep it first.")
    }
    if (editingHidden) {
        HiddenAppsDialog(apps, s.hiddenApps, onToggle = { app, hide ->
            onChange { it.copy(hiddenApps = if (hide) it.hiddenApps + app.key else it.hiddenApps - app.key) }
        }, onDismiss = { editingHidden = false })
    }

    Section("三", "Search bar")
    TileGrid({
        CycleTile("Search bar", s.searchBarPosition, ::positionName) { v -> onChange { it.copy(searchBarPosition = v) } }
    })
    SwitchRow("Open keyboard", "Start typing as soon as the drawer opens", s.autoOpenKeyboard) { v -> onChange { it.copy(autoOpenKeyboard = v) } }
}

@Composable
private fun SearchTab(s: LauncherSettings, onChange: Change, actions: SettingsActions) {
    val context = LocalContext.current
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange { it.copy(searchContacts = granted) }
        if (!granted) android.widget.Toast.makeText(context, "Kirie can't search contacts without permission", android.widget.Toast.LENGTH_SHORT).show()
    }

    Section("一", "What search finds", first = true)
    NoteText("Apps are always searched. Everything stays on your phone, except web searches you choose to open.")
    SwitchRow("Calculator & units", "\u201C12*7\u201D, \u201C10 km to mi\u201D, \u201C72 f to c\u201D", s.searchCalculator) { v -> onChange { it.copy(searchCalculator = v) } }
    SwitchRow("Contacts", "Names and numbers from your contacts", s.searchContacts) { v ->
        if (v && !SearchProviders.hasContactsPermission(context)) askContacts.launch(android.Manifest.permission.READ_CONTACTS)
        else onChange { it.copy(searchContacts = v) }
    }
    SwitchRow("Android settings", "Wi‑Fi, Bluetooth, Battery and more", s.searchSettings) { v -> onChange { it.copy(searchSettings = v) } }
    SwitchRow("App shortcuts", "Actions inside apps (needs Kirie as home app)", s.searchShortcuts) { v -> onChange { it.copy(searchShortcuts = v) } }
    SwitchRow("Quick actions", "Call or text a number, e-mail an address, open a link", s.searchQuickActions) { v -> onChange { it.copy(searchQuickActions = v) } }

    Section("二", "Web")
    SwitchRow("Search the web", "Offer a web search for what you type", s.webSearchFallback) { v -> onChange { it.copy(webSearchFallback = v) } }
    TileGrid({
        ValueTile("Search engine", s.webEngine.label, enabled = s.webSearchFallback) {
            val all = WebEngine.entries
            onChange { it.copy(webEngine = all[(s.webEngine.ordinal + 1) % all.size]) }
        }
    })

    Section("三", "History")
    SwitchRow("Remember searches", "Recent searches appear under the search bar", s.searchHistory) { v -> onChange { it.copy(searchHistory = v) } }
    ActionRow("Clear search history", "Forget every recent search", {
        actions.clearSearchHistory()
        android.widget.Toast.makeText(context, "Search history cleared", android.widget.Toast.LENGTH_SHORT).show()
    })
}

@Composable
private fun LookTab(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current

    Section("一", "Icons", first = true)
    TileGrid(
        {
            StepperTile(
                "Icon size", s.iconSizeDp, LauncherSettings.ICON_SIZE_RANGE,
                step = LauncherSettings.ICON_SIZE_STEP, unit = " dp",
                onValue = { v -> onChange { it.copy(iconSizeDp = v) } },
            )
        },
        { CycleTile("Label size", s.labelSize, ::labelSizeName) { v -> onChange { it.copy(labelSize = v) } } },
    )

    Section("二", "Colour & type")
    val dark = isSystemInDarkTheme()
    GlyphPicker(
        options = Accent.entries,
        selected = s.accent,
        name = ::accentName,
        onSelect = { v -> onChange { it.copy(accent = v) } },
    ) { accent, chosen, colors ->
        val r = size.minDimension / 2
        drawCircle(accentColor(context, accent, dark), radius = r * if (chosen) 0.62f else 0.78f)
        if (chosen) drawCircle(colors.ink, radius = r - 1.dp.toPx(), style = Stroke(1.4.dp.toPx()))
    }
    if (s.accent == Accent.WALLPAPER) {
        NoteText(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Auto takes the accent from your wallpaper."
            else "Auto needs Android 12 or newer; Kirie uses red until then.",
        )
    }
    TileGrid({ CycleTile("Label font", s.labelFont, ::fontName) { v -> onChange { it.copy(labelFont = v) } } })
    SwitchRow("Hide status bar", "On the home screen; swipe down from the top to see it", s.hideStatusBar) { v -> onChange { it.copy(hideStatusBar = v) } }

    Section("三", "Motion")
    TileGrid(
        { CycleTile("Animation", s.animationSpeed, ::speedName) { v -> onChange { it.copy(animationSpeed = v) } } },
        { CycleTile("Page effect", s.pageEffect, ::effectName) { v -> onChange { it.copy(pageEffect = v) } } },
    )

    Section("四", "System")
    LinkRow("Wallpaper", "Opens the Android wallpaper picker") { SystemActions.pickWallpaper(context) }
    LinkRow("Default home app", "Make Kirie your home screen") { SystemActions.openDefaultHomeSettings(context) }
}

private class GestureSetting(
    val gesture: Gesture,
    val label: String,
    val get: (LauncherSettings) -> GestureAction,
    val set: (LauncherSettings, GestureAction) -> LauncherSettings,
)

private val GESTURES = listOf(
    GestureSetting(Gesture.SWIPE_UP, "Swipe up", { it.swipeUpAction }, { s, v -> s.copy(swipeUpAction = v) }),
    GestureSetting(Gesture.SWIPE_DOWN, "Swipe down", { it.swipeDownAction }, { s, v -> s.copy(swipeDownAction = v) }),
    GestureSetting(Gesture.DOUBLE_TAP, "Double tap", { it.doubleTapAction }, { s, v -> s.copy(doubleTapAction = v) }),
    GestureSetting(Gesture.PINCH_IN, "Pinch in", { it.pinchInAction }, { s, v -> s.copy(pinchInAction = v) }),
    GestureSetting(Gesture.PINCH_OUT, "Pinch out", { it.pinchOutAction }, { s, v -> s.copy(pinchOutAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_UP, "Two fingers up", { it.twoFingerUpAction }, { s, v -> s.copy(twoFingerUpAction = v) }),
    GestureSetting(Gesture.TWO_FINGER_DOWN, "Two fingers down", { it.twoFingerDownAction }, { s, v -> s.copy(twoFingerDownAction = v) }),
)

@Composable
private fun GesturesTab(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        onPauseOrDispose { }
    }
    var picking by remember { mutableStateOf<GestureSetting?>(null) }

    Section("一", "On the home screen", first = true)
    TileGrid(
        *GESTURES.map { g ->
            @Composable {
                CycleTile(g.label, g.get(s), ::gestureName) { v ->
                    onChange { g.set(it, v) }
                    if (v == GestureAction.OPEN_APP && s.gestureApps[g.gesture] == null) picking = g
                }
            }
        }.toTypedArray(),
    )
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    GESTURES.filter { g -> g.get(s) == GestureAction.OPEN_APP }.forEach { g ->
        val app = s.gestureApps[g.gesture]?.let { appsByKey[it] }
        ActionRow("${g.label} opens", app?.label ?: "Choose an app", { picking = g })
    }
    val needsService = GESTURES.any { g -> g.get(s).let { it == GestureAction.LOCK_SCREEN || it == GestureAction.RECENTS } }
    if (needsService && !serviceOn) {
        LinkRow("Turn on Kirie gestures", "Lock screen and Recent apps need it in Accessibility") {
            SystemActions.openAccessibilitySettings(context)
        }
    }
    NoteText("Two-finger gestures and pinches work anywhere on the home screen, even over icons.")

    Section("二", "Anywhere")
    NotchScreenshotRow(s, onChange)

    picking?.let { g ->
        AppPickerDialog(
            title = "${g.label} opens",
            apps = apps,
            selected = s.gestureApps[g.gesture],
            onPick = { app -> onChange { it.copy(gestureApps = it.gestureApps + (g.gesture to app.key)) } },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun ExtrasTab(s: LauncherSettings, onChange: Change, actions: SettingsActions, apps: List<AppInfo>) {
    var confirmRestore by remember { mutableStateOf(false) }
    var choosingMindful by remember { mutableStateOf(false) }

    Section("一", "Backup", first = true)
    ActionRow("Back up now", "Settings, home screen and app edits, saved to a file you choose", actions.backup)
    ActionRow("Restore from a file", "Replaces your current setup", { confirmRestore = true })
    NoteText("Widgets aren't part of a backup; add them again after restoring.")
    if (confirmRestore) {
        ConfirmDialog(
            title = "Restore a backup?",
            message = "Your current settings and home screen will be replaced by the ones in the file.",
            confirm = "Choose file",
            onConfirm = {
                confirmRestore = false
                actions.restore()
            },
            onDismiss = { confirmRestore = false },
        )
    }

    Section("二", "Mindful pause")
    val count = apps.count { it.key in s.mindfulApps }
    ActionRow(
        "Pause before opening",
        if (count == 0) "Choose apps that open only after a calm breath" else "$count app${if (count == 1) "" else "s"} wait a few seconds first",
        { choosingMindful = true },
    )
    NoteText("Kirie shows a short countdown and how often you opened the app today. You can still open it, or put the phone down.")
    if (choosingMindful) {
        AppSwitchDialog(
            title = "Mindful pause",
            description = "These apps open after a short pause.",
            apps = apps,
            chosen = s.mindfulApps,
            onText = "Pause first",
            offText = "Opens at once",
            onToggle = { app, on -> onChange { it.copy(mindfulApps = if (on) it.mindfulApps + app.key else it.mindfulApps - app.key) } },
            onDismiss = { choosingMindful = false },
        )
    }
}

/**
 * "Double-tap the notch": a screenshot from any app. The setting alone isn't enough; Kirie's
 * accessibility service must also be on, so this row checks for it each time settings comes back
 * into view and offers the setup guide until it is.
 */
@Composable
private fun NotchScreenshotRow(s: LauncherSettings, onChange: Change) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        SwitchRow("Double-tap the notch", "Screenshots need Android 9 or newer", checked = false, enabled = false) {}
        return
    }
    var serviceOn by remember { mutableStateOf(NotchGestureService.isEnabled(context)) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        serviceOn = NotchGestureService.isEnabled(context)
        if (serviceOn) showSetup = false
        onPauseOrDispose { }
    }

    val description = when {
        !s.notchScreenshot -> "Screenshot in any app"
        serviceOn -> "Screenshot in any app · pull down there for notifications"
        else -> "Needs one more step: turn on Kirie in Accessibility"
    }
    SwitchRow("Double-tap the notch", description, s.notchScreenshot) { on ->
        onChange { it.copy(notchScreenshot = on) }
        if (on && !serviceOn) showSetup = true
    }
    if (s.notchScreenshot && !serviceOn) {
        LinkRow("Finish setup", "Turn on Kirie notch gesture in Accessibility") { showSetup = true }
    }
    if (showSetup) {
        NotchSetupDialog(
            onOpenAccessibility = { SystemActions.openAccessibilitySettings(context) },
            onOpenAppInfo = { SystemActions.openKirieAppInfo(context) },
            onDismiss = { showSetup = false },
        )
    }
}

/** Lays tiles out two per row; an odd last tile keeps half the width. */
@Composable
private fun TileGrid(vararg tiles: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 16.dp, end = 3.dp, bottom = 3.dp),
    ) {
        tiles.toList().chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { tile -> Column(Modifier.weight(1f)) { tile() } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun paddingName(v: EdgePadding) = when (v) {
    EdgePadding.NONE -> "None"; EdgePadding.SMALL -> "Small"; EdgePadding.MEDIUM -> "Medium"; EdgePadding.LARGE -> "Large"
}

private fun dockBackgroundName(v: DockBackground) = when (v) {
    DockBackground.NONE -> "None"; DockBackground.PAPER -> "Paper"; DockBackground.TRANSLUCENT -> "Translucent"
}

private fun sortName(v: DrawerSort) = when (v) {
    DrawerSort.A_TO_Z -> "A – Z"; DrawerSort.MOST_USED -> "Most used"; DrawerSort.RECENT -> "Recent"; DrawerSort.NEWEST -> "Newest"
}

private fun styleName(v: DrawerStyle) = when (v) {
    DrawerStyle.GRID -> "Grid"; DrawerStyle.LIST -> "List"
}

private fun drawerBackgroundName(v: DrawerBackground) = when (v) {
    DrawerBackground.PAPER -> "Paper"; DrawerBackground.TRANSLUCENT -> "Translucent"
}

private fun positionName(v: SearchBarPosition) = when (v) {
    SearchBarPosition.TOP -> "Top"; SearchBarPosition.BOTTOM -> "Bottom"
}

private fun labelSizeName(v: LabelSize) = when (v) {
    LabelSize.SMALL -> "Small"; LabelSize.MEDIUM -> "Medium"; LabelSize.LARGE -> "Large"
}

private fun speedName(v: AnimationSpeed) = when (v) {
    AnimationSpeed.RELAXED -> "Relaxed"; AnimationSpeed.NORMAL -> "Normal"; AnimationSpeed.BRISK -> "Brisk"
}

private fun effectName(v: PageEffect) = when (v) {
    PageEffect.SLIDE -> "Slide"; PageEffect.FOLD -> "Fold"; PageEffect.FADE -> "Fade"
}

private fun gestureName(action: GestureAction): String = when (action) {
    GestureAction.NONE -> "Nothing"
    GestureAction.OPEN_DRAWER -> "App drawer"
    GestureAction.SEARCH -> "Search"
    GestureAction.NOTIFICATIONS -> "Notifications"
    GestureAction.QUICK_SETTINGS -> "Quick settings"
    GestureAction.LOCK_SCREEN -> "Lock screen"
    GestureAction.RECENTS -> "Recent apps"
    GestureAction.WIDGETS -> "Widgets"
    GestureAction.KIRIE_SETTINGS -> "Kirie settings"
    GestureAction.OPEN_APP -> "Open an app"
}

private fun accentName(v: Accent) = when (v) {
    Accent.VERMILION -> "Red"; Accent.INDIGO -> "Indigo"; Accent.MATCHA -> "Matcha"
    Accent.SAKURA -> "Sakura"; Accent.KINCHA -> "Gold"; Accent.WALLPAPER -> "Auto"
}

private fun fontName(v: LabelFont) = when (v) {
    LabelFont.SYSTEM -> "Phone"; LabelFont.GOTHIC -> "Gothic"; LabelFont.MINCHO -> "Mincho"
}
