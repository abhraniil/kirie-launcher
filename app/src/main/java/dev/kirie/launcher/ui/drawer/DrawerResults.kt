package dev.kirie.launcher.ui.drawer

import androidx.compose.ui.semantics.onLongClick
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings as SettingsIcon
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppShortcut
import dev.kirie.launcher.search.SearchElsewhere
import dev.kirie.launcher.search.SearchResult
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.AppMenu
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.DragPayload
import dev.kirie.launcher.ui.common.DragSource
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LiveBounds
import dev.kirie.launcher.ui.common.LocalAppMenuExtras
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.longPressDrag
import dev.kirie.launcher.ui.common.pressScaleOf
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Formatter
import java.util.Locale
import java.util.TimeZone

/**
 * The best match, large, with the app's own shortcuts as chips. It behaves like an app icon:
 * tap to open, hold for the menu, hold and move to drag it to the home screen.
 */
@Composable
internal fun TopHitCard(
    app: AppInfo,
    guess: Boolean,
    drag: DragController,
    draggable: Boolean,
    /** Where the icon is, so the app can open out of it. */
    iconBounds: LiveBounds,
    menuActions: List<IconMenuAction>,
    onOpen: (Rect) -> Unit,
    onOpenShortcut: (AppShortcut) -> Unit,
    onDragStarted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val surfaces = LocalDrawerSurfaces.current
    val extras = LocalAppMenuExtras.current
    var menuOpen by remember { mutableStateOf(false) }
    // The menu (and its shortcut lookup) is only composed once it has been asked for.
    var menuUsed by remember { mutableStateOf(false) }
    // Kept with the app they belong to: the card stays while the best match changes.
    val loaded by produceState<Pair<String, List<AppShortcut>>?>(null, app.key) {
        if (extras == null) return@produceState
        // Skip apps that only pass by while typing.
        delay(80)
        value = app.key to withContext(Dispatchers.IO) { extras.shortcutsFor(app).filter { it.enabled } }
    }
    val shortcuts = loaded?.takeIf { it.first == app.key }?.second.orEmpty()
    val press = remember { MutableInteractionSource() }
    val pressScale = pressScaleOf(press)
    val cardBounds = rememberLiveBounds()
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                // The card gives a fifth as much as a single icon does.
                val scale = 1f - (1f - pressScale.value) * 0.2f
                scaleX = scale
                scaleY = scale
            }
            .clip(KirieShapes.Card)
            .background(surfaces.card),
    ) {
        // Under the content, so that holding a chip doesn't also hold the card.
        Box(
            Modifier
                .matchParentSize()
                // Order matters, as in AppIcon: letting go after a long press must not open the app.
                .clickable(interactionSource = press, indication = null, role = Role.Button) { onOpen(iconBounds.current()) }
                .liveBounds(cardBounds)
                .longPressDrag(
                    drag = drag,
                    bounds = { cardBounds.current() },
                    payload = { if (draggable) DragPayload(DragSource.Drawer, app.key, app.icon) else null },
                    onLongPress = {
                        menuUsed = true
                        menuOpen = true
                    },
                    onDragStarted = {
                        menuOpen = false
                        onDragStarted()
                    },
                )
                .semantics {
                    contentDescription = if (guess) "${app.label}, closest match" else app.label
                    // The press itself is a raw gesture, which TalkBack can't see.
                    onLongClick("Show menu") {
                        menuUsed = true
                        menuOpen = true
                        true
                    }
                },
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Image(app.icon, contentDescription = null, modifier = Modifier.size(64.dp).liveBounds(iconBounds))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    app.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink),
                    modifier = Modifier.clearAndSetSemantics {},
                )
                // This line keeps its height, so the card doesn't grow when the shortcuts turn up.
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    if (shortcuts.isEmpty()) {
                        Text(
                            if (guess) "Closest match" else if (app.isWork) "Work app" else "App",
                            style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted),
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            shortcuts.forEach { shortcut ->
                                SearchChip(shortcut.label, background = colors.accentSoft, ink = colors.onAccentSoft) { onOpenShortcut(shortcut) }
                            }
                        }
                    }
                }
            }
        }
        if (menuUsed) AppMenu(app, menuOpen, menuActions, onDismiss = { menuOpen = false })
    }
}

/** The other matching apps in one row; it scrolls sideways when they don't all fit. */
@Composable
internal fun MoreAppsRow(apps: List<AppInfo>, columns: Int, modifier: Modifier = Modifier, cell: @Composable (AppInfo) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(apps) { state.scrollToItem(0) }
    // A part of the next icon shows that there is more.
    val share = if (apps.size <= columns) 1f / columns else 1f / (columns + 0.35f)
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(KirieShapes.Card)
            .background(LocalDrawerSurfaces.current.card)
            .padding(vertical = 8.dp),
    ) {
        items(apps, key = { it.key }) { app ->
            Box(
                Modifier
                    .animateItem(fadeInSpec = KirieMotion.effects(), placementSpec = KirieMotion.spatial(), fadeOutSpec = null)
                    .fillParentMaxWidth(share),
            ) { cell(app) }
        }
    }
}

/** A result that isn't an app: one tile of its group, or a big answer. */
@Composable
internal fun SearchResultRow(entry: Entry.Result, query: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    when (val result = entry.result) {
        is SearchResult.Calculation -> BigAnswer(result.expression, result.answer, modifier, onClick)
        is SearchResult.Conversion -> BigAnswer(result.from, result.answer, modifier, onClick)
        is SearchResult.Contact -> ResultTile(
            title = result.name,
            subtitle = result.number,
            first = entry.first,
            last = entry.last,
            highlight = query,
            modifier = modifier,
            onClick = onClick,
            leading = { Initial(result.name) },
            trailing = result.number?.let { number ->
                {
                    IconAction("Message ${result.name}", Icons.AutoMirrored.Rounded.Message) {
                        SystemActions.startIntent(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))))
                    }
                    IconAction("Call ${result.name}", Icons.Rounded.Call) {
                        SystemActions.startIntent(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
                    }
                }
            },
        )
        is SearchResult.SettingsPage -> ResultTile(
            result.label, null, entry.first, entry.last, highlight = query, modifier = modifier, onClick = onClick,
            leading = { IconPlate(settingsIcon(result.action)) },
        )
        is SearchResult.Shortcut -> ResultTile(
            result.shortcut.label, result.appLabel.ifBlank { null }, entry.first, entry.last, highlight = query, modifier = modifier, onClick = onClick,
            leading = {
                val icon = result.shortcut.icon
                if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(40.dp))
                else IconPlate(Icons.AutoMirrored.Rounded.OpenInNew)
            },
        )
        is SearchResult.Event -> ResultTile(
            result.title, remember(result) { eventWhen(context, result) }, entry.first, entry.last, highlight = query, modifier = modifier, onClick = onClick,
            leading = { IconPlate(Icons.Rounded.Event) },
        )
        is SearchResult.Wiki -> ResultTile(
            result.title, result.description.ifBlank { null }, entry.first, entry.last, highlight = query, modifier = modifier, onClick = onClick,
            leading = { IconPlate(Icons.AutoMirrored.Rounded.MenuBook) },
        )
        is SearchResult.QuickAction -> ResultTile(
            result.label, null, entry.first, entry.last, modifier = modifier, onClick = onClick,
            leading = { IconPlate(actionIcon(result.intent)) },
        )
    }
}

private fun actionIcon(intent: Intent): ImageVector = when {
    intent.action == AlarmClock.ACTION_SET_TIMER -> Icons.Rounded.Timer
    intent.action == AlarmClock.ACTION_SET_ALARM -> Icons.Rounded.Alarm
    intent.data?.scheme == "tel" -> Icons.Rounded.Call
    intent.data?.scheme == "smsto" -> Icons.AutoMirrored.Rounded.Message
    intent.data?.scheme == "mailto" -> Icons.Rounded.Mail
    intent.data?.scheme == "geo" -> Icons.Rounded.Place
    intent.data?.path?.startsWith("/maps/dir") == true -> Icons.Rounded.Directions
    else -> Icons.AutoMirrored.Rounded.OpenInNew
}

private fun settingsIcon(action: String): ImageVector = when (action) {
    Settings.ACTION_WIFI_SETTINGS -> Icons.Rounded.Wifi
    Settings.ACTION_BLUETOOTH_SETTINGS -> Icons.Rounded.Bluetooth
    Settings.ACTION_AIRPLANE_MODE_SETTINGS -> Icons.Rounded.AirplanemodeActive
    "android.settings.TETHER_SETTINGS" -> Icons.Rounded.WifiTethering
    Settings.ACTION_DISPLAY_SETTINGS -> Icons.Rounded.LightMode
    Settings.ACTION_SOUND_SETTINGS -> Icons.AutoMirrored.Rounded.VolumeUp
    "android.settings.NOTIFICATION_SETTINGS" -> Icons.Rounded.Notifications
    Settings.ACTION_BATTERY_SAVER_SETTINGS -> Icons.Rounded.BatteryFull
    Settings.ACTION_INTERNAL_STORAGE_SETTINGS -> Icons.Rounded.Storage
    Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS -> Icons.Rounded.Apps
    Settings.ACTION_LOCATION_SOURCE_SETTINGS -> Icons.Rounded.Place
    Settings.ACTION_SECURITY_SETTINGS -> Icons.Rounded.Lock
    Settings.ACTION_PRIVACY_SETTINGS -> Icons.Rounded.Shield
    Settings.ACTION_ACCESSIBILITY_SETTINGS -> Icons.Rounded.AccessibilityNew
    Settings.ACTION_DATE_SETTINGS -> Icons.Rounded.Schedule
    Settings.ACTION_LOCALE_SETTINGS -> Icons.Rounded.Language
    Settings.ACTION_INPUT_METHOD_SETTINGS -> Icons.Rounded.Keyboard
    Settings.ACTION_NFC_SETTINGS -> Icons.Rounded.Nfc
    Settings.ACTION_VPN_SETTINGS -> Icons.Rounded.VpnKey
    Settings.ACTION_DEVICE_INFO_SETTINGS -> Icons.Rounded.Smartphone
    Intent.ACTION_SET_WALLPAPER -> Icons.Rounded.Wallpaper
    "android.settings.ZEN_MODE_SETTINGS" -> Icons.Rounded.DoNotDisturbOn
    Settings.ACTION_CAST_SETTINGS -> Icons.Rounded.Cast
    else -> Icons.Rounded.SettingsIcon
}

/** A calculator or converter answer: the question small, the answer big. Tap copies it. */
@Composable
private fun BigAnswer(question: String, answer: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    var copied by remember(answer) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(KirieShapes.Card)
            .background(colors.accentSoft)
            .clickable(onClickLabel = "Copy answer") {
                copied = true
                onClick()
            }
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(question, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontSize = 15.sp, color = colors.onAccentSoft.copy(alpha = 0.85f)))
            Text(
                "= $answer",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = Brand, fontWeight = FontWeight.Bold,
                    fontSize = if (answer.length <= 11) 40.sp else 28.sp,
                    letterSpacing = (-0.5).sp, color = colors.onAccentSoft,
                ),
            )
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = if (copied) "Copied" else null,
            tint = colors.onAccentSoft,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** An icon on a tonal circle, at the start of a result. */
@Composable
internal fun IconPlate(icon: ImageVector) {
    val colors = KirieTheme.colors
    Box(Modifier.size(40.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(22.dp))
    }
}

/** A contact's initial, where other results have an icon. */
@Composable
private fun Initial(name: String) {
    val colors = KirieTheme.colors
    Box(Modifier.size(40.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(),
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = colors.onAccentSoft),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** A small button at the end of a result (Call on a contact). */
@Composable
private fun IconAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = KirieTheme.colors.accent, modifier = Modifier.size(22.dp)) }
}

/** The part of [text] that matches [query], bold. */
private fun highlighted(text: String, query: String?, ink: Color): AnnotatedString {
    val q = query?.trim().orEmpty()
    val at = if (q.isEmpty()) -1 else text.indexOf(q, ignoreCase = true)
    if (at < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, at))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ink)) { append(text.substring(at, at + q.length)) }
        append(text.substring(at + q.length))
    }
}

/** Big corners at the ends of a group, small ones between neighbours. */
internal fun tileShape(first: Boolean, last: Boolean): Shape {
    val top = if (first) 24.dp else 6.dp
    val bottom = if (last) 24.dp else 6.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
internal fun ResultTile(
    title: String,
    subtitle: String?,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The search text, shown bold where it appears in the title. */
    highlight: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    leading: @Composable () -> Unit,
) {
    val colors = KirieTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (first) 0.dp else 2.dp)
            .clip(tileShape(first, last))
            .background(LocalDrawerSurfaces.current.card)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = if (trailing == null) 16.dp else 6.dp, top = 8.dp, bottom = 8.dp),
    ) {
        leading()
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                highlighted(title, highlight, colors.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink.copy(alpha = 0.88f)),
            )
            if (subtitle != null) {
                Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontSize = 13.5.sp, color = colors.muted))
            }
        }
        trailing?.invoke()
    }
}

/** A tonal pill, 40dp high in a 48dp touch target. */
@Composable
private fun SearchChip(label: String, background: Color, ink: Color, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(KirieShapes.Pill)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(start = if (icon == null) 16.dp else 12.dp, end = 16.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = ink),
            modifier = Modifier.widthIn(max = 220.dp),
        )
    }
}

/** Chips that search for the typed text in the app store, Maps or YouTube. */
@Composable
internal fun ElsewhereChips(places: List<SearchElsewhere>, storeName: String, modifier: Modifier = Modifier, onPick: (SearchElsewhere) -> Unit) {
    val colors = KirieTheme.colors
    val well = LocalDrawerSurfaces.current.well
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        places.forEach { place ->
            val icon = when (place) {
                SearchElsewhere.STORE -> Icons.Rounded.ShoppingBag
                SearchElsewhere.MAPS -> Icons.Rounded.Map
                SearchElsewhere.YOUTUBE -> Icons.Rounded.SmartDisplay
            }
            SearchChip(if (place == SearchElsewhere.STORE) storeName else place.label, well, colors.ink, icon) { onPick(place) }
        }
    }
}

/** Recent searches as chips. "Clear" stays beside the title, so it never slides off the screen. */
@Composable
internal fun RecentSearches(searches: List<String>, modifier: Modifier = Modifier, sidePadding: PaddingValues = PaddingValues(0.dp), onPick: (String) -> Unit, onClear: () -> Unit) {
    val colors = KirieTheme.colors
    val well = LocalDrawerSurfaces.current.well
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(sidePadding).padding(start = 8.dp)) {
            Text(
                "Recent searches",
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.accent),
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                "Clear",
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.muted),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(KirieShapes.Pill)
                    .clickable(onClickLabel = "Clear recent searches", role = Role.Button, onClick = onClear)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = sidePadding) {
            items(searches, key = { it }) { q -> SearchChip(q, well, colors.ink, Icons.Rounded.History) { onPick(q) } }
        }
    }
}

/** "Tue 16 Dec, 14:00–15:00 · Office", in the phone's own date and time style. */
private fun eventWhen(context: Context, e: SearchResult.Event): String {
    val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or
        DateUtils.FORMAT_ABBREV_ALL or (if (e.allDay) 0 else DateUtils.FORMAT_SHOW_TIME)
    // All-day events are stored in UTC midnights; show them in UTC so they land on the right day.
    val zone = if (e.allDay) "UTC" else TimeZone.getDefault().id
    val formatter = Formatter(StringBuilder(), Locale.getDefault())
    val range = DateUtils.formatDateRange(context, formatter, e.begin, if (e.allDay) e.end - 1 else e.end, flags, zone).toString()
    return if (e.location.isBlank()) range else "$range · ${e.location}"
}
