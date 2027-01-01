package dev.kirie.launcher.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppOverride
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.ui.settings.AppGrid
import dev.kirie.launcher.ui.settings.NoteText
import dev.kirie.launcher.ui.settings.PillRow
import dev.kirie.launcher.ui.settings.SearchField
import dev.kirie.launcher.ui.settings.SwitchRow
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.settings.WordTabs
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Rename an app and pick its icon from any installed icon pack. "Reset" brings back the
 * app's own name and icon. Changes apply everywhere (home, dock, folders, drawer).
 */
@Composable
fun EditAppDialog(
    app: AppInfo,
    current: AppOverride?,
    packs: List<IconPackInfo>,
    loadPack: (String) -> IconPack?,
    onSave: (AppOverride?) -> Unit,
    onDismiss: () -> Unit,
    /** The apps a swipe up can open. */
    apps: List<AppInfo> = emptyList(),
    /** Whether an icon style is on, which this app can be left out of. */
    styled: Boolean = false,
    /** Kirie Ultimate adds the Icon tab and the swipe down. */
    ultimate: Boolean = false,
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.densityDpi
    var name by remember { mutableStateOf(current?.label ?: app.defaultLabel) }
    var packName by remember { mutableStateOf(current?.iconPack) }
    var drawable by remember { mutableStateOf(current?.iconDrawable) }
    // Opens on the pack the icon came from.
    var browsing by remember { mutableStateOf(current?.iconPack) }
    var filter by remember { mutableStateOf("") }
    var swipeUp by remember { mutableStateOf(current?.swipeUp) }
    var swipeDown by remember { mutableStateOf(current?.swipeDown) }
    var plain by remember { mutableStateOf(current?.plainIcon == true) }
    var part by remember { mutableIntStateOf(0) }

    FormDialog(
        "Edit app",
        onDismiss,
        done = "Save",
        onDone = {
            val label = name.trim().takeIf { it.isNotEmpty() && it != app.defaultLabel }
            onSave((current ?: AppOverride()).copy(label = label, iconPack = packName.takeIf { drawable != null }, iconDrawable = drawable, swipeUp = swipeUp, plainIcon = plain, swipeDown = swipeDown))
            onDismiss()
        },
        // Only when there is something to put back.
        side = if (current == null) null else ({
            TextAction("Reset") {
                // Puts back the app's own name and icon; its swipe apps and pop-up widget stay.
                onSave(current?.copy(label = null, iconPack = null, iconDrawable = null, plainIcon = false))
                onDismiss()
            }
        }),
    ) {
        val chosen by produceState<ImageBitmap?>(null, packName, drawable) {
            val p = packName
            val d = drawable
            value = if (p != null && d != null) withContext(Dispatchers.IO) {
                loadPack(p)?.drawable(d, density)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
            } else null
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(chosen ?: app.icon, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(56.dp))
            PaperField(name, { name = it.take(40) }, placeholder = app.defaultLabel, modifier = Modifier.weight(1f).padding(start = 16.dp))
        }
        val tabs = if (ultimate) listOf("Icon", "Swipe up", "Swipe down") else listOf("Swipe up")
        if (ultimate) Box(Modifier.padding(top = 8.dp)) { WordTabs(tabs, part) { part = it } }
        val open = tabs.getOrElse(part) { tabs.first() }
        if (open == "Swipe down") {
            NoteText("Swiping down on this app on the home screen opens the one you choose.")
            AppGrid(apps.filter { it.key != app.key }, setOfNotNull(swipeDown), { swipeDown = if (swipeDown == it.key) null else it.key }, onText = "Chosen", offText = "Not chosen", firstRows = 4)
            return@FormDialog
        }
        if (open == "Swipe up") {
            NoteText("Swiping up on this app on the home screen opens the one you choose.")
            AppGrid(apps.filter { it.key != app.key }, setOfNotNull(swipeUp), { swipeUp = if (swipeUp == it.key) null else it.key }, onText = "Chosen", offText = "Not chosen", firstRows = 4)
            return@FormDialog
        }
        // An icon from a pack keeps its colours anyway.
        if (styled && drawable == null) SwitchRow("Keep its own colours", "Leave this icon out of the icon style", plain) { plain = it }
        if (packs.isEmpty()) {
            NoteText("Install an icon pack to choose a different icon.")
            return@FormDialog
        }
        PillRow(
            "Icon pack", listOf<IconPackInfo?>(null) + packs, packs.firstOrNull { it.packageName == browsing }, { it?.label ?: "Original" },
            {
                browsing = it?.packageName
                filter = ""
                if (it == null) {
                    packName = null
                    drawable = null
                }
            },
            columns = 2,
            labelled = false,
        )
        // A pack that was uninstalled since is not in the list, so it is not opened either.
        val pkg = browsing?.takeIf { open -> packs.any { it.packageName == open } } ?: return@FormDialog
        val pack by produceState<LoadedPack?>(null, pkg) {
            value = null
            value = withContext(Dispatchers.IO) { LoadedPack(pkg, loadPack(pkg)) }
        }
        // Still the last pack's icons for a moment after switching to another one.
        val ready = pack?.takeIf { it.packageName == pkg }
        val loaded = ready?.pack
        if (loaded == null) {
            NoteText(if (ready == null) "Loading icons…" else "Can't read this icon pack.")
            return@FormDialog
        }
        // The pack's own match for this app first, then every icon, filtered by name.
        val names = remember(loaded, filter) {
            val match = listOfNotNull(loaded.matchFor(app.component))
            val all = loaded.drawableNames.filter { filter.isBlank() || it.contains(filter.trim().replace(' ', '_'), ignoreCase = true) }
            (match + all).distinct()
        }
        SearchField(filter, "Search ${loaded.drawableNames.size} icons", { filter = it }, Modifier.padding(top = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(58.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            modifier = Modifier.height(248.dp),
        ) {
            items(names, key = { it }) { n ->
                val bmp by produceState<ImageBitmap?>(null, pkg, n) {
                    value = withContext(Dispatchers.IO) { loaded.drawable(n, density)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap() }
                }
                val selected = packName == pkg && drawable == n
                Box(
                    Modifier
                        .padding(2.dp)
                        .aspectRatio(1f)
                        .clip(KirieShapes.Inner)
                        .background(if (selected) KirieTheme.colors.well else Color.Transparent)
                        .selectable(selected = selected, role = Role.RadioButton) {
                            packName = pkg
                            drawable = n
                        }
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    bmp?.let { Image(it, contentDescription = n.replace('_', ' ')) }
                }
            }
        }
    }
}

/** An icon pack once it has been read; [pack] is null when that failed. */
private class LoadedPack(val packageName: String, val pack: IconPack?)

/** Size of the icons in the dialog, in pixels: sharp at 56dp on most phones without filling memory. */
private const val ICON_PX = 192

/** A pill-shaped text field pressed into the card. */
@Composable
internal fun PaperField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /** The keyboard's Done key. */
    onDone: (() -> Unit)? = null,
) {
    val colors = KirieTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = onDone?.let { done -> { done() } }),
        cursorBrush = SolidColor(colors.accent),
        textStyle = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink),
        decorationBox = { inner ->
            Box(
                Modifier
                    .clip(KirieShapes.Pill)
                    .background(colors.well)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = colors.muted))
                }
                inner()
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}
