package dev.kirie.launcher.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.AppOverride
import dev.kirie.launcher.icons.IconPack
import dev.kirie.launcher.icons.IconPackInfo
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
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
) {
    val colors = KirieTheme.colors
    val context = LocalContext.current
    val density = context.resources.displayMetrics.densityDpi
    var name by remember { mutableStateOf(current?.label ?: app.defaultLabel) }
    var packName by remember { mutableStateOf(current?.iconPack) }
    var drawable by remember { mutableStateOf(current?.iconDrawable) }
    var browsing by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PaperSheet(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp)) {
                Text("Edit app", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink))

                // Preview of the icon being chosen, beside the name field.
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp, end = 8.dp)) {
                    val chosen by produceState<ImageBitmap?>(null, packName, drawable) {
                        val p = packName
                        val d = drawable
                        value = if (p != null && d != null) withContext(Dispatchers.IO) {
                            loadPack(p)?.drawable(d, density)?.toBitmap(144, 144)?.asImageBitmap()
                        } else null
                    }
                    Image(chosen ?: app.icon, contentDescription = null, modifier = Modifier.size(52.dp))
                    Spacer(Modifier.size(14.dp))
                    PaperField(name, { name = it.take(40) }, placeholder = app.defaultLabel, modifier = Modifier.weight(1f))
                }

                Text("Icon", style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, letterSpacing = 0.4.sp, color = colors.muted), modifier = Modifier.padding(top = 16.dp))
                if (packs.isEmpty()) {
                    Text(
                        "Install an icon pack (any ADW or Nova pack) to choose a different icon.",
                        style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted),
                        modifier = Modifier.padding(top = 6.dp, end = 8.dp),
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(top = 8.dp, end = 8.dp)) {
                        item {
                            Chip("Original", selected = drawable == null && browsing == null) {
                                packName = null
                                drawable = null
                                browsing = null
                            }
                        }
                        items(packs, key = { it.packageName }) { pack ->
                            Chip(pack.label, selected = browsing == pack.packageName) {
                                browsing = pack.packageName
                                filter = ""
                            }
                        }
                    }
                }

                browsing?.let { pkg ->
                    val pack by produceState<IconPack?>(null, pkg) { value = withContext(Dispatchers.IO) { loadPack(pkg) } }
                    val loaded = pack
                    if (loaded == null) {
                        Text("Loading icons…", style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted), modifier = Modifier.padding(top = 10.dp))
                    } else {
                        // The pack's own match for this app first, then every icon, filtered by name.
                        val names = remember(loaded, filter) {
                            val match = listOfNotNull(loaded.matchFor(app.component))
                            val all = loaded.drawableNames.filter { filter.isBlank() || it.contains(filter.trim().replace(' ', '_'), ignoreCase = true) }
                            (match + all).distinct()
                        }
                        PaperField(filter, { filter = it }, placeholder = "Search ${names.size} icons", modifier = Modifier.padding(top = 10.dp, end = 8.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            contentPadding = PaddingValues(top = 8.dp, end = 8.dp),
                            modifier = Modifier.height(240.dp),
                        ) {
                            items(names, key = { it }) { n ->
                                val bmp by produceState<ImageBitmap?>(null, pkg, n) {
                                    value = withContext(Dispatchers.IO) { loaded.drawable(n, density)?.toBitmap(120, 120)?.asImageBitmap() }
                                }
                                val selected = packName == pkg && drawable == n
                                Box(
                                    Modifier
                                        .padding(3.dp)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(if (selected) Modifier.background(colors.well).border(1.5.dp, colors.accent, RoundedCornerShape(10.dp)) else Modifier)
                                        .clickable(role = Role.Button, onClickLabel = "Use this icon") {
                                            packName = pkg
                                            drawable = n
                                        }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    bmp?.let { Image(it, contentDescription = n.replace('_', ' ')) }
                                }
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextAction("Reset") {
                        onSave(null)
                        onDismiss()
                    }
                    Spacer(Modifier.weight(1f))
                    TextAction("Cancel", onDismiss)
                    TextAction("Save") {
                        val label = name.trim().takeIf { it.isNotEmpty() && it != app.defaultLabel }
                        onSave(AppOverride(label = label, iconPack = packName.takeIf { drawable != null }, iconDrawable = drawable))
                        onDismiss()
                    }
                }
            }
        }
    }
}

/** A recessed paper text field. */
@Composable
internal fun PaperField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val colors = KirieTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        cursorBrush = SolidColor(colors.accent),
        textStyle = TextStyle(fontFamily = Gothic, fontSize = 15.sp, color = colors.ink),
        decorationBox = { inner ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.well)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = TextStyle(fontFamily = Gothic, fontSize = 15.sp, color = colors.muted))
                inner()
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .clip(shape)
            .then(if (selected) Modifier.background(colors.accent) else Modifier.border(1.dp, colors.line, shape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(label, maxLines = 1, style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = if (selected) colors.onAccent else colors.ink))
    }
}
