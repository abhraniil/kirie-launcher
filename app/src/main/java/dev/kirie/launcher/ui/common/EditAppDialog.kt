package dev.kirie.launcher.ui.common

import dev.kirie.launcher.ui.settings.AppPickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
) {
    val colors = KirieTheme.colors
    val context = LocalContext.current
    val density = context.resources.displayMetrics.densityDpi
    var name by remember { mutableStateOf(current?.label ?: app.defaultLabel) }
    var packName by remember { mutableStateOf(current?.iconPack) }
    var drawable by remember { mutableStateOf(current?.iconDrawable) }
    // Opens on the pack the icon came from.
    var browsing by remember { mutableStateOf(current?.iconPack) }
    var filter by remember { mutableStateOf("") }
    var swipeUp by remember { mutableStateOf(current?.swipeUp) }
    var pickingSwipe by remember { mutableStateOf(false) }

    FormDialog(onDismiss) {
        KirieSheet {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                // Everything but the buttons scrolls, so Save stays in sight over the keyboard.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
                    // The icon being chosen, large, over the name.
                    val chosen by produceState<ImageBitmap?>(null, packName, drawable) {
                        val p = packName
                        val d = drawable
                        value = if (p != null && d != null) withContext(Dispatchers.IO) {
                            loadPack(p)?.drawable(d, density)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
                        } else null
                    }
                    Image(chosen ?: app.icon, contentDescription = null, modifier = Modifier.size(76.dp).align(Alignment.CenterHorizontally))
                    PaperField(name, { name = it.take(40) }, placeholder = app.defaultLabel, modifier = Modifier.padding(top = 18.dp))

                    Text(
                        "Icon",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.accent),
                        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
                    )
                    if (packs.isEmpty()) {
                        Text(
                            "Install an icon pack to choose a different icon.",
                            style = TextStyle(fontFamily = Brand, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Original", selected = drawable == null && browsing == null) {
                                packName = null
                                drawable = null
                                browsing = null
                            }
                            packs.forEach { pack ->
                                Chip(pack.label, selected = browsing == pack.packageName) {
                                    browsing = pack.packageName
                                    filter = ""
                                }
                            }
                        }
                    }

                    // A pack that was uninstalled since is not in the list, so it is not opened either.
                    browsing?.takeIf { open -> packs.any { it.packageName == open } }?.let { pkg ->
                        val pack by produceState<LoadedPack?>(null, pkg) {
                            value = null
                            value = withContext(Dispatchers.IO) { LoadedPack(pkg, loadPack(pkg)) }
                        }
                        // Still the last pack's icons for a moment after switching to another one.
                        val ready = pack?.takeIf { it.packageName == pkg }
                        val loaded = ready?.pack
                        if (loaded == null) {
                            Text(
                                if (ready == null) "Loading icons…" else "Can't read this icon pack.",
                                style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted),
                                modifier = Modifier.padding(start = 4.dp, top = 14.dp),
                            )
                        } else {
                            // The pack's own match for this app first, then every icon, filtered by name.
                            val names = remember(loaded, filter) {
                                val match = listOfNotNull(loaded.matchFor(app.component))
                                val all = loaded.drawableNames.filter { filter.isBlank() || it.contains(filter.trim().replace(' ', '_'), ignoreCase = true) }
                                (match + all).distinct()
                            }
                            PaperField(filter, { filter = it }, placeholder = "Search ${loaded.drawableNames.size} icons", modifier = Modifier.padding(top = 12.dp))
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
                                            .background(if (selected) colors.accentSoft else Color.Transparent)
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

                    Text(
                        "Swipe up on the home screen",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.accent),
                        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
                    )
                    val second = swipeUp?.let { key -> apps.firstOrNull { it.key == key } }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(KirieShapes.Inner)
                            .background(colors.card)
                            .clickable(role = Role.Button) { pickingSwipe = true }
                            .heightIn(min = 60.dp)
                            .padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        second?.let { Image(it.icon, contentDescription = null, modifier = Modifier.padding(end = 14.dp).size(36.dp)) }
                        Text(
                            second?.let { "Opens ${it.label}" } ?: "Choose an app to open",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = if (second != null) colors.ink else colors.muted),
                            modifier = Modifier.weight(1f),
                        )
                        if (swipeUp != null) KirieButton("Clear", { swipeUp = null }, tone = ButtonTone.PLAIN)
                    }
                    if (pickingSwipe) {
                        AppPickerDialog("Swipe up opens", apps.filter { it.key != app.key }, swipeUp, onPick = { swipeUp = it.key }, onDismiss = { pickingSwipe = false })
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Only when there is something to put back.
                    if (current != null) {
                        KirieButton("Reset", tone = ButtonTone.PLAIN, onClick = {
                            onSave(null)
                            onDismiss()
                        })
                    }
                    Spacer(Modifier.weight(1f))
                    KirieButton("Cancel", onDismiss, tone = ButtonTone.PLAIN)
                    Spacer(Modifier.width(4.dp))
                    KirieButton("Save", tone = ButtonTone.FILLED, onClick = {
                        val label = name.trim().takeIf { it.isNotEmpty() && it != app.defaultLabel }
                        onSave(AppOverride(label = label, iconPack = packName.takeIf { drawable != null }, iconDrawable = drawable, swipeUp = swipeUp))
                        onDismiss()
                    })
                }
            }
        }
    }
}

/** An icon pack once it has been read; [pack] is null when that failed. */
private class LoadedPack(val packageName: String, val pack: IconPack?)

/** Size of the icons in the dialog, in pixels: sharp at 76dp on most phones without filling memory. */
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
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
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

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .clip(KirieShapes.Pill)
            .background(if (selected) colors.accentSoft else colors.well)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (selected) colors.onAccentSoft else colors.ink),
        )
    }
}
